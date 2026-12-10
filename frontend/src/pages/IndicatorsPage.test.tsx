import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { type BusinessMetrics } from "../api/metrics";
import { HELENA, NIDIA, RUI, SOFIA, fakeApi, problem, renderAt } from "../test/fakeApi";
import { todayInLisbon } from "../time/lisbon";
import { currentMonthPeriod, lastDaysPeriod, previousMonthPeriod } from "./IndicatorsPage";

const TODAY = todayInLisbon(new Date());
const CURRENT = currentMonthPeriod(TODAY);
const PREVIOUS = previousMonthPeriod(TODAY);
const LAST_30 = lastDaysPeriod(TODAY, 30);

function metricsBody(overrides: Partial<BusinessMetrics> = {}): BusinessMetrics {
  return {
    from: CURRENT.from,
    to: CURRENT.to,
    days: 10,
    uses: 410,
    usesPerDay: 41.0,
    ticketsClosed: 19,
    ticketsOnTime: 18,
    ticketsOnTimePercent: 94.7,
    ...overrides,
  };
}

function queryKey(from: string, to: string): string {
  const params = new URLSearchParams({ from, to });
  return `GET /api/metrics/business?${params.toString()}`;
}

async function card(title: string) {
  const heading = await screen.findByRole("heading", { name: title });
  return within(heading.closest("section") as HTMLElement);
}

describe("IndicatorsPage", () => {
  it("calcula corretamente os períodos rápidos em torno de transições de mês e ano", () => {
    expect(currentMonthPeriod("2026-01-15")).toEqual({ from: "2026-01-01", to: "2026-01-15" });
    expect(previousMonthPeriod("2026-01-15")).toEqual({ from: "2025-12-01", to: "2025-12-31" });
    expect(previousMonthPeriod("2024-03-10")).toEqual({ from: "2024-02-01", to: "2024-02-29" });
    expect(lastDaysPeriod("2026-03-10", 30)).toEqual({ from: "2026-02-09", to: "2026-03-10" });
  });

  it("indica que está a carregar inicialmente", async () => {
    fakeApi({ [queryKey(CURRENT.from, CURRENT.to)]: () => new Promise<Response>(() => {}) }, HELENA);
    renderAt("/painel/indicadores");

    expect(await screen.findByText("A carregar os indicadores…")).toHaveAttribute("role", "status");
  });

  it("mostra utilizações por dia e bilhetes resolvidos no prazo", async () => {
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () =>
          Response.json(
            metricsBody({
              from: "2026-01-01",
              to: "2026-01-31",
              days: 31,
              uses: 1271,
              usesPerDay: 41.0,
              ticketsClosed: 19,
              ticketsOnTime: 18,
              ticketsOnTimePercent: 94.7,
            }),
          ),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Indicadores de negócio" }),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Valores agregados por período, sem identificadores de hóspedes nem trajetos."),
    ).toBeInTheDocument();
    expect(
      await screen.findByRole("heading", { level: 2, name: "Período: 01/01/2026 a 31/01/2026 (31 dias)" }),
    ).toBeInTheDocument();

    const usesCard = await card("Utilizações por dia");
    expect(usesCard.getByText("41")).toBeInTheDocument();
    expect(usesCard.getByText(/1\s?271 utilizações em 31 dias/)).toBeInTheDocument();

    const slaCard = await card("Bilhetes resolvidos no prazo");
    expect(slaCard.getByText("94,7 %")).toBeInTheDocument();
    expect(slaCard.getByText("18 de 19 bilhetes fechados no prazo")).toBeInTheDocument();
  });

  it("mostra aviso textual quando não há bilhetes fechados no período", async () => {
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () =>
          Response.json(
            metricsBody({
              days: 1,
              uses: 1,
              usesPerDay: 1.0,
              ticketsClosed: 0,
              ticketsOnTime: 0,
              ticketsOnTimePercent: null,
            }),
          ),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");

    const usesCard = await card("Utilizações por dia");
    expect(usesCard.getByText("1 utilização em 1 dia")).toBeInTheDocument();

    const slaCard = await card("Bilhetes resolvidos no prazo");
    expect(slaCard.getByText("Sem bilhetes fechados no período")).toBeInTheDocument();
    expect(slaCard.queryByText(/0 %/)).not.toBeInTheDocument();
  });

  it("usa singular quando há apenas 1 bilhete fechado no prazo", async () => {
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () =>
          Response.json(
            metricsBody({
              ticketsClosed: 1,
              ticketsOnTime: 1,
              ticketsOnTimePercent: 100,
            }),
          ),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");

    const slaCard = await card("Bilhetes resolvidos no prazo");
    expect(slaCard.getByText("100 %")).toBeInTheDocument();
    expect(slaCard.getByText("1 de 1 bilhete fechado no prazo")).toBeInTheDocument();
  });

  it("permite consultar um período personalizado", async () => {
    const user = userEvent.setup();
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () => Response.json(metricsBody()),
        [queryKey("2026-01-01", "2026-01-31")]: () =>
          Response.json(
            metricsBody({
              from: "2026-01-01",
              to: "2026-01-31",
              days: 31,
              uses: 620,
              usesPerDay: 20.0,
              ticketsClosed: 10,
              ticketsOnTime: 9,
              ticketsOnTimePercent: 90.0,
            }),
          ),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");
    await screen.findByRole("heading", { name: "Utilizações por dia" });

    const fromInput = screen.getByLabelText("Início");
    const toInput = screen.getByLabelText("Fim");
    await user.clear(fromInput);
    await user.type(fromInput, "2026-01-01");
    await user.clear(toInput);
    await user.type(toInput, "2026-01-31");
    await user.click(screen.getByRole("button", { name: "Consultar" }));

    expect(
      await screen.findByRole("heading", { level: 2, name: "Período: 01/01/2026 a 31/01/2026 (31 dias)" }),
    ).toBeInTheDocument();
    expect((await card("Utilizações por dia")).getByText("20")).toBeInTheDocument();
  });

  it("aplica os períodos rápidos e atualiza os campos de data", async () => {
    const user = userEvent.setup();
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () => Response.json(metricsBody({ usesPerDay: 41.0 })),
        [queryKey(PREVIOUS.from, PREVIOUS.to)]: () =>
          Response.json(metricsBody({ from: PREVIOUS.from, to: PREVIOUS.to, days: 30, usesPerDay: 25.5 })),
        [queryKey(LAST_30.from, LAST_30.to)]: () =>
          Response.json(metricsBody({ from: LAST_30.from, to: LAST_30.to, days: 30, usesPerDay: 33.2 })),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");
    await screen.findByRole("heading", { name: "Utilizações por dia" });

    await user.click(screen.getByRole("button", { name: "Mês anterior" }));
    expect(screen.getByLabelText("Início")).toHaveValue(PREVIOUS.from);
    expect(screen.getByLabelText("Fim")).toHaveValue(PREVIOUS.to);
    expect(await screen.findByText("25,5")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Últimos 30 dias" }));
    expect(screen.getByLabelText("Início")).toHaveValue(LAST_30.from);
    expect(screen.getByLabelText("Fim")).toHaveValue(LAST_30.to);
    expect(await screen.findByText("33,2")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Este mês" }));
    expect(screen.getByLabelText("Início")).toHaveValue(CURRENT.from);
    expect(screen.getByLabelText("Fim")).toHaveValue(CURRENT.to);
    expect(await screen.findByText("41")).toBeInTheDocument();
  });

  it("valida datas em falta, intervalo invertido e limites sem chamar o servidor", async () => {
    const user = userEvent.setup();
    const fetchMock = fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () => Response.json(metricsBody()),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");
    await screen.findByRole("heading", { name: "Utilizações por dia" });
    const callsAfterMount = fetchMock.mock.calls.length;

    const fromInput = screen.getByLabelText("Início");
    const toInput = screen.getByLabelText("Fim");

    await user.clear(fromInput);
    await user.click(screen.getByRole("button", { name: "Consultar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("Indique a data de início e a data de fim.");
    expect(screen.getByRole("heading", { name: "Utilizações por dia" })).toBeInTheDocument();
    expect(screen.getByText("41")).toBeInTheDocument();

    await user.type(fromInput, "1999-12-31");
    await user.click(screen.getByRole("button", { name: "Consultar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Escolha datas entre 2000-01-01 e 2100-12-31.",
    );
    expect(screen.getByText("41")).toBeInTheDocument();

    await user.clear(fromInput);
    await user.type(fromInput, "2026-02-10");
    await user.clear(toInput);
    await user.type(toInput, "2026-02-01");
    await user.click(screen.getByRole("button", { name: "Consultar" }));
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "A data de fim não pode ser anterior à data de início.",
    );
    expect(screen.getByText("41")).toBeInTheDocument();

    expect(fetchMock.mock.calls).toHaveLength(callsAfterMount);
  });

  it("mostra a mensagem do servidor em erro 422 e um aviso genérico em erro 500", async () => {
    const user = userEvent.setup();
    fakeApi(
      {
        [queryKey(CURRENT.from, CURRENT.to)]: () => problem(422, "O período indicado é inválido."),
        [queryKey("2026-01-01", "2026-01-31")]: () => problem(500),
      },
      HELENA,
    );
    renderAt("/painel/indicadores");

    expect(await screen.findByRole("alert")).toHaveTextContent("O período indicado é inválido.");

    const fromInput = screen.getByLabelText("Início");
    const toInput = screen.getByLabelText("Fim");
    await user.clear(fromInput);
    await user.type(fromInput, "2026-01-01");
    await user.clear(toInput);
    await user.type(toInput, "2026-01-31");
    await user.click(screen.getByRole("button", { name: "Consultar" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar os indicadores.");
  });

  it.each([
    ["administradora", SOFIA],
    ["coordenador", RUI],
    ["gestora do cliente", HELENA],
  ])("a rota está aberta a: %s", async (_name, account) => {
    fakeApi({ [queryKey(CURRENT.from, CURRENT.to)]: () => Response.json(metricsBody()) }, account);
    renderAt("/painel/indicadores");

    expect(
      await screen.findByRole("heading", { level: 1, name: "Indicadores de negócio" }),
    ).toBeInTheDocument();
  });

  it("o técnico não tem acesso aos indicadores", async () => {
    fakeApi({ [queryKey(CURRENT.from, CURRENT.to)]: () => Response.json(metricsBody()) }, NIDIA);
    renderAt("/painel/indicadores");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
  });
});
