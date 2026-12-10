import http from "k6/http";
import { check } from "k6";
import { uuidv4 } from "https://jslib.k6.io/k6-utils/1.4.0/index.js";

const BASE_URL = __ENV.BASE_URL || "http://localhost:5173";
const VEHICLE_IDS = (__ENV.VEHICLE_IDS || "").split(",").filter(Boolean);
// Um código de acesso de hóspede por VU (GUEST_CODES, separados por vírgulas; nunca no repositório).
// Cada hóspede só pode ter uma reserva ativa: depois do primeiro 201 os pedidos seguintes dão 422 (BR8), que também conta.
const GUEST_CODES = (__ENV.GUEST_CODES || "").split(",").filter(Boolean);

http.setResponseCallback(http.expectedStatuses({ min: 200, max: 499 }));

export const options = {
  // O k6 apaga os cookies no início de cada iteração; sem isto o cookie do CSRF desaparece e os POST seguintes levam 403.
  noCookiesReset: true,
  scenarios: {
    bookings: { executor: "constant-vus", vus: 50, duration: __ENV.DURATION || "3m" },
  },
  thresholds: {
    "http_req_duration{name:POST /api/bookings}": ["p(95)<500"],
    http_req_failed: ["rate<0.01"],
    checks: ["rate>0.99"],
  },
};

export function setup() {
  if (GUEST_CODES.length === 0) {
    throw new Error("GUEST_CODES é obrigatório (códigos de acesso de hóspede separados por vírgulas).");
  }
}

let csrf;

function csrfHeaders() {
  if (csrf === undefined) {
    const response = http.get(`${BASE_URL}/api/auth/csrf`, { tags: { name: "GET /api/auth/csrf" } });
    csrf = { [response.json("headerName")]: response.json("token") };
  }
  return csrf;
}

let token;

function login() {
  if (token === undefined) {
    const code = GUEST_CODES[(__VU - 1) % GUEST_CODES.length];
    const response = http.post(`${BASE_URL}/api/auth/guest`, JSON.stringify({ code }), {
      headers: { "Content-Type": "application/json", ...csrfHeaders() },
      tags: { name: "POST /api/auth/guest" },
    });
    token = response.json("token");
  }
  return token;
}

export default function () {
  const vehicleId = VEHICLE_IDS.length > 0 ? VEHICLE_IDS[Math.floor(Math.random() * VEHICLE_IDS.length)] : uuidv4();

  const response = http.post(`${BASE_URL}/api/bookings`, JSON.stringify({ vehicleId }), {
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${login()}`, ...csrfHeaders() },
    tags: { name: "POST /api/bookings" },
  });
  check(response, { "answer is 201, 409 or 422": (r) => [201, 409, 422].includes(r.status) });
}
