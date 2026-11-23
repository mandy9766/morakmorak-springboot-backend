import fs from 'node:fs/promises';
import path from 'node:path';
const directory = process.argv[2];
const read = async file => (await fs.readFile(path.join(directory, file), 'utf8')).replace(/^\uFEFF/, '');
const rows = (await read('jvm.csv')).trim().split(/\r?\n/);
const headers = rows.shift().split(',');
const jvm = rows.map(row => Object.fromEntries(row.split(',').map((value, i) => [headers[i], i < 2 ? value : Number(value)])));
const quantile = (array, p) => array.length ? [...array].sort((a,b) => a-b)[Math.max(0, Math.ceil(array.length*p)-1)] : null;
const stats = array => {
  const sorted=[...array].sort((a,b)=>a-b);
  return { count:array.length, min:sorted[0] ?? null,
    median:sorted.length ? (sorted[Math.floor((sorted.length-1)/2)]+sorted[Math.floor(sorted.length/2)])/2 : null,
    p95:quantile(sorted,.95), max:sorted.at(-1) ?? null,
    mean:sorted.length ? sorted.reduce((a,b)=>a+b,0)/sorted.length : null };
};
const result = { jvm: {}, http: {}, docker: {}, threadDumps: {} };
for (const phase of new Set(jvm.map(r => r.phase))) {
  const subset = jvm.filter(r => r.phase === phase);
  const summary = { samples: subset.length, from: subset[0].at, to: subset.at(-1).at };
  for (const key of ['processCpuPercent','hostCpuPercent','heapUsedBytes','heapCommittedBytes','heapMaxBytes','hostFreeMemoryBytes','liveThreads','hikariActive','hikariPending']) {
    summary[key] = stats(subset.map(r=>r[key]).filter(n=>n>=0));
  }
  summary.gcCountDelta = subset.at(-1).gcCount - subset[0].gcCount;
  summary.gcTimeDeltaMs = subset.at(-1).gcTimeMs - subset[0].gcTimeMs;
  summary.maxSampleGcTimeDeltaMs = Math.max(0,...subset.slice(1).map((r,i)=>r.gcTimeMs-subset[i].gcTimeMs));
  result.jvm[phase] = summary;
}
const http = (await read('http-timing.jsonl')).trim().split(/\r?\n/).map(line=>JSON.parse(line));
for (const stage of new Set(http.map(r=>r.stage))) {
  result.http[stage] = {};
  for (const target of new Set(http.filter(r=>r.stage===stage).map(r=>r.target))) {
    const subset=http.filter(r=>r.stage===stage && r.target===target);
    result.http[stage][target]={ samples: subset.length,
      ttfbMs: stats(subset.map(r=>r.metrics.time_starttransfer*1000)),
      totalMs: stats(subset.map(r=>r.metrics.time_total*1000)),
      connectMs: stats(subset.map(r=>r.metrics.time_connect*1000)),
      codes: [...new Set(subset.map(r=>r.metrics.http_code))] };
  }
}
const docker = (await read('docker-stats.jsonl')).trim().split(/\r?\n/).map(line=>JSON.parse(line));
for (const phase of new Set(docker.map(r=>r.phase))) {
  result.docker[phase]={};
  for (const name of new Set(docker.flatMap(r=>r.containers.map(c=>c.Name)))) {
    const subset=docker.filter(r=>r.phase===phase).flatMap(r=>r.containers).filter(c=>c.Name===name);
    result.docker[phase][name]={ samples: subset.length, cpuPercent: stats(subset.map(c=>parseFloat(c.CPUPerc))),
      memoryLast:subset.at(-1)?.MemUsage, memoryPercent:stats(subset.map(c=>parseFloat(c.MemPerc))) };
  }
}
for (const name of ['idle-before','baseline','redis']) {
  try {
    const text=await read(`${name}-threads.txt`);
    const workers=text.split(/\r?\n\r?\n/).filter(block=>/^"http-nio.*-exec-/m.test(block));
    const waiting=workers.filter(block=>block.includes('HikariPool.getConnection'));
    result.threadDumps[name]={ httpWorkerThreads: workers.length, hikariWaiting:waiting.length,
      hikariWaitingMemberLookup:waiting.filter(b=>/MemberService.*getById/.test(b)).length,
      hikariWaitingBidTransaction:waiting.filter(b=>/AuctionConfirmProcessor.*confirmBid/.test(b)).length,
      hikariWaitingList:waiting.filter(b=>/PostService.*list/.test(b)).length,
      mysqlSocketWait:workers.filter(b=>b.includes('com.mysql.cj.protocol') && /NioSocketImpl.*Read|SocketInputStream.read/.test(b)).length };
  } catch {}
}
await fs.writeFile(path.join(directory,'analysis.json'), JSON.stringify(result,null,2));
console.log(JSON.stringify(result,null,2));
