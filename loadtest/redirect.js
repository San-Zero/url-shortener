import http from 'k6/http';
import { check } from 'k6';

// 預期的狀態碼：命中 302（預設）、不存在 404、停用或過期 410
const EXPECT = Number(__ENV.EXPECT || 302);

// 只有預期的狀態碼算成功；沒有這行，k6 會把正確的 404、410 算進 http_req_failed
http.setResponseCallback(http.expectedStatuses(EXPECT));

export const options = {
  summaryTrendStats: ['med', 'p(95)', 'p(99)', 'max'],
  scenarios: {
    redirect: {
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
  check(res, { [`status is ${EXPECT}`]: (r) => r.status === EXPECT });
}
