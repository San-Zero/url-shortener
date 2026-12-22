import http from 'k6/http';
import { check } from 'k6';

export const options = {
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    hit: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 500),
      timeUnit: '1s',
      duration: (__ENV.DURATION || '20s'),
      preAllocatedVUs: Number(__ENV.VUS || 100),
    },
  },
  thresholds: {
    http_req_duration: ['p(99)<50'],
    checks: ['rate>0.999'],
    dropped_iterations: ['count==0'],
  },
};

export default function () {
  // 反引號 ` 裡的 ${...} 會換成變數的值；CODE 由執行時的 -e 傳進來
  const res = http.get(`http://nginx/${__ENV.CODE}`, { redirects: 0 });
  check(res, { 'status is 302': (r) => r.status === 302 });
}
