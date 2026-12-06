import { act, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { saveSession } from "../auth/session";
import {
  ALVINA,
  json,
  LOCATIONS,
  MIRADOURO,
  problemReply,
  stubRoutes,
  TRIP_TO_HUB,
  TRIP_TO_MIRADOURO,
  TRIP_WITH_WARNING,
} from "../test/tripFixtures";
import { TRIP_REFRESH_MS } from "./TripPage";

const TRIP_ROUTE = `GET /api/trips/${TRIP_TO_MIRADOURO.id}`;
const WARNING_TEXT = "Atenção: a carga já não chega para regressar.";

function renderTrip() {
  return render(
    <MemoryRouter initialEntries={[`/viagens/${TRIP_TO_MIRADOURO.id}`]}>
      <App />
    </MemoryRouter>,
  );
}

async function tick(ms: number) {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(ms);
  });
}

function stubTrip(...tripReplies: ReturnType<typeof json>[]) {
  return stubRoutes({ [TRIP_ROUTE]: tripReplies, "GET /api/locations": [json(LOCATIONS)] });
}

beforeEach(() => {
  vi.useFakeTimers();
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("TripPage", () => {
  it("consulta a viagem de 2 em 2 segundos", () => {
    expect(TRIP_REFRESH_MS).toBe(2000);
  });

  it("mostra o início da viagem e o destino, sem alarme", async () => {
    stubTrip(json(TRIP_TO_MIRADOURO));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("heading", { level: 1, name: "Boa viagem!" })).toBeInTheDocument();
    expect(screen.getByText("A sua viagem começou às 15:17.")).toBeInTheDocument();
    expect(screen.getByText(`Destino: ${MIRADOURO.name}`)).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("mostra o aviso à segunda consulta e não o duplica na terceira", async () => {
    const fetchMock = stubTrip(json(TRIP_TO_MIRADOURO), json(TRIP_WITH_WARNING));
    renderTrip();
    await tick(0);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();

    await tick(TRIP_REFRESH_MS);

    const alert = screen.getByRole("alert");
    expect(alert).toHaveTextContent(WARNING_TEXT);
    expect(alert).toHaveTextContent(
      `A bateria está a 24 % e o regresso a ${ALVINA.name} precisa de 24,3 % (inclui a margem de segurança). Volte agora.`,
    );

    await tick(TRIP_REFRESH_MS);

    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(screen.getByRole("alert")).toBe(alert);
    const tripCalls = fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1");
    expect(tripCalls).toHaveLength(3);
  });

  it("não mostra aviso num destino com hub", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_HUB), json(TRIP_TO_HUB)],
      "GET /api/locations": [json(LOCATIONS)],
    });
    renderTrip();

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByText("Destino: São Brás")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("mostra o aviso sem a carga necessária quando o servidor não a indica", async () => {
    stubTrip(json({ ...TRIP_WITH_WARNING, returnRequiredPercentage: null }));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("alert")).toHaveTextContent(
      `A bateria está a 24 % e o regresso a ${ALVINA.name} precisa de mais carga. Volte agora.`,
    );
  });

  it("não mostra o destino numa viagem sem destino", async () => {
    stubTrip(json({ ...TRIP_TO_MIRADOURO, destinationCode: null, returnRequiredPercentage: null }));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("heading", { level: 1, name: "Boa viagem!" })).toBeInTheDocument();
    expect(screen.queryByText(/^Destino:/)).not.toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("usa o código quando a localização é desconhecida", async () => {
    stubRoutes({ [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)], "GET /api/locations": [json([])] });
    renderTrip();

    await tick(0);

    expect(screen.getByText(`Destino: ${MIRADOURO.code}`)).toBeInTheDocument();
  });

  it("mostra o estado de erro de rede e recupera na consulta seguinte", async () => {
    stubTrip(
      json(TRIP_TO_MIRADOURO),
      () => Promise.reject(new TypeError("Failed to fetch")),
      json(TRIP_TO_MIRADOURO),
    );
    renderTrip();
    await tick(0);

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByRole("status")).toHaveTextContent(
      "Não foi possível atualizar a viagem. A tentar de novo…",
    );
    expect(screen.getByRole("heading", { level: 1, name: "Boa viagem!" })).toBeInTheDocument();

    await tick(TRIP_REFRESH_MS);

    expect(screen.queryByRole("status")).not.toBeInTheDocument();
  });

  it("mostra o erro na primeira consulta e continua a tentar", async () => {
    stubTrip(problemReply(500), json(TRIP_TO_MIRADOURO));
    renderTrip();

    await tick(0);
    expect(screen.getByRole("status")).toHaveTextContent("Não foi possível atualizar a viagem.");

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByText("A sua viagem começou às 15:17.")).toBeInTheDocument();
  });

  it("mostra o estado de carregamento antes da primeira resposta", () => {
    stubRoutes({
      [TRIP_ROUTE]: [() => new Promise<Response>(() => {})],
      "GET /api/locations": [json(LOCATIONS)],
    });
    renderTrip();

    expect(screen.getByRole("status")).toHaveTextContent("A carregar a viagem…");
  });

  it("avisa quando a viagem não existe e deixa de consultar", async () => {
    const fetchMock = stubTrip(problemReply(404));
    renderTrip();

    await tick(0);
    await tick(TRIP_REFRESH_MS * 2);

    expect(screen.getByRole("alert")).toHaveTextContent("Não encontrámos esta viagem.");
    expect(fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1")).toHaveLength(1);
  });

  it("deixa de consultar quando a página fecha", async () => {
    const fetchMock = stubTrip(json(TRIP_TO_MIRADOURO));
    const { unmount } = renderTrip();
    await tick(0);
    unmount();
    const before = fetchMock.mock.calls.length;

    await tick(TRIP_REFRESH_MS * 3);

    expect(fetchMock.mock.calls.length).toBe(before);
  });
});
