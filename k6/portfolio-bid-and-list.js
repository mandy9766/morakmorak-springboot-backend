import http from 'k6/http'
import execution from 'k6/execution'
import { check, sleep } from 'k6'
import { Counter, Trend } from 'k6/metrics'

// Accounts and balances are prepared by the isolated server before k6 starts.
const fixture = JSON.parse(open(__ENV.FIXTURE_PATH))
const bidVus = Number(__ENV.BID_VUS || 200)
const readerVus = Number(__ENV.READER_VUS || 2)
const duration = __ENV.DURATION || '60s'
if (bidVus < 1 || bidVus > fixture.tokens.length || readerVus < 1) {
  throw new Error('Invalid VU counts for the prepared fixture')
}

export const options = {
  scenarios: {
    bids: { executor: 'constant-vus', exec: 'bid', vus: bidVus, duration, gracefulStop: '60s' },
    lists: { executor: 'constant-vus', exec: 'list', vus: readerVus, duration, gracefulStop: '60s' },
  },
  thresholds: {
    checks: ['rate==1'],
    unexpected_responses: ['count==0'],
    bid_accepted: ['count>0'],
    list_requests: ['count>0'],
  },
  summaryTrendStats: ['count', 'avg', 'med', 'p(95)', 'p(99)', 'max'],
}

const bidDuration = new Trend('bid_all_ms', true)
const successDuration = new Trend('bid_success_ms', true)
const rejectedDuration = new Trend('bid_rejected_ms', true)
const listDuration = new Trend('list_ms', true)
const accepted = new Counter('bid_accepted')
const busy = new Counter('bid_busy_409')
const priceRejected = new Counter('bid_price_rejected_400')
const unexpected = new Counter('unexpected_responses')
const listRequests = new Counter('list_requests')

export function bid() {
  // Globally unique increasing proposals; arrival order can still produce expected 400s.
  const sequence = execution.scenario.iterationInTest + 1
  const token = fixture.tokens[(execution.vu.idInTest - 1) % fixture.tokens.length]
  const started = Date.now()
  const res = http.post(`${fixture.baseUrl}/api/auctions/${fixture.auctionId}/bids`,
    JSON.stringify({ bidPrice: fixture.startPrice + sequence * fixture.bidStep }), {
      headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json' },
      tags: { name: 'auction_bid' }, timeout: '60s',
      responseCallback: http.expectedStatuses(200, 400, 409),
    })
  const elapsed = Date.now() - started
  bidDuration.add(elapsed)
  let code = ''
  try { code = res.json('code') || '' } catch (_) { /* Transport/invalid body is unexpected below. */ }
  const isBusy = res.status === 409 && code === 'AUCTION_BID_BUSY'
  const isPriceRejected = res.status === 400 && code === 'BID_PRICE_INVALID'
  const ok = res.status === 200 || isBusy || isPriceRejected
  check(res, { 'bid accepted or documented contention rejection': () => ok })
  unexpected.add(ok ? 0 : 1)
  accepted.add(res.status === 200 ? 1 : 0)
  busy.add(isBusy ? 1 : 0)
  priceRejected.add(isPriceRejected ? 1 : 0)
  if (res.status === 200) successDuration.add(elapsed)
  else rejectedDuration.add(elapsed)
  if (!ok && execution.vu.iterationInScenario === 0) console.error(`Unexpected bid: ${res.status} ${res.body}`)
}

export function list() {
  const started = Date.now()
  const res = http.get(`${fixture.baseUrl}${fixture.listPath}`, {
    tags: { name: 'post_list' }, timeout: '60s', responseCallback: http.expectedStatuses(200),
  })
  listDuration.add(Date.now() - started)
  listRequests.add(1)
  let valid = false
  try { valid = res.status === 200 && res.json('content').length === 10 } catch (_) { /* Checked below. */ }
  check(res, { 'list returns ten fixture posts': () => valid })
  unexpected.add(valid ? 0 : 1)
  sleep(0.1)
}

export function handleSummary(data) {
  return {
    [__ENV.SUMMARY_PATH]: JSON.stringify(data, null, 2),
    stdout: `\nSaved k6 metrics to ${__ENV.SUMMARY_PATH}\n`,
  }
}
