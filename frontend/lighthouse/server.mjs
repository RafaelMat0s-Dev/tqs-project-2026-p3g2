import { createServer } from "node:http";
import { readFile } from "node:fs/promises";
import { extname, join, normalize } from "node:path";

const PORT = Number(process.env.LIGHTHOUSE_PORT ?? 4175);
const DIST = join(process.cwd(), "dist");
const HUB = "hotel-alvina-mar";

const MIME = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".ico": "image/x-icon",
  ".json": "application/json; charset=utf-8",
  ".woff2": "font/woff2",
};

const GUEST_PATHS = [/^\/hubs\//, /^\/reservas/];
const NEEDS_ROUTER_STATE = /\/reservar$/;

const SESSION = {
  token: "lighthouse",
  guestId: "marta",
  name: "Marta",
  expiresAt: "2999-01-01T00:00:00Z",
};

const BIKES = [
  { id: "v30", code: "B-30", type: "CARGO", batteryPercentage: 90 },
  { id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 80 },
];

const BOOKING = {
  id: "b1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  hubId: HUB,
  status: "RESERVED",
  startsAt: "2999-12-05T10:00:00Z",
  expiresAt: "2999-12-05T10:15:00Z",
  endsAt: "2999-12-05T14:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

const API = [
  [/^\/api\/auth\/csrf$/, 200, { headerName: "X-XSRF-TOKEN", token: "csrf" }],
  [/^\/api\/auth\/session$/, 401, { status: 401 }],
  [/^\/api\/hubs\/[^/]+\/vehicles$/, 200, BIKES],
  [/^\/api\/bookings\/terms$/, 200, { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 }],
  [/^\/api\/bookings\/mine$/, 200, [BOOKING]],
  [/^\/api\/bookings\/[^/]+$/, 200, BOOKING],
];

function sendJson(response, status, body) {
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8" });
  response.end(JSON.stringify(body));
}

function withSession(html, pathname) {
  const session = `sessionStorage.setItem("marazul.session", ${JSON.stringify(JSON.stringify(SESSION))});`;
  const routerState = NEEDS_ROUTER_STATE.test(pathname)
    ? `history.replaceState({ usr: ${JSON.stringify({ vehicle: BIKES[1], hubName: "Hotel Alvina Mar" })}, key: "lighthouse", idx: 0 }, "");`
    : "";
  return html.replace("<head>", `<head><script>${session}${routerState}</script>`);
}

async function serveStatic(pathname, response) {
  const file = normalize(join(DIST, pathname));
  if (file.startsWith(DIST) && extname(file) !== "") {
    try {
      const body = await readFile(file);
      response.writeHead(200, { "Content-Type": MIME[extname(file)] ?? "application/octet-stream" });
      response.end(body);
      return;
    } catch {
      response.writeHead(404);
      response.end();
      return;
    }
  }
  const html = await readFile(join(DIST, "index.html"), "utf-8");
  const page = GUEST_PATHS.some((pattern) => pattern.test(pathname)) ? withSession(html, pathname) : html;
  response.writeHead(200, { "Content-Type": MIME[".html"] });
  response.end(page);
}

const server = createServer(async (request, response) => {
  const { pathname } = new URL(request.url ?? "/", `http://localhost:${PORT}`);
  if (pathname.startsWith("/api/")) {
    const match = API.find(([pattern]) => pattern.test(pathname));
    if (match) {
      sendJson(response, match[1], match[2]);
    } else {
      console.error(`API sem resposta de teste: ${request.method} ${pathname}`);
      sendJson(response, 404, { status: 404 });
    }
    return;
  }
  await serveStatic(pathname, response);
});

server.listen(PORT, () => {
  console.log(`A servir dist e a API de teste em http://localhost:${PORT}`);
});
