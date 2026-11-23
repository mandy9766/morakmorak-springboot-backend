import fs from 'node:fs/promises';
import path from 'node:path';

const directory = process.argv[2];
if (!directory) throw new Error('Usage: node diagnostics/summarize-rendering.mjs <result directory>');
const names = (await fs.readdir(directory)).filter(n => /^browser-.*\.json$/.test(n)).sort();
const documents = await Promise.all(names.map(async name => ({ name, ...JSON.parse(await fs.readFile(path.join(directory, name), 'utf8')) })));
const groups = {
  idle: documents.filter(d => /^browser-idle-before-00[3-7]\.json$/.test(d.name)),
  baseline: documents.filter(d => d.serverPhaseAtExport === 'baseline-load'),
  redis: documents.filter(d => d.serverPhaseAtExport === 'redis-load'),
};
const stats = values => {
  const sorted = values.toSorted((a,b) => a-b);
  const middle = Math.floor(sorted.length / 2);
  return { count: sorted.length, min: sorted[0], median: sorted.length % 2 ? sorted[middle] : (sorted[middle-1]+sorted[middle])/2, max: sorted.at(-1) };
};
const summary = Object.fromEntries(Object.entries(groups).map(([name, pages]) => {
  const records = pages.flatMap(d => d.records);
  if (!records.length) throw new Error(`Missing ${name} browser observations`);
  if (!records.every(r => r.actualCards === 10 && r.expectedCards === 10 && r.domContainsAllTitles && r.visibility === 'visible')) throw new Error(`Incomplete/hidden ${name} page`);
  return [name, {
    pageLoads: pages.length,
    sections: records.length,
    files: pages.map(d => d.name),
    ttfbMs: stats(records.map(r => r.ttfbMs)),
    responseEndToDomMs: stats(records.map(r => r.responseEndToDomMs)),
    dataToDomMs: stats(records.map(r => r.dataToDomMs)),
    responseEndToSecondFrameMs: stats(records.map(r => r.responseEndToSecondFrameMs)),
    longTasksOverlappingResponseToFrame: records.flatMap(r => r.longTasksAfterResponse).length,
  }];
}));
await fs.writeFile(path.join(directory, 'render-summary.json'), JSON.stringify(summary, null, 2));
const range = s => `${s.min.toFixed(1)}~${s.max.toFixed(1)}ms`;
const row = (label, s) => `| ${label} | ${s.pageLoads}회 / ${s.sections}개 | ${range(s.ttfbMs)} | ${range(s.responseEndToDomMs)} | ${range(s.responseEndToSecondFrameMs)} |`;
const report = `# 실제 브라우저 목록 화면 확인 — 2026-10-28

이번 로컬 재현에서는 수초 단위의 지연이 목록 API의 응답 대기 구간에 집중됐다. 응답 완료 후 Vue DOM 반영은 수십 ms 이내였다. 이 결과는 이전 HTTP 측정에서 확인하지 못했던 브라우저 측 처리 구간을 추가로 확인한 것이다.

| 조건 | 페이지 / 목록 API 관측 수 | API TTFB | 응답 완료 → DOM 반영 | 응답 완료 → 두 번째 rAF |
|---|---:|---:|---:|---:|
${row('입찰 부하 없음', summary.idle)}
${row('200명 동시 입찰, Redis 게이트 제외', summary.baseline)}
${row('200명 동시 입찰, Redis 게이트 적용', summary.redis)}

## 방법과 검증

- 실제 Vue 앱을 Vite 개발 서버에서 실행하고 인앱 브라우저로 열었다. API는 별도 JVM에서 실행되는 실제 Spring Boot 앱으로 프록시했다.
- MySQL 8.4 / Redis 7.4.11 전용 Testcontainers, Hikari 최대 10개, Tomcat 최대 300개. 별도 Node 프로세스에서 200명의 HTTP 입찰 사용자를 실행했다. 별도의 지속적인 목록 조회 부하는 없고 브라우저에서만 화면을 다시 열었다.
- 초기 준비용 두 번의 로딩은 제외했다. 부하 없음 5회, Redis 제외 2회, Redis 적용 5회 페이지 로딩을 기록했다. 매 페이지가 나눔/경매 목록 API를 각각 1회 호출한다. 표의 수치는 모든 섹션 관측의 최솟값~최댓값이며 p95가 아니다.
- 브라우저 Resource Timing의 responseStart-requestStart로 API TTFB를 측정했다. responseEnd 이후 Vue nextTick 콜백까지를 DOM 반영 구간으로 측정했다. 데이터 준비 후 DOM 반영은 별도 dataToDomMs로 보관했다.
- 매 관측에서 섹션별 카드 10개, 총 20개와 응답에 있던 모든 제목이 DOM에 존재함을 검증했다. 탭은 visible 상태였다. 응답 완료부터 두 번째 rAF까지 겹친 50ms 초과 Long Task는 ${Object.values(summary).reduce((n,s) => n+s.longTasksOverlappingResponseToFrame,0)}개였다.
- 원본 browser-*.json, 집계 render-summary.json, 실제 화면 browser-rendered.png를 같은 폴더에 보관했다. 계측은 진단용 Vite 플러그인으로 주입했으며 제품 소스는 수정하지 않았다.

## 해석 범위

이 재현의 목록 화면은 API 응답 후 빠르게 DOM에 반영됐다. 따라서 수초 지연을 프론트 렌더링 병목으로 설명할 근거는 없다. TTFB만으로 DB 원인을 확정할 수는 없으며, DB 원인은 별도 Hikari 대기 및 MySQL 락 관측과 함께 판단해야 한다.

Vue nextTick은 DOM 갱신 완료 지점이다. 두 번의 requestAnimationFrame은 프레임 처리 기회를 확인하기 위한 보조 지표이며 정확한 GPU 페인트 완료 시간은 아니다. 이번 결과는 Vite 개발 모드, 약 500px 폭의 브라우저, 단순 로컬 SVG 썸네일을 쓰는 20개 카드 기준이다. 실제 고해상도 이미지, 다른 기기, 운영 빌드, 모든 화면의 렌더링 성능까지 보장하지 않는다. 반복 수가 작고 부하 조건별 관측 횟수도 다르므로 정밀한 성능 벤치마크로 해석하지 않는다.

참고: [Vue nextTick](https://vuejs.org/api/general.html#nexttick), [requestAnimationFrame](https://developer.mozilla.org/en-US/docs/Web/API/Window/requestAnimationFrame).
`;
await fs.writeFile(path.join(directory, 'RENDERING_REPORT.md'), report);
console.log(JSON.stringify(summary, null, 2));
