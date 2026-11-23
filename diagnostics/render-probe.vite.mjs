import fs from 'node:fs/promises';
import path from 'node:path';

// Diagnostic-only transforms. Product source files are never rewritten.
export default function renderProbe(options = {}) {
  let exportSequence = 0;
  const recorder = `(() => {
    performance.setResourceTimingBufferSize(2000);
    const state = { version: 1, at: new Date().toISOString(), visibility: document.visibilityState, records: [], longTasks: [] };
    const write = () => {
      const el = document.getElementById('morak-render-diagnostics');
      el.textContent = JSON.stringify(state);
      el.dataset.complete = String(state.records.filter(r => r.secondFrameMs != null).length >= 2);
      if (el.dataset.complete === 'true' && !state.exported) {
        state.exported = true;
        fetch('/__morak_render_metrics', { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(state) }).catch(() => {});
      }
    };
    try { new PerformanceObserver(list => {
      for (const entry of list.getEntries()) state.longTasks.push({ startTime: entry.startTime, duration: entry.duration });
    }).observe({ type: 'longtask', buffered: true }); } catch {}
    window.__morakRender = {
      afterData(type, startedMs, dataReadyMs, titles, nextTick) {
        const record = { type, startedMs, dataReadyMs, expectedCards: titles.length, visibility: document.visibilityState };
        const resources = performance.getEntriesByType('resource').filter(e => {
          try { const u = new URL(e.name); return u.pathname === '/api/posts' && u.searchParams.get('tradeType') === type; } catch { return false; }
        });
        const resource = resources.at(-1);
        if (resource) record.network = { name: resource.name, startTime: resource.startTime, requestStart: resource.requestStart,
          responseStart: resource.responseStart, responseEnd: resource.responseEnd, duration: resource.duration,
          transferSize: resource.transferSize, encodedBodySize: resource.encodedBodySize, decodedBodySize: resource.decodedBodySize };
        state.records.push(record);
        nextTick(() => {
          record.domReadyMs = performance.now();
          const heading = type === 'DONATION' ? '나눔' : '경매';
          const section = [...document.querySelectorAll('section.section')].find(s => s.querySelector('h2')?.textContent.includes(heading));
          record.actualCards = section?.querySelectorAll('.post-card').length ?? 0;
          record.domContainsAllTitles = titles.every(t => section?.textContent.includes(t));
          record.vueMeasures = performance.getEntriesByType('measure')
            .filter(e => e.startTime >= dataReadyMs && e.startTime <= record.domReadyMs && e.name.includes('MainView'))
            .map(e => ({ name: e.name, startTime: e.startTime, duration: e.duration }));
          requestAnimationFrame(() => requestAnimationFrame(() => {
            record.secondFrameMs = performance.now();
            record.dataToDomMs = record.domReadyMs - dataReadyMs;
            if (resource) {
              record.responseEndToDataMs = dataReadyMs - resource.responseEnd;
              record.responseEndToDomMs = record.domReadyMs - resource.responseEnd;
              record.responseEndToSecondFrameMs = record.secondFrameMs - resource.responseEnd;
              record.ttfbMs = resource.responseStart - resource.requestStart;
              record.longTasksAfterResponse = state.longTasks.filter(t => t.startTime < record.secondFrameMs && t.startTime + t.duration > resource.responseEnd);
            }
            state.visibility = document.visibilityState;
            write();
          }));
          write();
        });
      }
    };
    write();
  })();`;
  return {
    name: 'morak-render-probe', enforce: 'pre',
    transformIndexHtml() {
      return [
        { tag: 'script', attrs: { id: 'morak-render-diagnostics', type: 'application/json', 'data-complete': 'false' }, children: '{}', injectTo: 'head-prepend' },
        { tag: 'script', children: recorder, injectTo: 'head' },
      ];
    },
    transform(code, id) {
      const normalized=id.replaceAll('\\', '/').split('?')[0];
      if (normalized.endsWith('/src/main.ts')) {
        if (!code.includes('createApp(App)')) throw new Error('Cannot instrument main.ts');
        return code.replace('createApp(App)', "const renderDiagnosticApp = createApp(App)\nrenderDiagnosticApp.config.performance = true\nrenderDiagnosticApp");
      }
      if (normalized.endsWith('/src/stores/postStore.ts')) {
        if (!code.includes('async loadSection(tradeType: TradeType) {') || !code.includes("section.status = 'loaded'")) throw new Error('Cannot instrument loadSection');
        return "import { nextTick as __renderNextTick } from 'vue'\n" + code
          .replace('async loadSection(tradeType: TradeType) {', 'async loadSection(tradeType: TradeType) {\n      const __renderStart = performance.now()')
          .replace('section.posts = section.page === 0 ?', 'const __renderDataReady = performance.now()\n        section.posts = section.page === 0 ?')
          .replace("section.status = 'loaded'", "section.status = 'loaded'\n        ;(window as any).__morakRender?.afterData(tradeType, __renderStart, __renderDataReady, section.posts.map(p => p.title), __renderNextTick)");
      }
    },
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        if (req.url === '/__morak_render_metrics' && req.method === 'POST' && options.outputDirectory) {
          let body = '';
          req.setEncoding('utf8');
          req.on('data', chunk => { body += chunk; });
          req.on('end', async () => {
            try {
              const metrics = JSON.parse(body);
              const control = JSON.parse(await fs.readFile(path.join(options.outputDirectory, 'control.json'), 'utf8'));
              metrics.serverPhaseAtExport = control.phase;
              metrics.exportedAt = new Date().toISOString();
              const filename = `browser-${control.phase}-${String(++exportSequence).padStart(3, '0')}.json`;
              await fs.writeFile(path.join(options.outputDirectory, filename), JSON.stringify(metrics, null, 2));
              res.statusCode = 204;
              res.end();
            } catch (error) { res.statusCode = 500; res.end(String(error)); }
          });
          return;
        }
        if (req.url?.split('?')[0] !== '/diagnostic-fixture.svg') return next();
        res.setHeader('Content-Type', 'image/svg+xml');
        res.setHeader('Cache-Control', 'public, max-age=3600');
        res.end('<svg xmlns="http://www.w3.org/2000/svg" width="320" height="240"><rect width="320" height="240" fill="#eee8df"/><circle cx="160" cy="120" r="60" fill="#bc8558"/></svg>');
      });
    },
  };
}
