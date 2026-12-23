import http from 'k6/http';
import { check } from 'k6';
import { Counter } from 'k6/metrics';

const limited = new Counter('rate_limited');
const allowed = new Counter('rate_allowed');

export const options = {
  vus: 4,
  duration: '20s',
};

const BASE = __ENV.BASE_URL || 'http://localhost:8080';
const KEY = __ENV.API_KEY || 'ratelimit-key-ledgerly';

export default function () {
  const res = http.post(
    `${BASE}/api/v1/qa`,
    JSON.stringify({ question: 'How long is the first-subscription refund window?', product: 'billing' }),
    { headers: { 'Content-Type': 'application/json', 'X-API-Key': KEY } },
  );
  if (res.status === 429) {
    limited.add(1);
  } else if (res.status === 200) {
    allowed.add(1);
  }
  check(res, { '200 or 429': (r) => r.status === 200 || r.status === 429 });
}
