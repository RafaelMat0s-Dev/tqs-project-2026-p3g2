import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { callTo, fakeApi, problem, renderAt, RUI } from "../test/fakeApi";
import { formatElapsed } from "./TripsInProgressPage";

const ABANDONED = {
  id: "trip-marta",
  vehicleCode: "B-17",
  originHubCode: "praia-da-ribeira",
  destinationCode: null,
  startedAt: "2026-12-09T08:00:00Z",
  elapsedSeconds: 36_000,
};

const RECENT = {
  id: "trip-pedro",
  vehicleCode: "B-03",
  originHubCode: "sao-bras",
  destinationCode: null,
  startedAt: "2026-12-09T17:50:00Z",
  elapsedSeconds: 600,
};

const CLOSED = {
  tripId: "trip-marta",
  hubCode: null,
  startedAt: "2026-12-09T08:00:00Z",
  endedAt: "2026-12-09T18:00:00Z",
  durationSeconds: 36_000,
  contractVersion: 1,
  chargedMinutes: 600,
  unlockFeeCents: 100,
  timeCents: 3000,
  surchargeMinutes: 355,
  surchargeCents: 2500,
  chargeCents: 5600,
  settlement: null,
};

type Handler = (init: RequestInit) => Response | Promise<Response>;

function serve(
  list: Handler = () => Response.json([ABANDONED, RECENT]),
  extra: Record<string, Handler> = {},
) {
  const fetchMock = fakeApi({ "GET /api/trips/in-progress": list, ...extra }, RUI);
  renderAt("/painel/viagens");
  return fetchMock;
}

describe("formatElapsed", () => {
  it.each([
    [0, "0 min"],
    [599, "9 min"],
    [3599, "59 min"],
    [3600, "1 h 00 min"],
    [36_000, "10 h 00 min"],
  ])("%i segundos mostra «%s»", (seconds, text) => {
    expect(formatElapsed(seconds)).toBe(text);
  });
});

describe("TripsInProgressPage", () => {
  it("mostra as viagens em curso com a bicicleta, o hub de partida e há quanto tempo decorrem", async () => {
    serve();

    expect(await screen.findByRole("heading", { level: 1, name: "Viagens em curso" })).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Viagens em curso (2)" })).toBeInTheDocument();
    const cards = within(screen.getByRole("list", { name: "Viagens em curso" })).getAllByRole("listitem");
    expect(cards).toHaveLength(2);
    expect(within(cards[0]).getByRole("heading", { name: "B-17" })).toBeInTheDocument();
    expect(cards[0]).toHaveTextContent("Partiu de Praia da Ribeira");
    expect(cards[0]).toHaveTextContent("em curso há 10 h 00 min");
    expect(cards[1]).toHaveTextContent("em curso há 10 min");
  });

  it("sem viagens em curso mostra a mensagem de vazio", async () => {
    serve(() => Response.json([]));

    expect(await screen.findByText("Não há viagens em curso.")).toBeInTheDocument();
  });

  it("se a lista falha mostra o erro e «Tentar de novo» volta a pedir", async () => {
    let calls = 0;
    serve(() => (++calls === 1 ? problem(500) : Response.json([ABANDONED])));

    expect(await screen.findByText("Não foi possível carregar as viagens em curso.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByRole("heading", { name: "Viagens em curso (1)" })).toBeInTheDocument();
  });

  it("o Rui confirma o fecho forçado, vê o encargo e a viagem sai da lista", async () => {
    let lists = 0;
    const fetchMock = serve(() => Response.json(++lists === 1 ? [ABANDONED, RECENT] : [RECENT]), {
      "POST /api/trips/trip-marta/forced-close": () => Response.json(CLOSED),
    });
    const cards = within(await screen.findByRole("list", { name: "Viagens em curso" })).getAllByRole(
      "listitem",
    );

    await userEvent.click(within(cards[0]).getByRole("button", { name: "Fecho forçado" }));
    expect(callTo(fetchMock, "POST", "/api/trips/trip-marta/forced-close")).toBeUndefined();
    await userEvent.click(within(cards[0]).getByRole("button", { name: "Confirmar fecho forçado" }));

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Viagem da B-17 encerrada. Encargo: 56,00 €.",
    );
    expect(callTo(fetchMock, "POST", "/api/trips/trip-marta/forced-close")).toBeDefined();
    await waitFor(() =>
      expect(screen.getByRole("heading", { name: "Viagens em curso (1)" })).toBeInTheDocument(),
    );
    expect(screen.queryByRole("heading", { name: "B-17" })).not.toBeInTheDocument();
  });

  it("cancelar a confirmação não fecha a viagem", async () => {
    const fetchMock = serve();
    const cards = within(await screen.findByRole("list", { name: "Viagens em curso" })).getAllByRole(
      "listitem",
    );

    await userEvent.click(within(cards[0]).getByRole("button", { name: "Fecho forçado" }));
    await userEvent.click(within(cards[0]).getByRole("button", { name: "Cancelar" }));

    expect(within(cards[0]).getByRole("button", { name: "Fecho forçado" })).toBeInTheDocument();
    expect(callTo(fetchMock, "POST", "/api/trips/trip-marta/forced-close")).toBeUndefined();
  });

  it("uma viagem que já terminou (409) mostra o aviso e atualiza a lista", async () => {
    let lists = 0;
    serve(() => Response.json(++lists === 1 ? [ABANDONED] : []), {
      "POST /api/trips/trip-marta/forced-close": () => problem(409, "Esta viagem já foi devolvida."),
    });
    const cards = within(await screen.findByRole("list", { name: "Viagens em curso" })).getAllByRole(
      "listitem",
    );

    await userEvent.click(within(cards[0]).getByRole("button", { name: "Fecho forçado" }));
    await userEvent.click(within(cards[0]).getByRole("button", { name: "Confirmar fecho forçado" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Esta viagem já tinha terminado. A lista foi atualizada.",
    );
    expect(await screen.findByText("Não há viagens em curso.")).toBeInTheDocument();
  });

  it("um erro do servidor no fecho forçado pede para tentar de novo e mantém a viagem", async () => {
    serve(() => Response.json([ABANDONED]), {
      "POST /api/trips/trip-marta/forced-close": () => problem(500),
    });
    const cards = within(await screen.findByRole("list", { name: "Viagens em curso" })).getAllByRole(
      "listitem",
    );

    await userEvent.click(within(cards[0]).getByRole("button", { name: "Fecho forçado" }));
    await userEvent.click(within(cards[0]).getByRole("button", { name: "Confirmar fecho forçado" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível fazer o fecho forçado.");
    expect(screen.getByRole("heading", { name: "B-17" })).toBeInTheDocument();
  });
});
