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
const KEYCLOAK = __ENV.KEYCLOAK_URL || 'http://localhost:8180';
const USER = __ENV.KC_USER || 'ratelimit';
const PASSWORD = __ENV.KC_PASSWORD || 'ratelimit';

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

export default function (data) {
  const res = http.post(
    `${BASE}/api/v1/qa`,
    JSON.stringify({ question: 'How long is the first-subscription refund window?', product: 'billing' }),
    { headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${data.token}` } },
  );
  if (res.status === 429) {
    limited.add(1);
  } else if (res.status === 200) {
    allowed.add(1);
  }
  check(res, { '200 or 429': (r) => r.status === 200 || r.status === 429 });
}
