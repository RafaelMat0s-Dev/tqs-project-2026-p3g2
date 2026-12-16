import http from "k6/http";
import { check } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://frontend";
const RATE = Number(__ENV.PROBE_RATE || 2);

const TARGETS = [
  { name: "readiness", path: "/actuator/health/readiness" },
  { name: "GET /gbfs/v3/system_information.json", path: "/gbfs/v3/system_information.json" },
  { name: "GET /gbfs/v3/station_status.json", path: "/gbfs/v3/station_status.json" },
  { name: "GET /", path: "/" },
];

http.setResponseCallback(http.expectedStatuses({ min: 200, max: 399 }));

export const options = {
  discardResponseBodies: false,
  scenarios: {
    probe: {
      executor: "constant-arrival-rate",
      rate: RATE,
      timeUnit: "1s",
      duration: __ENV.PROBE_DURATION || "24h",
      preAllocatedVUs: 4,
      maxVUs: 20,
    },
  },
  thresholds: {
    http_req_failed: [{ threshold: "rate<0.01", abortOnFail: false }],
    "http_req_duration{name:readiness}": [{ threshold: "p(95)<300", abortOnFail: false }],
  },
};

export default function () {
  const target = TARGETS[__ITER % TARGETS.length];
  const response = http.get(`${BASE_URL}${target.path}`, { tags: { name: target.name } });
  check(response, { "resposta 2xx": (r) => r.status >= 200 && r.status < 300 });
}
