import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  stages: [
    { duration: '30s', target: 50 },
    { duration: '1m', target: 100 },
    { duration: '30s', target: 0 },
  ],
  thresholds: {
    http_req_duration: ['p(95)<2000'],
    http_req_failed: ['rate<0.05'],
  },
};

const BASE = __ENV.API_URL || 'http://localhost:8080/api/v1';

export default function () {
  const loginRes = http.post(
    `${BASE}/auth/login`,
    JSON.stringify({ email: 'customer@resolveai.dev', password: 'Demo1234!' }),
    { headers: { 'Content-Type': 'application/json' } },
  );
  check(loginRes, { 'login ok': (r) => r.status === 200 });
  const token = loginRes.json('accessToken');

  const headers = {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json',
  };

  const tickets = http.get(`${BASE}/tickets?page=0&size=20`, { headers });
  check(tickets, { 'tickets ok': (r) => r.status === 200 });

  const kb = http.get(`${BASE}/knowledge-articles?q=login&size=10`, { headers });
  check(kb, { 'kb search ok': (r) => r.status === 200 });

  sleep(1);
}
