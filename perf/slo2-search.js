import http from "k6/http";
import { check } from "k6";

const BASE_URL = __ENV.BASE_URL || "http://localhost:5173";
const HUB_ID = __ENV.HUB_ID || "hotel-alvina-mar";
const DESTINATION_ID = __ENV.DESTINATION_ID || "praia-da-ribeira";
// Códigos de acesso de hóspede (GUEST_CODES, separados por vírgulas; nunca no repositório).
// A pesquisa só responde a um hóspede autenticado; cada VU entra uma vez e reutiliza a sessão.
const GUEST_CODES = (__ENV.GUEST_CODES || "").split(",").filter(Boolean);

// SLO4: só as respostas 5xx contam como falha; as 4xx são respostas de negócio.
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 499 }));

export const options = {
  scenarios: {
    search: { executor: "constant-vus", vus: 50, duration: __ENV.DURATION || "3m" },
  },
  thresholds: {
    "http_req_duration{name:GET /api/hubs/{id}/vehicles}": ["p(95)<800"],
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
    if (response.status !== 200) {
      return {};
    }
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
    // Entra uma só vez por VU: repetir a entrada em cada iteração dispararia o limite de tentativas (429).
    // Se falhar, a pesquisa segue sem sessão e o check e os limiares mostram a falha.
    token = response.status === 200 ? response.json("token") : "";
  }
  return token;
}

export default function () {
  const response = http.get(`${BASE_URL}/api/hubs/${HUB_ID}/vehicles?destino=${DESTINATION_ID}`, {
    headers: { Authorization: `Bearer ${login()}` },
    tags: { name: "GET /api/hubs/{id}/vehicles" },
  });
  check(response, { "search answers 200": (r) => r.status === 200 });
}
