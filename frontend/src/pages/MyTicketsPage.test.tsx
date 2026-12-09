import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { fakeApi, NIDIA, problem, renderAt, RUI } from "../test/fakeApi";

const FLEET = [
  {
    id: "v17",
    code: "B-17",
    type: "E_BIKE",
    baseHubCode: "praia-da-ribeira",
    status: "MAINTENANCE",
    batteryPercentage: 80,
    lastReadingAt: null,
  },
  {
    id: "v03",
    code: "B-03",
    type: "CARGO",
    baseHubCode: "sao-bras",
    status: "MAINTENANCE",
    batteryPercentage: null,
    lastReadingAt: null,
  },
];

function ticket(code: string, overrides: object = {}) {
  return {
    id: `t-${code}`,
    vehicleCode: code,
    severity: "NORMAL",
    description: `Descrição de ${code}`,
    openedAt: "2026-12-07T07:42:00Z",
    deadline: "2026-12-08T16:00:00Z",
    state: "OPEN",
    overdue: false,
    ...overrides,
  };
}

const MINE = [
  ticket("B-17", { severity: "CRITICAL", overdue: true, deadline: "2026-12-07T12:00:00Z" }),
  ticket("B-03"),
];

function serve(
  mine: () => Response | Promise<Response> = () => Response.json(MINE),
  fleet: () => Response | Promise<Response> = () => Response.json(FLEET),
  session = NIDIA,
) {
  const fetchMock = fakeApi({ "GET /api/tickets/mine": mine, "GET /api/vehicles": fleet }, session);
  renderAt("/painel/meus-bilhetes");
  return fetchMock;
}

describe("MyTicketsPage", () => {
  it("mostra os bilhetes atribuídos pela ordem recebida, com prazo, descrição e hub", async () => {
    serve();

    expect(await screen.findByRole("heading", { level: 1, name: "Os meus bilhetes" })).toBeInTheDocument();
    expect(
      screen.getByText("Atribuídos pelo coordenador, do prazo mais curto para o mais longo."),
    ).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (2)" })).toBeInTheDocument();

    const cards = within(screen.getByRole("list", { name: "Bilhetes atribuídos" })).getAllByRole("listitem");
    expect(cards).toHaveLength(2);
    expect(within(cards[0]).getByRole("heading", { name: "B-17" })).toBeInTheDocument();
    expect(cards[0]).toHaveTextContent("Crítica");
    expect(cards[0]).toHaveTextContent("Fora do prazo");
    expect(cards[0]).toHaveTextContent(/Praia da Ribeira · Elétrica/);
    expect(cards[0]).toHaveTextContent(/Prazo: 07\/12 às 12:00/);
    expect(cards[0]).toHaveTextContent("Descrição de B-17");
    expect(within(cards[1]).getByRole("heading", { name: "B-03" })).toBeInTheDocument();
    expect(cards[1]).not.toHaveTextContent("Fora do prazo");
    expect(cards[1]).toHaveTextContent(/São Brás · De carga/);
  });

  it("sem bilhetes atribuídos mostra a mensagem de vazio", async () => {
    serve(() => Response.json([]));

    expect(await screen.findByText("Não tem bilhetes atribuídos.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Bilhetes atribuídos (0)" })).toBeInTheDocument();
  });

  it("se a lista falha mostra o erro e «Tentar de novo» volta a pedir", async () => {
    let calls = 0;
    serve(() => (++calls === 1 ? problem(500) : Response.json(MINE)));

    expect(await screen.findByText("Não foi possível carregar os bilhetes.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (2)" })).toBeInTheDocument();
    expect(calls).toBe(2);
  });

  it("se a frota falha os cartões aparecem sem a linha do hub", async () => {
    serve(undefined, () => problem(500));

    expect(await screen.findByRole("heading", { name: "B-17" })).toBeInTheDocument();
    expect(screen.queryByText(/Praia da Ribeira/)).not.toBeInTheDocument();
    expect(screen.getByText("Descrição de B-17")).toBeInTheDocument();
  });

  it("o coordenador não tem acesso a esta página", async () => {
    const fetchMock = serve(undefined, undefined, RUI);

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(fetchMock.mock.calls.map(([url]) => url)).not.toContain("/api/tickets/mine");
  });
});
