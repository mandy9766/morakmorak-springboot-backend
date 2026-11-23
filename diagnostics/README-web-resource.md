# 웹/API·서버 자원 진단 실행

이 진단은 서버와 HTTP 부하 발생기를 분리한다. 테스트 JVM은 HTTP 서버만 실행하고,
별도 Node 프로세스가 입찰 200 VU를 발생시킨다. 일반 테스트에서는 환경변수가 없어 건너뛴다.
제품 데이터는 사용하지 않으며 MySQL·Redis Testcontainers를 생성한다.

준비: Docker Desktop, JDK 17 toolchain, Node.js, PowerShell, curl.exe.
명령은 `nanum` 폴더 기준이다. 각 터미널은 동일 사용자 권한으로 실행한다.

## 1. 테스트 서버 시작

```powershell
$env:NANUM_WEB_RESOURCE_DIAGNOSTIC='true'
.\gradlew.bat test --tests '*AuctionWebResourceDiagnosticTest' --console=plain --rerun-tasks
```

`result/web-resource-yyyyMMdd-HHmmss`가 생성되고 `control.json`의 phase가 `idle-before`가 되면 준비 완료다.
서버는 신호 파일을 기다린다. 각 단계의 최대 대기는 15분이다.
아래 `<결과폴더>`는 실제 생성된 폴더 경로로 바꾼다.

## 2. 외부 자원 수집 시작

별도 PowerShell에서 실행한다.

```powershell
.\diagnostics\watch-web-resources.ps1 -Directory '<결과폴더>'
```

JVM은 자체적으로 `jvm.csv`에 CPU·힙·GC·스레드·Hikari를 1초 간격으로 기록한다.
이 스크립트는 Windows 프로세스 Working Set과 MySQL·Redis Docker 통계를 추가한다.

## 3. 프론트엔드 연결(선택)

`frontend/app`에서 `npm.cmd ci`를 실행한다. 진단 서버 포트는 `<결과폴더>/environment.json`의
`serverPort`에 있다. 기존 Vite 설정의 API 프록시를 해당 포트로 향하게 하는 **임시 설정**을
`build/vite.diagnostic.config.mjs`에 만든다. 제품 `vite.config.ts`는 수정할 필요가 없다.

```javascript
import base from '../frontend/app/vite.config.ts';
export default {
  ...base,
  server: {
    ...base.server,
    host: '127.0.0.1', port: 15173, strictPort: true,
    proxy: {
      '/api': 'http://127.0.0.1:실제백엔드포트',
      '/static': 'http://127.0.0.1:실제백엔드포트'
    }
  }
};
```

`frontend/app`에서 실행한다.

```powershell
node.exe node_modules/vite/bin/vite.js --config ../../build/vite.diagnostic.config.mjs
```

직접 브라우저로 확인한다면 `http://127.0.0.1:15173/`를 열고 F12 Network에서 목록 API의 Timing을 본다.
이전 에이전트 실행은 브라우저 URL 검증 제한으로 UI 확인을 중단했고 HTTP 직접 타이밍만 수집했다.

HTTP 방식으로 동일하게 기록하려면 다음 스크립트를 사용한다.

```powershell
.\diagnostics\probe-web-timing.ps1 -Directory '<결과폴더>' -Stage 'idle-before' -Rounds 5
```

프론트 프록시/백엔드 직접 API는 서로 다른 순간에 순차 호출된다. 두 값의 차이를 프록시 고정 오버헤드로 해석하지 않는다.

## 4. 부하 발생과 관측

별도 터미널에서 기준선을 실행한다. 스크립트가 시작 신호를 쓰고 200개의 순환 입찰 요청을 보낸다.

```powershell
node.exe diagnostics/web-resource-load.mjs '<결과폴더>' baseline 120
```

이 실행 중 다른 터미널에서 HTTP 타이밍과 덤프를 기록한다. PID는 environment.json의 `serverPid`다.

```powershell
.\diagnostics\probe-web-timing.ps1 -Directory '<결과폴더>' -Stage 'baseline-load' -Rounds 8
jcmd.exe 실제PID Thread.print -l > '<결과폴더>/baseline-threads.txt'
jstat.exe -gcutil 실제PID 1000 5 > '<결과폴더>/baseline-gcutil.txt'
```

기준선이 끝나면 `idle-between` 상태에서 대기한다. 정상 복귀도 관측한 후 Redis 대조 구간을 시작한다.

```powershell
node.exe diagnostics/web-resource-load.mjs '<결과폴더>' redis 90
```

같은 방식으로 `redis-load`의 타이밍과 `redis-threads.txt`를 남긴다.
두 구간의 길이가 다르므로 이 설정은 원인 분석용 대조 실험이다.
정식 성능 비교를 하려면 부하 시간·반복 횟수 등도 동일하게 맞춘다.

## 5. 종료와 분석

Redis 부하 종료 후 서버는 `idle-after`에서 기다린다. 관측이 끝나면 종료 신호를 만든다.

```powershell
New-Item -ItemType File '<결과폴더>/finish.signal'
```

정합성 검사를 실행하고 서버·컨테이너가 종료된다. Vite 서버는 실행한 터미널에서 Ctrl+C로 종료한다.
HTTP 타이밍·Docker 수집까지 수행했다면 다음 명령으로 원시 자료를 요약한다.

```powershell
node.exe diagnostics/summarize-web-resources.mjs '<결과폴더>'
```

결과는 `analysis.json`이다. CPU는 전체 논리 CPU 용량 대비 값이며 힙과 프로세스 Working Set은 서로 다르다.
GC 누적 집계값을 개별 최대 pause로 오해하지 않는다. 관측 파일과 시각을 함께 보면서 판단한다.
