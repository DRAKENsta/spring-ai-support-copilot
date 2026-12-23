import http from 'k6/http';
import { check, sleep } from 'k6';
import { Trend } from 'k6/metrics';

const uncached = new Trend('qa_uncached_ms');
const cached = new Trend('qa_cached_ms');

export const options = {
  scenarios: {
    uncached: {
      executor: 'constant-vus',
      vus: 1,
      duration: '90s',
      exec: 'uncachedAsk',
    },
    cached: {
      executor: 'constant-vus',
      vus: 4,
      duration: '40s',
      startTime: '95s',
      exec: 'cachedAsk',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.2'],
  },
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const KEY = __ENV.API_KEY || 'loadtest-key-ledgerly';

function headers() {
  return { headers: { 'Content-Type': 'application/json', 'X-API-Key': KEY } };
}

export function uncachedAsk() {
  const q = `How long is the refund window? unique=${__VU}-${__ITER}-${Date.now()}`;
  const res = http.post(`${BASE}/api/v1/qa`, JSON.stringify({ question: q, product: 'billing' }), headers());
  uncached.add(res.timings.duration);
  check(res, { 'uncached 200': (r) => r.status === 200 });
}

export function cachedAsk() {
  const res = http.post(
    `${BASE}/api/v1/qa`,
    JSON.stringify({ question: 'How long is the first-subscription refund window?', product: 'billing' }),
    headers(),
  );
  cached.add(res.timings.duration);
  check(res, { 'cached 200': (r) => r.status === 200 });
  sleep(0.1);
}
