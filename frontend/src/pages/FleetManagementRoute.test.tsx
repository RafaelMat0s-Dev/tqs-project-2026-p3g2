import { screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { fakeApi, HELENA, NIDIA, renderAt, RUI, SOFIA } from "../test/fakeApi";

describe("rota /painel/frota/gestao", () => {
  it.each([
    ["o Rui", RUI],
    ["a Nídia", NIDIA],
  ])("%s abre a página Gestão da frota", async (_name, account) => {
    fakeApi({ "GET /api/vehicles": () => Response.json([]) }, account);
    renderAt("/painel/frota/gestao");

    expect(await screen.findByRole("heading", { level: 1, name: "Gestão da frota" })).toBeInTheDocument();
  });

  it.each([
    ["a Helena", HELENA],
    ["a Sofia", SOFIA],
  ])("%s não tem acesso à gestão da frota", async (_name, account) => {
    const fetchMock = fakeApi({ "GET /api/vehicles": () => Response.json([]) }, account);
    renderAt("/painel/frota/gestao");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(fetchMock.mock.calls.map(([url]) => url)).not.toContain("/api/vehicles");
  });
});
