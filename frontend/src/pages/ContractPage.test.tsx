import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { formatCents } from "../api/contract";
import { CONTRACT_V1, fakeApi, HELENA, NIDIA, problem, renderAt, RUI } from "../test/fakeApi";

function fact(label: string) {
  return screen.getByText(label, { selector: "dt" }).nextElementSibling;
}

describe("ContractPage", () => {
  it("mostra os valores do contrato v1 formatados em euros, minutos e horas", async () => {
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
});
