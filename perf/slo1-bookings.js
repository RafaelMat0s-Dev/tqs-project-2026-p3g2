import http from "k6/http";
import { check } from "k6";
import { Counter, Trend } from "k6/metrics";

const BASE_URL = __ENV.BASE_URL || "http://localhost:5173";
const HUB_ID = __ENV.HUB_ID || "hotel-alvina-mar";
const VEHICLE_IDS = (__ENV.VEHICLE_IDS || "").split(",").filter(Boolean);
// Um código de acesso de hóspede por VU (GUEST_CODES, separados por vírgulas; nunca no repositório).
// Cada hóspede só pode ter uma reserva ativa (BR8): depois de cada 201 a VU cancela essa reserva, para o hóspede voltar
// a poder reservar. Assim há centenas de reservas criadas e o p95 delas tem valor estatístico; no fim não fica nenhuma ativa.
// O gate é o SLO1 (p95 de POST /api/bookings < 500 ms). booking_created_duration mede só os 201 e fica no resumo e no
// Grafana como observação: com 2 hóspedes partilhados por 50 VUs, as reservas criadas esperam umas pelas outras na BR8.
const GUEST_CODES = (__ENV.GUEST_CODES || "").split(",").filter(Boolean);
const MIN_BOOKINGS_CREATED = Number(__ENV.MIN_BOOKINGS_CREATED || 30);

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
    bookings_created: [`count>=${MIN_BOOKINGS_CREATED}`],
  },
};

const bookingsCreated = new Counter("bookings_created");
const bookingCreatedDuration = new Trend("booking_created_duration", true);

export function setup() {
  if (GUEST_CODES.length === 0) {
    throw new Error("GUEST_CODES é obrigatório (códigos de acesso de hóspede separados por vírgulas).");
  }
  if (VEHICLE_IDS.length > 0) {
    return { vehicleIds: VEHICLE_IDS };
  }
  const response = http.get(`${BASE_URL}/api/hubs/${HUB_ID}/vehicles`, {
    headers: { Authorization: `Bearer ${login()}` },
    tags: { name: "GET /api/hubs/{id}/vehicles" },
  });
  const vehicleIds = response.status === 200 ? response.json().map((vehicle) => vehicle.id) : [];
  if (vehicleIds.length === 0) {
    throw new Error(`Sem bicicletas reserváveis no hub ${HUB_ID} (HTTP ${response.status}): defina VEHICLE_IDS ou HUB_ID.`);
  }
  return { vehicleIds };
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
    const code = GUEST_CODES[Math.max(__VU - 1, 0) % GUEST_CODES.length];
    const response = http.post(`${BASE_URL}/api/auth/guest`, JSON.stringify({ code }), {
      headers: { "Content-Type": "application/json", ...csrfHeaders() },
      tags: { name: "POST /api/auth/guest" },
    });
    token = response.json("token");
  }
  return token;
}

export default function (data) {
  const vehicleId = data.vehicleIds[Math.floor(Math.random() * data.vehicleIds.length)];

  const response = http.post(`${BASE_URL}/api/bookings`, JSON.stringify({ vehicleId }), {
    headers: { "Content-Type": "application/json", Authorization: `Bearer ${login()}`, ...csrfHeaders() },
    tags: { name: "POST /api/bookings" },
  });
  check(response, { "answer is 201, 409 or 422": (r) => [201, 409, 422].includes(r.status) });
  if (response.status === 201) {
    bookingsCreated.add(1);
    bookingCreatedDuration.add(response.timings.duration);
    cancel(response.json("id"));
  }
}

function cancel(reservationId) {
  const response = http.del(`${BASE_URL}/api/bookings/${reservationId}`, null, {
    headers: { Authorization: `Bearer ${login()}`, ...csrfHeaders() },
    tags: { name: "DELETE /api/bookings/{id}" },
  });
  check(response, { "cancel answers 200 or 409": (r) => [200, 409].includes(r.status) });
}
