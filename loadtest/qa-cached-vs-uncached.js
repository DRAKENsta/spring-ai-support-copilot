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
const KEYCLOAK = __ENV.KEYCLOAK_URL || 'http://localhost:8180';
const USER = __ENV.KC_USER || 'loadtest';
const PASSWORD = __ENV.KC_PASSWORD || 'loadtest';

export function setup() {
  const res = http.post(
    `${KEYCLOAK}/realms/ledgerly/protocol/openid-connect/token`,
    {
      grant_type: 'password',
      client_id: 'copilot-cli',
      username: USER,
      password: PASSWORD,
    },
  );
  check(res, { 'token 200': (r) => r.status === 200 });
  return { token: res.json('access_token') };
}

function headers(token) {
  return { headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` } };
}

export function uncachedAsk(data) {
  const q = `How long is the refund window? unique=${__VU}-${__ITER}-${Date.now()}`;
  const res = http.post(`${BASE}/api/v1/qa`, JSON.stringify({ question: q, product: 'billing' }), headers(data.token));
  uncached.add(res.timings.duration);
  check(res, { 'uncached 200': (r) => r.status === 200 });
}

export function cachedAsk(data) {
  const res = http.post(
    `${BASE}/api/v1/qa`,
    JSON.stringify({ question: 'How long is the first-subscription refund window?', product: 'billing' }),
    headers(data.token),
  );
  cached.add(res.timings.duration);
  check(res, { 'cached 200': (r) => r.status === 200 });
  sleep(0.1);
}
