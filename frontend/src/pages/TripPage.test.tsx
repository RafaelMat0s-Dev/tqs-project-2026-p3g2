import { act, render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { readSession, saveSession } from "../auth/session";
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

    expect(screen.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeInTheDocument();
    expect(screen.getByText("Início").nextElementSibling).toHaveTextContent("15:17");
    expect(screen.getByText("Destino").nextElementSibling).toHaveTextContent(MIRADOURO.name);
    expect(screen.getByRole("alert")).toBeEmptyDOMElement();
  });

  it("mostra o aviso à segunda consulta e não o duplica na terceira", async () => {
    const fetchMock = stubTrip(json(TRIP_TO_MIRADOURO), json(TRIP_WITH_WARNING));
    renderTrip();
    await tick(0);
    expect(screen.getByRole("alert")).toBeEmptyDOMElement();

    await tick(TRIP_REFRESH_MS);

    const alert = screen.getByRole("alert");
    expect(alert).toHaveTextContent(WARNING_TEXT);
    expect(alert).toHaveTextContent(
      `A bateria está a 24 % e o regresso ao hub de origem (${ALVINA.name}) precisa de 24,3 % (inclui a margem de segurança). Volte agora.`,
    );

    await tick(TRIP_REFRESH_MS);

    expect(screen.getAllByRole("alert")).toHaveLength(1);
    expect(screen.getByRole("alert")).toBe(alert);
    expect(screen.getAllByRole("heading", { level: 2, name: WARNING_TEXT })).toHaveLength(1);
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

    expect(screen.getByText("Destino").nextElementSibling).toHaveTextContent("São Brás");
    expect(screen.getByRole("alert")).toBeEmptyDOMElement();
  });

  it("mostra o aviso sem a carga necessária quando o servidor não a indica", async () => {
    stubTrip(json({ ...TRIP_WITH_WARNING, returnRequiredPercentage: null }));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("alert")).toHaveTextContent(
      `A bateria está a 24 % e o regresso ao hub de origem (${ALVINA.name}) precisa de mais carga. Volte agora.`,
    );
  });

  it("não mostra o destino numa viagem sem destino", async () => {
    stubTrip(json({ ...TRIP_TO_MIRADOURO, destinationCode: null, returnRequiredPercentage: null }));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeInTheDocument();
    expect(screen.getByText("Destino").nextElementSibling).toHaveTextContent("Sem destino indicado");
    expect(screen.getByRole("alert")).toBeEmptyDOMElement();
  });

  it("usa o código quando a localização é desconhecida", async () => {
    stubRoutes({ [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)], "GET /api/locations": [json([])] });
    renderTrip();

    await tick(0);

    expect(screen.getByText("Destino").nextElementSibling).toHaveTextContent(MIRADOURO.code);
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
    expect(screen.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeInTheDocument();

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByRole("status")).toBeEmptyDOMElement();
  });

  it("mostra o erro na primeira consulta e continua a tentar", async () => {
    stubTrip(problemReply(500), json(TRIP_TO_MIRADOURO));
    renderTrip();

    await tick(0);
    expect(screen.getByRole("status")).toHaveTextContent("Não foi possível atualizar a viagem.");

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByText("Início").nextElementSibling).toHaveTextContent("15:17");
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

  it("deixa o contentor do aviso montado e vazio até o aviso chegar, e preenche o mesmo elemento", async () => {
    stubTrip(json(TRIP_TO_MIRADOURO), json(TRIP_WITH_WARNING));
    renderTrip();
    await tick(0);
    const region = screen.getByRole("alert");
    expect(region).toBeEmptyDOMElement();

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByRole("alert")).toBe(region);
    expect(region).toHaveTextContent(WARNING_TEXT);
  });

  it("deixa o estado da atualização montado e vazio e só lhe muda o texto quando a atualização falha", async () => {
    stubTrip(json(TRIP_TO_MIRADOURO), problemReply(500));
    renderTrip();
    await tick(0);
    const status = screen.getByRole("status");
    expect(status).toBeEmptyDOMElement();

    await tick(TRIP_REFRESH_MS);

    expect(screen.getByRole("status")).toBe(status);
    expect(status).toHaveTextContent("Não foi possível atualizar a viagem. A tentar de novo…");
  });

  it("passa o foco para o título quando a viagem carrega e não o volta a tirar nas consultas seguintes", async () => {
    stubTrip(json(TRIP_TO_MIRADOURO), json(TRIP_TO_MIRADOURO), json(TRIP_TO_MIRADOURO));
    renderTrip();
    expect(screen.getByRole("status")).toHaveTextContent("A carregar a viagem…");

    await tick(0);

    const heading = screen.getByRole("heading", { level: 1, name: "Viagem em curso" });
    expect(heading).toHaveAttribute("tabindex", "-1");
    expect(heading).toHaveFocus();

    act(() => heading.blur());
    await tick(TRIP_REFRESH_MS * 2);

    expect(heading).not.toHaveFocus();
  });

  it("limpa a sessão, vai para o login e deixa de consultar quando a sessão expira", async () => {
    const fetchMock = stubTrip(json(TRIP_TO_MIRADOURO), problemReply(401));
    renderTrip();
    await tick(0);

    await tick(TRIP_REFRESH_MS);
    await tick(TRIP_REFRESH_MS * 3);

    expect(screen.getByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    expect(readSession()).toBeNull();
    expect(fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1")).toHaveLength(2);
  });

  it("vai para o login quando a primeira consulta responde 401", async () => {
    stubTrip(problemReply(401));
    renderTrip();

    await tick(0);

    expect(screen.getByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    expect(readSession()).toBeNull();
  });

  describe.each([
    ["CAPTURED", "Pagamento concluído"],
    ["CHARGED", "Pagamento concluído"],
    ["PENDING", "Pagamento pendente"],
    ["FAILED", "Pagamento falhado"],
    ["SETTLING", "Pagamento em processamento"],
  ])("recibo com liquidação %s", (status, label) => {
    it(`mostra «${label}» e as saídas`, async () => {
      const tripReturn = {
        tripId: TRIP_TO_MIRADOURO.id,
        hubCode: "alvina",
        startedAt: "2026-11-20T09:00:00Z",
        endedAt: "2026-11-20T09:30:00Z",
        durationSeconds: 1800,
        contractVersion: 1,
        chargedMinutes: 30,
        unlockFeeCents: 100,
        timeCents: 300,
        surchargeMinutes: 0,
        surchargeCents: 0,
        chargeCents: 400,
        settlement: {
          depositCents: 2500,
          capturedCents: 400,
          releasedCents: 2100,
          extraCents: 0,
          status,
          retrying: false,
        },
      };
      stubTrip(json({ ...TRIP_TO_MIRADOURO, tripReturn }));
      renderTrip();

      await tick(0);

      expect(screen.getByText(label)).toBeInTheDocument();
      expect(screen.getByRole("link", { name: "Voltar ao início" })).toHaveAttribute("href", "/");
      expect(screen.getByRole("link", { name: "Ver o histórico" })).toHaveAttribute("href", "/historico");
      expect(screen.getByText("B-17")).toBeInTheDocument();
    });
  });
});
