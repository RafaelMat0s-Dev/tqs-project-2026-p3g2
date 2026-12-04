import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { centsToEuros, eurosToCents, formatCents, lisbonLocalToUtcIso } from "../api/contract";
import { callTo, CONTRACT_V1, fakeApi, HELENA, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

const NOW = new Date("2026-12-15T09:00:00Z");
const PUBLISHED_V2 = {
  ...CONTRACT_V1,
  version: 2,
  effectiveFrom: "2027-01-01T10:00:00Z",
  perMinuteCents: 6,
};

function fact(label: string) {
  return screen.getByText(label, { selector: "dt" }).nextElementSibling;
}

function publishForm() {
  return screen.getByRole("form", { name: "Publicar nova versão" });
}

async function fillAndPublish(changes: Record<string, string>) {
  const user = userEvent.setup();
  const values = { "Entra em vigor (hora de Lisboa)": "2027-01-01T10:00", ...changes };
  for (const [label, value] of Object.entries(values)) {
    const input = screen.getByLabelText(label);
    await user.clear(input);
    if (value !== "") {
      await user.type(input, value);
    }
  }
  await user.click(screen.getByRole("button", { name: "Publicar nova versão" }));
}

function publishedBody(fetchMock: ReturnType<typeof fakeApi>) {
  const init = callTo(fetchMock, "PUT", "/api/contract");
  return init === undefined ? undefined : (JSON.parse(init.body as string) as Record<string, unknown>);
}

beforeEach(() => {
  vi.useFakeTimers({ toFake: ["Date"] });
  vi.setSystemTime(NOW);
});

afterEach(() => {
  vi.useRealTimers();
});

describe("ContractPage", () => {
  it("mostra os valores do contrato v1 formatados em euros, minutos, horas e anos", async () => {
    fakeApi({ "GET /api/contract": () => Response.json(CONTRACT_V1) }, RUI);
    renderAt("/painel/contrato");

    expect(await screen.findByText(/Versão 1/)).toHaveTextContent("Versão 1.");
    expect(fact("Desbloqueio")).toHaveTextContent("1,00 €");
    expect(fact("Preço por minuto")).toHaveTextContent("0,05 €");
    expect(fact("Caução")).toHaveTextContent("25,00 €");
    expect(fact("Por minuto")).toHaveTextContent("0,10 €");
    expect(fact("Tolerância")).toHaveTextContent("5 min");
    expect(fact("Limite")).toHaveTextContent("25,00 €");
    expect(fact("Crítico")).toHaveTextContent("4 h de operação");
    expect(fact("Alto")).toHaveTextContent("24 h de operação");
    expect(fact("Normal")).toHaveTextContent("72 h de operação");
    expect(fact("Bateria mínima para reservar")).toHaveTextContent("25 %");
    expect(fact("Janela de levantamento")).toHaveTextContent("15 min");
    expect(fact("Idade mínima para reservar")).toHaveTextContent("16 anos");
    expect(fact("Idade adulta")).toHaveTextContent("18 anos");
  });

  it("indica a data de entrada em vigor de uma versão posterior", async () => {
    fakeApi(
      {
        "GET /api/contract": () =>
          Response.json({ ...CONTRACT_V1, version: 2, effectiveFrom: "2026-12-01T10:00:00Z" }),
      },
      HELENA,
    );
    renderAt("/painel/contrato");

    expect(await screen.findByText(/Versão 2/)).toHaveTextContent(
      "Versão 2, em vigor desde 1 de dezembro de 2026.",
    );
  });

  it("avisa quando o contrato não carrega", async () => {
    fakeApi({ "GET /api/contract": () => problem(500) }, RUI);
    renderAt("/painel/contrato");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar o contrato.");
  });

  it("o técnico não tem acesso ao contrato", async () => {
    fakeApi({}, NIDIA);
    renderAt("/painel/contrato");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
  });

  it.each([
    [0, "0,00 €"],
    [5, "0,05 €"],
    [100, "1,00 €"],
    [2500, "25,00 €"],
    [5600, "56,00 €"],
  ])("formata %i cêntimos como %s", (cents, text) => {
    expect(formatCents(cents).replace(/\s/g, " ")).toBe(text);
  });

  it.each([RUI, HELENA])(
    "$displayName só consulta o contrato, sem formulário de publicação",
    async (account) => {
      fakeApi({ "GET /api/contract": () => Response.json(CONTRACT_V1) }, account);
      renderAt("/painel/contrato");

      expect(await screen.findByText(/Versão 1/)).toBeInTheDocument();
      expect(screen.queryByRole("form", { name: "Publicar nova versão" })).not.toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "Publicar nova versão" })).not.toBeInTheDocument();
    },
  );
});

describe("conversão de euros para cêntimos", () => {
  it.each([
    ["0", 0],
    ["0,00", 0],
    ["0,01", 1],
    ["0,05", 5],
    ["0,1", 10],
    ["0,29", 29],
    ["1", 100],
    ["1,00", 100],
    ["1,15", 115],
    ["4,35", 435],
    [" 25,00 ", 2500],
    ["000,50", 50],
    ["21474836,47", 2147483647],
  ])("«%s» € são %i cêntimos", (text, cents) => {
    expect(eurosToCents(text)).toBe(cents);
  });

  it.each([
    "",
    " ",
    "-0,01",
    "1,005",
    "1.00",
    "1,",
    ",50",
    "1,2,3",
    "abc",
    "1e2",
    "21474836,48",
    "99999999999",
  ])("«%s» não é um valor em euros aceite", (text) => {
    expect(eurosToCents(text)).toBeUndefined();
  });

  it.each([
    [0, "0,00"],
    [1, "0,01"],
    [5, "0,05"],
    [115, "1,15"],
    [2500, "25,00"],
    [2147483647, "21474836,47"],
  ])("%i cêntimos aparecem no formulário como «%s»", (cents, text) => {
    expect(centsToEuros(cents)).toBe(text);
  });
});

describe("conversão da hora de Lisboa para UTC", () => {
  it.each([
    ["2026-12-01T10:00", "2026-12-01T10:00:00.000Z"],
    ["2027-07-01T10:00", "2027-07-01T09:00:00.000Z"],
    ["2027-01-01T00:00", "2027-01-01T00:00:00.000Z"],
    ["2027-03-28T00:59", "2027-03-28T00:59:00.000Z"],
    ["2027-03-28T02:00", "2027-03-28T01:00:00.000Z"],
    ["2026-10-25T00:30", "2026-10-24T23:30:00.000Z"],
    ["2026-10-25T02:00", "2026-10-25T02:00:00.000Z"],
  ])("%s em Lisboa é %s", (local, utc) => {
    expect(lisbonLocalToUtcIso(local)).toBe(utc);
  });

  it.each(["", "2027-13-01T10:00", "2027-01-01", "amanhã"])("«%s» não é uma data e hora válida", (local) => {
    expect(lisbonLocalToUtcIso(local)).toBeUndefined();
  });
});

describe("publicar uma nova versão do contrato", () => {
  it("a administradora vê o formulário pré-preenchido com os valores em vigor", async () => {
    fakeApi({ "GET /api/contract": () => Response.json(CONTRACT_V1) }, SOFIA);
    renderAt("/painel/contrato");

    expect(await screen.findByRole("form", { name: "Publicar nova versão" })).toBeInTheDocument();
    expect(screen.getByLabelText("Desbloqueio (€)")).toHaveValue("1,00");
    expect(screen.getByLabelText("Preço por minuto (€)")).toHaveValue("0,05");
    expect(screen.getByLabelText("Caução (€)")).toHaveValue("25,00");
    expect(screen.getByLabelText("Sobretaxa por minuto (€)")).toHaveValue("0,10");
    expect(screen.getByLabelText("Tolerância da sobretaxa (min)")).toHaveValue("5");
    expect(screen.getByLabelText("Limite da sobretaxa (€)")).toHaveValue("25,00");
    expect(screen.getByLabelText("Prazo crítico (h de operação)")).toHaveValue("4");
    expect(screen.getByLabelText("Prazo alto (h de operação)")).toHaveValue("24");
    expect(screen.getByLabelText("Prazo normal (h de operação)")).toHaveValue("72");
    expect(screen.getByLabelText("Bateria mínima para reservar (%)")).toHaveValue("25");
    expect(screen.getByLabelText("Janela de levantamento (min)")).toHaveValue("15");
    expect(screen.getByLabelText("Idade mínima para reservar (anos)")).toHaveValue("16");
    expect(screen.getByLabelText("Idade adulta (anos)")).toHaveValue("18");
    expect(screen.getByLabelText("Entra em vigor (hora de Lisboa)")).toHaveValue("");
  });

  it("envia o PUT com os termos em cêntimos, a data em UTC e o cabeçalho CSRF", async () => {
    const fetchMock = fakeApi(
      {
        "GET /api/contract": () => Response.json(CONTRACT_V1),
        "PUT /api/contract": () => Response.json(PUBLISHED_V2, { status: 201 }),
      },
      SOFIA,
    );
    renderAt("/painel/contrato");
    await screen.findByRole("form", { name: "Publicar nova versão" });

    await fillAndPublish({ "Preço por minuto (€)": "0,06" });

    await screen.findByText(/Versão 2 publicada/);
    const init = callTo(fetchMock, "PUT", "/api/contract");
    expect(new Headers(init?.headers).get("X-XSRF-TOKEN")).toBe("csrf-token");
    expect(new Headers(init?.headers).get("Content-Type")).toBe("application/json");
    expect(publishedBody(fetchMock)).toEqual({
      effectiveFrom: "2027-01-01T10:00:00.000Z",
      unlockFeeCents: 100,
      perMinuteCents: 6,
      depositCents: 2500,
      surchargePerMinuteCents: 10,
      surchargeToleranceMinutes: 5,
      surchargeCapCents: 2500,
      slaCriticalHours: 4,
      slaHighHours: 24,
      slaNormalHours: 72,
      minimumBatteryPercentage: 25,
      pickupWindowMinutes: 15,
      minimumAge: 16,
      adultAge: 18,
      consumptionHundredthsPerKm: 150,
      consumptionHundredthsPerClimbMeter: 6,
    });
  });

  it("reenvia os campos do contrato que o formulário não mostra", async () => {
    const fetchMock = fakeApi(
      {
        "GET /api/contract": () => Response.json({ ...CONTRACT_V1, maxDurationMinutes: 240 }),
        "PUT /api/contract": () => Response.json(PUBLISHED_V2, { status: 201 }),
      },
      SOFIA,
    );
    renderAt("/painel/contrato");
    await screen.findByRole("form", { name: "Publicar nova versão" });

    await fillAndPublish({ "Preço por minuto (€)": "0,08" });

    await screen.findByText(/Versão 2 publicada/);
    const body = publishedBody(fetchMock);
    expect(body).toMatchObject({ maxDurationMinutes: 240, perMinuteCents: 8 });
    expect(body).not.toHaveProperty("version");
  });

  it("depois de publicar mostra a mensagem de sucesso e a versão nova", async () => {
    fakeApi(
      {
        "GET /api/contract": () => Response.json(CONTRACT_V1),
        "PUT /api/contract": () => Response.json(PUBLISHED_V2, { status: 201 }),
      },
      SOFIA,
    );
    renderAt("/painel/contrato");
    await screen.findByRole("form", { name: "Publicar nova versão" });

    await fillAndPublish({ "Preço por minuto (€)": "0,06" });

    expect(await screen.findByRole("status")).toHaveTextContent(
      /^Versão 2 publicada\. Entra em vigor a 1 de janeiro de 2027.*10:00\.$/,
    );
    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("Nova versão do contrato");
    expect(screen.getByText(/^Versão 2, entra em vigor a/)).toBeInTheDocument();
    expect(fact("Preço por minuto")).toHaveTextContent("0,06 €");
    expect(screen.getByLabelText("Preço por minuto (€)")).toHaveValue("0,06");
  });

  it.each([
    [400, undefined, "Os dados enviados não são válidos. Verifique os campos e tente de novo."],
    [403, undefined, "Sem permissão para publicar. Só a administradora pode publicar uma nova versão do contrato."],
    [
      409,
      "BR10",
      "Foi publicada outra versão entretanto. Recarregue a página para ver o contrato atual e tente de novo. (regra BR10)",
    ],
    [422, "BR10", "A nova versão do contrato tem de entrar em vigor depois da versão 1. (regra BR10)"],
    [500, undefined, "Não foi possível publicar a nova versão. Tente novamente dentro de momentos."],
  ])("a resposta %i mostra um erro em português", async (status, rule, message) => {
    fakeApi(
      {
        "GET /api/contract": () => Response.json(CONTRACT_V1),
        "PUT /api/contract": () =>
          new Response(
            JSON.stringify({
              status,
              rule,
              detail:
                status === 422
                  ? "A nova versão do contrato tem de entrar em vigor depois da versão 1."
                  : undefined,
            }),
            { status, headers: { "Content-Type": "application/problem+json" } },
          ),
      },
      SOFIA,
    );
    renderAt("/painel/contrato");
    await screen.findByRole("form", { name: "Publicar nova versão" });

    await fillAndPublish({});

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByText(/Versão 1/)).toHaveTextContent("Versão 1.");
  });

  it.each([
    ["Desbloqueio (€)", "0", true],
    ["Desbloqueio (€)", "-0,01", false],
    ["Caução (€)", "0,00", true],
    ["Caução (€)", "25,005", false],
    ["Limite da sobretaxa (€)", "", false],
    ["Tolerância da sobretaxa (min)", "0", true],
    ["Tolerância da sobretaxa (min)", "-1", false],
    ["Prazo crítico (h de operação)", "1", true],
    ["Prazo crítico (h de operação)", "0", false],
    ["Prazo alto (h de operação)", "0", false],
    ["Prazo normal (h de operação)", "0", false],
    ["Bateria mínima para reservar (%)", "0", true],
    ["Bateria mínima para reservar (%)", "100", true],
    ["Bateria mínima para reservar (%)", "101", false],
    ["Bateria mínima para reservar (%)", "24,5", false],
    ["Janela de levantamento (min)", "1", true],
    ["Janela de levantamento (min)", "0", false],
    ["Idade mínima para reservar (anos)", "0", true],
    ["Idade mínima para reservar (anos)", "-1", false],
    ["Idade adulta (anos)", "16", true],
    ["Idade adulta (anos)", "15", false],
    ["Entra em vigor (hora de Lisboa)", "2026-12-15T09:00", true],
    ["Entra em vigor (hora de Lisboa)", "2026-12-15T08:59", false],
    ["Entra em vigor (hora de Lisboa)", "", false],
  ])("«%s» = «%s» é aceite no cliente: %s", async (label, value, accepted) => {
    const fetchMock = fakeApi(
      {
        "GET /api/contract": () => Response.json(CONTRACT_V1),
        "PUT /api/contract": () => Response.json(PUBLISHED_V2, { status: 201 }),
      },
      SOFIA,
    );
    renderAt("/painel/contrato");
    await screen.findByRole("form", { name: "Publicar nova versão" });

    await fillAndPublish({ [label]: value });

    if (accepted) {
      expect(await screen.findByRole("status")).toHaveTextContent(/Versão 2 publicada/);
      expect(screen.getByLabelText(label)).not.toHaveAttribute("aria-invalid", "true");
    } else {
      expect(await screen.findByRole("alert")).toHaveTextContent("Corrija os campos assinalados.");
      expect(screen.getByLabelText(label)).toHaveAttribute("aria-invalid", "true");
      expect(screen.getByLabelText(label)).toHaveAccessibleDescription(/.+/);
      expect(callTo(fetchMock, "PUT", "/api/contract")).toBeUndefined();
    }
    expect(publishForm()).toBeInTheDocument();
  });
});
