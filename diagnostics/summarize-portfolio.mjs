import fs from 'node:fs/promises';
import path from 'node:path';

const directory = process.argv[2];
const read = async name => JSON.parse((await fs.readFile(path.join(directory, name), 'utf8')).replace(/^\uFEFF/, ''));
const run = await read('run.json');
const raw = await read('k6-summary.json');
const integrity = await read('integrity.json');
const initial = await read('initial-state.json');
const metrics = raw.metrics;
const values = name => metrics?.[name]?.values ?? metrics?.[name];
const result = {
  ...run, initialChecksumsVerified: initial.checksumsMatch,
  bidAll: values('bid_all_ms'), bidSuccess: values('bid_success_ms'),
  bidRejected: values('bid_rejected_ms'), list: values('list_ms'),
  accepted: values('bid_accepted'), busy409: values('bid_busy_409'),
  priceRejected400: values('bid_price_rejected_400'), unexpected: values('unexpected_responses'),
  integrity,
};
if (!result.bidAll || !result.list || !result.accepted) throw new Error('Unrecognized k6 metric schema; inspect k6-summary.json');
if (!initial.checksumsMatch || Object.values(integrity.violations).some(n => n !== 0)) throw new Error('Initial state/integrity check failed');
await fs.writeFile(path.join(directory, 'summary.json'), JSON.stringify(result, null, 2));
const report = [
  `LOCAL REPRODUCTION | ${run.mode} | ${run.kind}`,
  `Bids: ${run.bidVus} VU | Lists: ${run.readerVus} VU | Duration: ${run.durationSeconds}s | Hikari max: 10`,
  `Initial DB checksums identical: ${initial.checksumsMatch}`,
  `Bid ALL p95: ${result.bidAll['p(95)']} ms (includes contention rejections)`,
  `Bid SUCCESS p95: ${result.bidSuccess?.['p(95)'] ?? 'n/a'} ms`,
  `List p95: ${result.list['p(95)']} ms`,
  `Accepted: ${result.accepted.count} | Busy 409: ${result.busy409?.count ?? 0} | Price 400: ${result.priceRejected400?.count ?? 0}`,
  `Unexpected responses: ${result.unexpected?.count ?? 0} | Integrity violations: ${Object.values(integrity.violations).reduce((a, b) => a + b, 0)}`,
  `k6 exit code: ${run.k6ExitCode}`,
].join('\n') + '\n';
await fs.writeFile(path.join(directory, 'report.txt'), report);
console.log(report);
