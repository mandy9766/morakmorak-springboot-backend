import fs from 'node:fs/promises';
import path from 'node:path';
import http from 'node:http';
import { performance } from 'node:perf_hooks';

const [directory, mode, durationArgument = '120'] = process.argv.slice(2);
if (!directory || !['baseline', 'redis'].includes(mode)) throw new Error('Usage: node diagnostics/web-resource-load.mjs <result directory> baseline|redis [seconds]');
const fixture = JSON.parse(await fs.readFile(path.join(directory, 'fixture.json'), 'utf8'));
const seconds = Number(durationArgument);
const agent = new http.Agent({ keepAlive: true, maxSockets: 220 });
const requests = [];
let price = 1000;
await fs.writeFile(path.join(directory, `start-${mode}.signal`), new Date().toISOString());
while (JSON.parse(await fs.readFile(path.join(directory, 'control.json'), 'utf8')).phase !== `${mode}-load`) {
  await new Promise(resolve => setTimeout(resolve, 100));
}
const startedAt = new Date().toISOString();
const started = performance.now();
const deadline = started + seconds * 1000;
const auctionId = fixture[`${mode}AuctionId`];
function bid(token) {
  return new Promise(resolve => {
    const begin = performance.now();
    const at = new Date().toISOString();
    const body = JSON.stringify({ bidPrice: price += 100 });
    const request = http.request(`${fixture.baseUrl}/api/auctions/${auctionId}/bids`, {
      agent, method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'Content-Length': Buffer.byteLength(body) }
    }, response => {
      let content = '';
      response.setEncoding('utf8');
      response.on('data', chunk => content += chunk);
      response.on('end', () => {
        let code = 'UNKNOWN';
        try { code = response.statusCode === 200 ? 'OK' : JSON.parse(content).code; } catch {}
        requests.push({ at, status: response.statusCode, code, durationMs: performance.now() - begin });
        resolve();
      });
    });
    request.setTimeout(60000, () => request.destroy(new Error('timeout')));
    request.on('error', error => { requests.push({ at, status: 0, code: error.message, durationMs: performance.now() - begin }); resolve(); });
    request.end(body);
  });
}
await Promise.all(fixture.tokens.slice(0, 200).map(async token => {
  while (performance.now() < deadline) await bid(token);
}));
const completionMs = performance.now() - started;
agent.destroy();
await fs.writeFile(path.join(directory, `${mode}-requests.csv`), 'at,status,code,durationMs\n' + requests.map(r => `${r.at},${r.status},${r.code},${r.durationMs.toFixed(6)}`).join('\n') + '\n');
function stats(rows) {
  const sorted = rows.map(r => r.durationMs).sort((a, b) => a - b);
  const percentile = p => sorted.length ? sorted[Math.max(0, Math.ceil(sorted.length * p) - 1)] : null;
  return { count: rows.length, p50Ms: percentile(.5), p95Ms: percentile(.95), p99Ms: percentile(.99) };
}
const result = { mode, startedAt, finishedAt: new Date().toISOString(), vus: 200, automatedListReaders: 0,
  seconds, completionMs, all: stats(requests), successful: stats(requests.filter(r => r.status === 200)),
  statuses: Object.fromEntries([...new Set(requests.map(r => `${r.status}:${r.code}`))].map(key => [key, requests.filter(r => `${r.status}:${r.code}` === key).length])) };
await fs.writeFile(path.join(directory, `${mode}-summary.json`), JSON.stringify(result, null, 2));
await fs.writeFile(path.join(directory, `${mode}-done.signal`), new Date().toISOString());
console.log(JSON.stringify(result));
