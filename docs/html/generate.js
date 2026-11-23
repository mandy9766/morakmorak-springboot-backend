const fs = require('fs');
const path = require('path');

const docsDir = path.join(__dirname, '..');
const outputDir = __dirname;

const files = [
  { input: '기능명세서_수정본.md', output: '기능명세서_수정본.html', title: '기능명세서' },
  { input: 'ERD_수정본.md',       output: 'ERD_수정본.html',       title: 'ERD 설계서' },
  { input: 'DDD_설계.md',         output: 'DDD_설계.html',         title: 'DDD 설계서' },
  { input: '백엔드_아키텍처.md',   output: '백엔드_아키텍처.html',   title: '백엔드 아키텍처' },
  { input: '구현_체크리스트.md',   output: '구현_체크리스트.html',   title: '구현 체크리스트' },
];

// ────────────────────────────────────────────────────────────────
// Inline processing
// ────────────────────────────────────────────────────────────────
function esc(s) {
  return s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
}

function inline(text) {
  text = esc(text);
  text = text.replace(/\*\*\*(.+?)\*\*\*/g, '<strong><em>$1</em></strong>');
  text = text.replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
  text = text.replace(/\*(.+?)\*/g, '<em>$1</em>');
  text = text.replace(/`([^`]+)`/g, (_, c) => `<code>${c}</code>`);
  text = text.replace(/\[([^\]]+)\]\(([^)]+)\)/g, '<a href="$2">$1</a>');
  return text;
}

// ────────────────────────────────────────────────────────────────
// Block processing (state machine, single pass)
// ────────────────────────────────────────────────────────────────
function mdToHtml(md) {
  const lines = md.split(/\r?\n/);
  let out = '';

  // State
  let inCode = false, codeLang = '', codeLines = [];
  let inTable = false, tableHead = null, tableRows = [];
  let inBq = false, bqLines = [];
  let listStack = [];   // [{tag,indent}]
  let listHtml = '';    // accumulated list html

  function flushCode() {
    if (!inCode) return;
    inCode = false;
    const escaped = codeLines.join('\n').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
    const langBadge = codeLang ? `<span class="code-lang">${codeLang}</span>` : '';
    out += `<div class="code-block">${langBadge}<pre><code>${escaped}</code></pre></div>\n`;
    codeLines = []; codeLang = '';
  }

  function flushTable() {
    if (!tableHead) return;
    out += '<div class="tbl-wrap"><table>\n<thead><tr>';
    tableHead.forEach(h => out += `<th>${inline(h.trim())}</th>`);
    out += '</tr></thead>\n<tbody>';
    tableRows.forEach(row => {
      out += '<tr>';
      row.forEach(c => out += `<td>${inline(c.trim())}</td>`);
      out += '</tr>\n';
    });
    out += '</tbody></table></div>\n';
    tableHead = null; tableRows = []; inTable = false;
  }

  function flushBq() {
    if (!inBq) return;
    out += '<blockquote>' + bqLines.map(l => inline(l)).join('<br>\n') + '</blockquote>\n';
    bqLines = []; inBq = false;
  }

  function flushList() {
    if (listStack.length === 0) return;
    // close all open tags
    while (listStack.length) {
      const {tag} = listStack.pop();
      listHtml += `</${tag}>\n`;
    }
    out += listHtml;
    listHtml = ''; listStack = [];
  }

  function flushAll() { flushTable(); flushList(); flushBq(); }

  for (let i = 0; i < lines.length; i++) {
    const raw = lines[i];

    // ── Code fence ──
    if (raw.startsWith('```')) {
      if (!inCode) {
        flushAll();
        inCode = true;
        codeLang = raw.slice(3).trim();
        codeLines = [];
      } else {
        flushCode();
      }
      continue;
    }
    if (inCode) { codeLines.push(raw); continue; }

    // ── HR ──
    if (/^---+\s*$/.test(raw.trim()) && !raw.startsWith('|')) {
      flushAll();
      out += '<hr>\n';
      continue;
    }

    // ── Heading ──
    const hm = raw.match(/^(#{1,6})\s+(.+)/);
    if (hm) {
      flushAll();
      const lv = hm[1].length;
      const txt = hm[2];
      const id = txt.replace(/[^\w가-힣]/g, '-').replace(/-+/g,'-').toLowerCase();
      out += `<h${lv} id="${id}">${inline(txt)}</h${lv}>\n`;
      continue;
    }

    // ── Blockquote ──
    if (raw.startsWith('> ')) {
      flushTable(); flushList();
      bqLines.push(raw.slice(2));
      inBq = true;
      continue;
    }
    if (inBq && raw.trim() === '') { flushBq(); continue; }
    if (inBq) { bqLines.push(raw); continue; }

    // ── Table ──
    if (raw.includes('|') && (raw.trim().startsWith('|') || /\w.*\|/.test(raw))) {
      const cells = raw.split('|').map(c => c.trim()).filter((_, i, a) => !(i === 0 && _ === '') && !(i === a.length-1 && _ === ''));
      // Separator row?
      if (cells.every(c => /^[-:]+$/.test(c))) continue;
      // Header or body
      if (!tableHead) {
        flushList(); flushBq();
        tableHead = cells;
        inTable = true;
      } else {
        tableRows.push(cells);
      }
      continue;
    }
    if (inTable && !raw.includes('|')) { flushTable(); }

    // ── List items ──
    const cbm = raw.match(/^(\s*)- \[([ xX])\] (.*)/);
    if (cbm) {
      flushTable(); flushBq();
      const indent = cbm[1].length;
      const checked = cbm[2].toLowerCase() === 'x';
      const txt = cbm[3];
      const cls = checked ? 'cb done' : 'cb';
      const icon = checked ? '☑' : '☐';
      adjustListStack(indent, 'ul');
      listHtml += `<li class="${cls}"><span class="ci">${icon}</span> ${inline(txt)}</li>\n`;
      continue;
    }

    const blm = raw.match(/^(\s*)[-*] (.*)/);
    if (blm) {
      flushTable(); flushBq();
      const indent = blm[1].length;
      const txt = blm[2];
      adjustListStack(indent, 'ul');
      listHtml += `<li>${inline(txt)}</li>\n`;
      continue;
    }

    const olm = raw.match(/^(\s*)(\d+)\. (.*)/);
    if (olm) {
      flushTable(); flushBq();
      const indent = olm[1].length;
      const txt = olm[3];
      adjustListStack(indent, 'ol');
      listHtml += `<li>${inline(txt)}</li>\n`;
      continue;
    }

    // ── Empty line ──
    if (raw.trim() === '') {
      flushTable(); flushList(); flushBq();
      continue;
    }

    // ── Paragraph ──
    flushTable(); flushList(); flushBq();
    out += `<p>${inline(raw)}</p>\n`;
  }

  flushCode(); flushAll();
  return out;

  // Manage list nesting
  function adjustListStack(indent, tag) {
    if (listStack.length === 0) {
      listStack.push({tag, indent});
      listHtml += `<${tag} class="lst">\n`;
      return;
    }
    const top = listStack[listStack.length - 1];
    if (indent > top.indent) {
      // go deeper
      listStack.push({tag, indent});
      listHtml += `<${tag} class="lst">\n`;
    } else if (indent < top.indent) {
      // go shallower
      while (listStack.length > 1 && listStack[listStack.length-1].indent > indent) {
        const {tag: t} = listStack.pop();
        listHtml += `</${t}>\n`;
      }
    }
    // same level — just append li
  }
}

// ────────────────────────────────────────────────────────────────
// CSS
// ────────────────────────────────────────────────────────────────
function css() {
  return `
*{box-sizing:border-box;margin:0;padding:0}
body{font-family:'Malgun Gothic','Apple SD Gothic Neo',-apple-system,BlinkMacSystemFont,sans-serif;font-size:15px;line-height:1.75;color:#2c2c2c;background:#f4f3ef}
a{color:#7a5c1e;text-decoration:none}
a:hover{text-decoration:underline}

/* Layout */
.layout{display:flex;min-height:100vh}

/* Sidebar */
.sidebar{width:250px;flex-shrink:0;background:#1e1e1e;color:#ccc;position:fixed;top:0;left:0;bottom:0;overflow-y:auto;z-index:100}
.sb-title{padding:20px 18px 14px;font-size:13px;font-weight:700;color:#f0c040;border-bottom:1px solid #333;letter-spacing:.03em}
.sb-sub{padding:14px 18px 4px;font-size:10.5px;font-weight:700;color:#666;text-transform:uppercase;letter-spacing:.09em}
.sidebar nav a{display:block;padding:7px 18px;font-size:13px;color:#b0b0b0;transition:background .15s,color .15s}
.sidebar nav a:hover{background:#2a2a2a;color:#f0c040;text-decoration:none}
.sidebar nav a.active{background:#2a2a2a;color:#f0c040;border-left:3px solid #f0c040}

/* Main */
.main{margin-left:250px;flex:1;min-width:0}
.ph{background:linear-gradient(135deg,#3d3523 0%,#6b5a2e 100%);color:#fff;padding:38px 48px}
.ph h1{font-size:26px;font-weight:700;margin-bottom:6px}
.ph .psub{font-size:13px;opacity:.7}
.content{max-width:920px;padding:40px 48px}

/* Headings */
h1{font-size:24px;margin:40px 0 14px;color:#1a1a1a;border-bottom:2px solid #c8a84b;padding-bottom:8px}
h2{font-size:19px;margin:34px 0 12px;color:#2a2a2a;padding-left:12px;border-left:4px solid #c8a84b}
h3{font-size:16px;margin:26px 0 10px;color:#333;font-weight:700}
h4{font-size:15px;margin:20px 0 8px;color:#444}
h5,h6{font-size:14px;margin:16px 0 6px;color:#555}
p{margin:8px 0}

/* Code */
code{background:#f0ede6;border:1px solid #d4cfc4;border-radius:3px;padding:1px 5px;font-family:'D2Coding','Consolas','Courier New',monospace;font-size:13px;color:#c0392b}
.code-block{background:#1a1a1a;border-radius:8px;margin:16px 0;overflow:hidden;border:1px solid #333}
.code-lang{display:block;background:#262626;color:#888;font-family:monospace;font-size:11px;padding:5px 14px;border-bottom:1px solid #333}
.code-block pre{padding:16px 18px;overflow-x:auto;margin:0;-webkit-overflow-scrolling:touch}
.code-block code{background:none;border:none;color:#d4d4d4;font-size:13px;padding:0;line-height:1.6}

/* Tables */
.tbl-wrap{overflow-x:auto;margin:16px 0;border-radius:8px;border:1px solid #ddd8ce}
table{border-collapse:collapse;width:100%;min-width:400px}
th{background:#3d3523;color:#f0e8d0;text-align:left;padding:10px 14px;font-size:13px;font-weight:600;white-space:nowrap}
td{padding:9px 14px;font-size:13px;border-bottom:1px solid #ede8e0;vertical-align:top}
tr:last-child td{border-bottom:none}
tr:nth-child(even) td{background:#faf8f5}
tr:hover td{background:#f5f0e8}

/* Lists */
.lst{padding-left:20px;margin:8px 0}
.lst li{margin:4px 0;line-height:1.7}
ul.lst{list-style:none;padding-left:0}
ul.lst>li{padding-left:18px;position:relative}
ul.lst>li::before{content:'▸';color:#c8a84b;position:absolute;left:0;font-size:12px;top:2px}
ul.lst li.cb{padding-left:0}
ul.lst li.cb::before{content:none}
ol.lst{padding-left:22px}

/* Checkboxes */
.cb{list-style:none}
.ci{font-size:15px;margin-right:6px}
.cb.done{color:#276d30}
.cb.done .ci{color:#276d30}
.cb:not(.done) .ci{color:#999}

/* Blockquote */
blockquote{border-left:4px solid #c8a84b;background:#faf8f2;padding:12px 18px;margin:16px 0;font-size:14px;color:#555;border-radius:0 6px 6px 0;line-height:1.7}

/* HR */
hr{border:none;border-top:1px solid #ddd;margin:32px 0}

strong{font-weight:700}
em{font-style:italic}

@media(max-width:768px){.sidebar{display:none}.main{margin-left:0}.content,.ph{padding:24px}}
`;
}

// ────────────────────────────────────────────────────────────────
// Navigation
// ────────────────────────────────────────────────────────────────
function nav(current) {
  const items = [
    ['index.html',            '🏠 홈 (인덱스)'],
    ['기능명세서_수정본.html', '📋 기능명세서'],
    ['ERD_수정본.html',       '🗄️ ERD 설계서'],
    ['DDD_설계.html',         '🏗️ DDD 설계서'],
    ['백엔드_아키텍처.html',   '⚙️ 백엔드 아키텍처'],
    ['구현_체크리스트.html',   '✅ 구현 체크리스트'],
  ];
  return items.map(([f, l]) =>
    `<a href="${f}"${f === current ? ' class="active"' : ''}>${l}</a>`
  ).join('\n');
}

// ────────────────────────────────────────────────────────────────
// Full page wrapper
// ────────────────────────────────────────────────────────────────
function page(title, body, filename) {
  return `<!DOCTYPE html>
<html lang="ko">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width,initial-scale=1.0">
<title>${title} — 나눔터</title>
<style>${css()}</style>
</head>
<body>
<div class="layout">
  <aside class="sidebar">
    <div class="sb-title">🏪 나눔터<br>개발 문서</div>
    <nav>
      <div class="sb-sub">문서 목록</div>
      ${nav(filename)}
    </nav>
  </aside>
  <div class="main">
    <div class="ph">
      <h1>${title}</h1>
      <div class="psub">나눔·경매 기반 중고거래 플랫폼 — 설계 문서</div>
    </div>
    <div class="content">
${body}
    </div>
  </div>
</div>
</body>
</html>`;
}

// ────────────────────────────────────────────────────────────────
// Index page
// ────────────────────────────────────────────────────────────────
function indexPage() {
  const cards = [
    ['기능명세서_수정본.html', '📋', '기능명세서',    'F01~F121 기능 요구사항, R01~R32 비즈니스 규칙, API 설계 초안'],
    ['ERD_수정본.html',       '🗄️', 'ERD 설계서',    '18개 테이블 DDL, 인덱스, 제약조건, 변경 이력'],
    ['DDD_설계.html',         '🏗️', 'DDD 설계서',    '바운디드 컨텍스트, 애그리거트 설계, 도메인 이벤트 카탈로그'],
    ['백엔드_아키텍처.html',   '⚙️', '백엔드 아키텍처','기술 스택, 패키지 구조, 레이어 책임, API 컨벤션'],
    ['구현_체크리스트.html',   '✅', '구현 체크리스트','Sprint 0~12 구현 단위 작업 목록 및 진행 상태'],
  ];

  const cardHtml = cards.map(([href, icon, title, desc]) => `
    <a href="${href}" style="text-decoration:none">
      <div style="background:#fff;border:1px solid #e0d8cc;border-radius:10px;padding:24px;transition:box-shadow .2s,transform .2s;cursor:pointer" onmouseover="this.style.boxShadow='0 4px 16px rgba(0,0,0,.12)';this.style.transform='translateY(-2px)'" onmouseout="this.style.boxShadow='';this.style.transform=''">
        <div style="font-size:34px;margin-bottom:10px">${icon}</div>
        <h3 style="font-size:16px;margin-bottom:8px;color:#3d3523">${title}</h3>
        <p style="font-size:13px;color:#777;line-height:1.6">${desc}</p>
      </div>
    </a>`).join('');

  const body = `
<h1 style="border:none;padding:0;margin-bottom:8px">나눔터 개발 문서</h1>
<p style="color:#666;margin-bottom:32px">나눔·경매 기반 중고거래 플랫폼의 설계 및 구현 문서 모음입니다.</p>

<div style="display:grid;grid-template-columns:repeat(auto-fill,minmax(260px,1fr));gap:18px;margin:0 0 40px">
  ${cardHtml}
</div>

<h2>기술 스택</h2>
<div class="tbl-wrap" style="margin-top:16px"><table>
<thead><tr><th>분류</th><th>기술</th><th>비고</th></tr></thead>
<tbody>
<tr><td>언어/프레임워크</td><td><code>Java 17</code> + <code>Spring Boot 4.0.6</code></td><td>Gradle 빌드</td></tr>
<tr><td>Persistence</td><td><code>MyBatis</code> (4.0.1)</td><td>JPA 금지</td></tr>
<tr><td>DB</td><td><code>MySQL 8.x</code></td><td>Flyway 마이그레이션</td></tr>
<tr><td>인증</td><td><code>Spring Security</code> + <code>jjwt 0.12.6</code></td><td>Access/Refresh JWT</td></tr>
<tr><td>실시간</td><td><code>WebSocket</code> + STOMP + SockJS</td><td>채팅·입찰·알림</td></tr>
<tr><td>스케줄러</td><td><code>@Scheduled</code> + ShedLock 5.16.0</td><td>경매 마감 1분 주기</td></tr>
<tr><td>결제</td><td>Toss Payments (<code>PgClient</code> 추상화)</td><td>MockPgClient 개발용</td></tr>
<tr><td>프론트엔드</td><td><code>Vue 3</code> Composition API + Pinia + TypeScript</td><td>Vite, port 5173</td></tr>
</tbody>
</table></div>

<h2>Sprint 진행 상태</h2>
<div class="tbl-wrap" style="margin-top:16px"><table>
<thead><tr><th>스프린트</th><th>범위</th><th>상태</th></tr></thead>
<tbody>
<tr><td>Sprint 0</td><td>기반 세팅 / Flyway / 보안 / 스토리지</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 1</td><td>회원 / 인증</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 2</td><td>게시글 / 이미지 / 찜</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 3</td><td>나눔</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 4</td><td>경매 / 입찰 / 마감</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 5</td><td>거래 / 채팅</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 6</td><td>결제</td><td>⏳ 미착수</td></tr>
<tr><td>Sprint 7~12</td><td>온도·알림·신고·공지·관리자·마무리</td><td>⏳ 미착수</td></tr>
</tbody>
</table></div>
`;
  return page('나눔터 개발 문서 홈', body, 'index.html');
}

// ────────────────────────────────────────────────────────────────
// Run
// ────────────────────────────────────────────────────────────────
files.forEach(({input, output, title}) => {
  const src = path.join(docsDir, input);
  const md  = fs.readFileSync(src, 'utf8');
  const html = page(title, mdToHtml(md), output);
  fs.writeFileSync(path.join(outputDir, output), html, 'utf8');
  console.log(`✅  ${output}`);
});

fs.writeFileSync(path.join(outputDir, 'index.html'), indexPage(), 'utf8');
console.log('✅  index.html');
console.log('\n🎉  완료! docs/html/index.html 을 브라우저에서 여세요.');
