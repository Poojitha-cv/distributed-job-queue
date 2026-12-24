import http from 'k6/http';
import { check } from 'k6';

const url = 'http://localhost:8080';
const json = { 'Content-Type': 'application/json' };
export const options = { scenarios: { submit: { executor: 'shared-iterations', vus: 50, iterations: 10000, maxDuration: '10m' } } };

export function setup() {
  const body = JSON.stringify({ email: `load${Date.now()}@example.com`, password: 'password123' });
  http.post(`${url}/auth/register`, body, { headers: json });
  return http.post(`${url}/auth/login`, body, { headers: json }).json('token');
}

export default function (token) {
  const res = http.post(`${url}/jobs`, JSON.stringify({ type: 'sleep', payload: { ms: 20 }, priority: 0 }),
    { headers: { ...json, Authorization: `Bearer ${token}` } });
  check(res, { created: r => r.status === 201 });
}
