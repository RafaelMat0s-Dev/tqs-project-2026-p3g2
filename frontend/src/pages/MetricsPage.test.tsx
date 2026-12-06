import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { fakeApi, HELENA, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

const OK = {
  requests: 120,
  latencyP95Millis: 300,
  serverErrorPercent: 0.5,
  telemetryDelayP95Seconds: 2,
  serverErrorsAboveLimit: false,
  telemetryDelayAboveLimit: false,
};

function serve(body: object, session = RUI) {
  fakeApi({ "GET /api/metrics/technical": () => Response.json(body) }, session);
  renderAt("/painel/metricas");
}

async function card(title: string) {
  const heading = await screen.findByRole("heading", { name: title });
  return within(heading.closest("section") as HTMLElement);
}

describe("MetricsPage", () => {
  it("mostra o título e a nota do período", async () => {
    serve(OK);

    expect(await screen.findByRole("heading", { level: 1, name: "Métricas técnicas" })).toBeInTheDocument();
    expect(screen.getByText("Últimas 24 h, só pedidos a /api")).toBeInTheDocument();
  });

  it("indica que está a carregar", async () => {
    fakeApi({ "GET /api/metrics/technical": () => new Promise<Response>(() => {}) }, RUI);
    renderAt("/painel/metricas");

    expect(await screen.findByText("A carregar as métricas…")).toHaveAttribute("role", "status");
  });

  it("avisa quando as métricas não carregam", async () => {
    fakeApi({ "GET /api/metrics/technical": () => problem(500) }, RUI);
    renderAt("/painel/metricas");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar as métricas.");
  });

  it("mostra a latência p95 em ms, sem limiar", async () => {
    serve(OK);

    const latency = await card("Latência (p95)");
    expect(latency.getByText("300 ms")).toBeInTheDocument();
    expect(latency.queryByText(/Limite/)).not.toBeInTheDocument();
  });

  it("mostra as respostas 5xx com vírgula decimal e o limite", async () => {
    serve(OK);

    const errors = await card("Respostas 5xx");
    expect(errors.getByText("0,5 %")).toBeInTheDocument();
    expect(errors.getByText("Limite: 1 %")).toBeInTheDocument();
    expect(errors.queryByText("Acima de 1 %")).not.toBeInTheDocument();
  });

  it.each([
    [2, "2 s"],
    [2.5, "2,5 s"],
    [5, "5 s"],
  ])("mostra o atraso da telemetria %s s abaixo ou no limite, sem aviso", async (seconds, text) => {
    serve({ ...OK, telemetryDelayP95Seconds: seconds });

    const delay = await card("Atraso da telemetria (p95)");
    expect(delay.getByText(text)).toBeInTheDocument();
    expect(delay.getByText("Limite: 5 s")).toBeInTheDocument();
    expect(delay.queryByText("Acima de 5 s")).not.toBeInTheDocument();
  });

  it("assinala em texto o atraso da telemetria acima do limite", async () => {
    serve({ ...OK, telemetryDelayP95Seconds: 6, telemetryDelayAboveLimit: true });

    const delay = await card("Atraso da telemetria (p95)");
    expect(delay.getByText("6 s")).toBeInTheDocument();
    expect(delay.getByText("Acima de 5 s")).toBeInTheDocument();
    expect(delay.getByText("Acima de 5 s").closest("section")).toHaveClass("metric-card--alert");
  });

  it("assinala em texto as respostas 5xx acima do limite", async () => {
    serve({ ...OK, serverErrorPercent: 1.5, serverErrorsAboveLimit: true });

    const errors = await card("Respostas 5xx");
    expect(errors.getByText("1,5 %")).toBeInTheDocument();
    expect(errors.getByText("Acima de 1 %")).toBeInTheDocument();
  });

  it("diz por cartão quando não há dados", async () => {
    serve({
      requests: 0,
      latencyP95Millis: null,
      serverErrorPercent: null,
      telemetryDelayP95Seconds: null,
      serverErrorsAboveLimit: false,
      telemetryDelayAboveLimit: false,
    });

    for (const title of ["Latência (p95)", "Respostas 5xx", "Atraso da telemetria (p95)"]) {
      expect((await card(title)).getByText("Sem dados nas últimas 24 h")).toBeInTheDocument();
    }
  });

  it.each([
    ["administradora", SOFIA],
    ["coordenador", RUI],
    ["gestora do cliente", HELENA],
  ])("a rota está aberta a: %s", async (_name, account) => {
    serve(OK, account);

    expect(await screen.findByRole("heading", { level: 1, name: "Métricas técnicas" })).toBeInTheDocument();
  });

  it("o técnico não tem acesso às métricas", async () => {
    fakeApi({ "GET /api/metrics/technical": () => Response.json(OK) }, NIDIA);
    renderAt("/painel/metricas");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
  });
});
