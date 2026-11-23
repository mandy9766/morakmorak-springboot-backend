import http, { expectedStatuses, setResponseCallback } from 'k6/http'
import { check, sleep } from 'k6'
import { Counter } from 'k6/metrics'

setResponseCallback(expectedStatuses({ min: 200, max: 499 }))

const BASE_URL = (__ENV.BASE_URL || 'http://localhost:8081').replace(/\/$/, '')
const AUCTION_ID = __ENV.AUCTION_ID
const MODE = (__ENV.MODE || 'spike').toLowerCase()
const VUS = Number(__ENV.VUS || 10)
const ITERATIONS = Number(__ENV.ITERATIONS || 1)
const DURATION = __ENV.DURATION || '2m'
const USER_COUNT = Number(__ENV.USER_COUNT || VUS)
const START_PRICE = Number(__ENV.START_PRICE || 10000)
const BID_STEP = Number(__ENV.BID_STEP || 100)
const CHARGE_AMOUNT = Number(__ENV.CHARGE_AMOUNT || 100000000)
const RUN_ID = __ENV.RUN_ID || new Date().toISOString().replace(/[-:.TZ]/g, '').slice(0, 14)
const PASSWORD = __ENV.PASSWORD || 'K6pass1234'

function scenarios() {
  if (MODE === 'load') {
    return {
      bid_load: {
        executor: 'constant-vus',
        vus: VUS,
        duration: DURATION,
        gracefulStop: __ENV.GRACEFUL_STOP || '30s',
      },
    }
  }

  return {
    bid_spike: {
      executor: 'per-vu-iterations',
      vus: VUS,
      iterations: ITERATIONS,
      maxDuration: __ENV.MAX_DURATION || '30s',
    },
  }
}

export const options = {
  setupTimeout: '5m',
  scenarios: scenarios(),
  thresholds: {
    checks: ['rate>0.95'],
    http_req_duration: ['p(95)<2000'],
    http_req_failed: ['rate<0.05'],
    auction_bid_server_error_total: ['count==0'],
  },
  summaryTrendStats: ['avg', 'min', 'med', 'max', 'p(90)', 'p(95)', 'p(99)'],
}

const bidSuccess = new Counter('auction_bid_success_total')
const bidRejected = new Counter('auction_bid_rejected_total')
const bidServerError = new Counter('auction_bid_server_error_total')

function jsonHeaders(token) {
  const headers = { 'Content-Type': 'application/json' }
  if (token) headers.Authorization = `Bearer ${token}`
  return { headers }
}

function body(res) {
  try {
    return res.json()
  } catch {
    return {}
  }
}

function signup(email, nickname) {
  const res = http.post(
    `${BASE_URL}/api/auth/signup`,
    JSON.stringify({ email, password: PASSWORD, nickname }),
    jsonHeaders(),
  )
  if ([200, 201].includes(res.status)) return

  const data = body(res)
  if (res.status === 409 && data.code === 'EMAIL_DUPLICATED') return

  throw new Error(`signup failed for ${email}: status=${res.status} body=${res.body}`)
}

function login(email) {
  const res = http.post(
    `${BASE_URL}/api/auth/login`,
    JSON.stringify({ email, password: PASSWORD }),
    jsonHeaders(),
  )
  const data = body(res)
  if (res.status !== 200 || !data.accessToken) {
    throw new Error(`login failed for ${email}: status=${res.status} body=${res.body}`)
  }
  return data.accessToken
}

function charge(token, amount, index) {
  const res = http.post(
    `${BASE_URL}/api/wallet/charge`,
    JSON.stringify({
      amount,
      pgPaymentKey: `k6-wallet-charge-${RUN_ID}-${index}`,
    }),
    jsonHeaders(token),
  )
  if (res.status !== 200) {
    throw new Error(`wallet charge failed: status=${res.status} body=${res.body}`)
  }
}

export function setup() {
  if (!AUCTION_ID) {
    throw new Error('AUCTION_ID is required. Example: k6 run -e AUCTION_ID=1 k6/bid-spike.js')
  }

  const users = []
  for (let i = 1; i <= USER_COUNT; i += 1) {
    const email = `k6-bidder-${RUN_ID}-${i}@example.com`
    const nickname = `k6-${RUN_ID}-${i}`

    signup(email, nickname)

    const token = login(email)
    charge(token, CHARGE_AMOUNT, i)
    users.push({ email, token })
  }

  return { users }
}

export default function (data) {
  const user = data.users[(__VU - 1) % data.users.length]
  const bidPrice = START_PRICE + (((__ITER * VUS) + __VU) * BID_STEP)

  const res = http.post(
    `${BASE_URL}/api/auctions/${AUCTION_ID}/bids`,
    JSON.stringify({ bidPrice }),
    jsonHeaders(user.token),
  )

  const ok = check(res, {
    'bid has no server error': (r) => r.status < 500,
    'bid response is expected': (r) => [200, 400, 403, 409].includes(r.status),
  })

  if (res.status === 200) {
    bidSuccess.add(1)
  } else if (res.status >= 500) {
    bidServerError.add(1)
  } else {
    bidRejected.add(1)
  }

  if (!ok) {
    console.error(`unexpected bid response: status=${res.status} body=${res.body}`)
  }

  sleep(Number(__ENV.SLEEP || 0))
}
