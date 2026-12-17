import { screen, within } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { fakeApi, HELENA, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

function vehicle(code: string, status: string, battery: number | null) {
  return {
    id: code,
    code,
    type: "E_BIKE",
    baseHubCode: "hotel-alvina-mar",
    status,
    batteryPercentage: battery,
    lastReadingAt: null,
  };
}

const FLEET = [
  vehicle("B-03", "AVAILABLE", 80),
  vehicle("B-05", "AVAILABLE", 24),
  vehicle("B-06", "AVAILABLE", 25),
  vehicle("B-07", "AVAILABLE", null),
  vehicle("B-09", "RESERVED", 70),
  vehicle("B-11", "IN_USE", 50),
  vehicle("B-17", "MAINTENANCE", 10),
  vehicle("B-33", "DISABLED", 45),
];

function stats() {
  return within(screen.getByRole("list", { name: "Frota por estado" }))
    .getAllByRole("listitem")
    .map((stat) => stat.textContent);
}

function inShortcuts() {
  return within(screen.getByRole("list", { name: "Atalhos" }));
}

function shortcuts() {
  return within(screen.getByRole("list", { name: "Atalhos" })).getAllByRole("listitem");
}

describe("DashboardPage", () => {
  it("a administradora vê os atalhos das contas e do contrato, sem a frota", async () => {
    fakeApi({}, SOFIA);
    renderAt("/painel");

    expect(await screen.findByRole("heading", { level: 1, name: "Olá, Sofia" })).toBeInTheDocument();
    expect(inShortcuts().getByRole("link", { name: "Contas de staff" })).toHaveAttribute(
      "href",
      "/painel/contas",
    );
    expect(inShortcuts().getByRole("link", { name: "Contrato" })).toHaveAttribute("href", "/painel/contrato");
    expect(inShortcuts().getByRole("link", { name: "Importar estadias" })).toHaveAttribute(
      "href",
      "/admin/estadias",
    );
    expect(shortcuts()[2]).toHaveTextContent("Carregar o ficheiro JSON das estadias e dos ocupantes.");
    expect(screen.queryByText("Em breve")).not.toBeInTheDocument();
    expect(screen.queryByRole("list", { name: "Frota por estado" })).not.toBeInTheDocument();
    expect(inShortcuts().queryByRole("link", { name: "Frota" })).not.toBeInTheDocument();
  });

  it("o operador vê a frota por estado e as disponíveis abaixo do mínimo do contrato", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      RUI,
    );
    renderAt("/painel");

    const stats = within(await screen.findByRole("list", { name: "Frota por estado" })).getAllByRole(
      "listitem",
    );
    expect(stats.map((stat) => stat.textContent)).toEqual([
      "4Disponíveis",
      "1Reservadas",
      "1Em uso",
      "1Em manutenção",
      "1Inativas",
    ]);
    expect(
      screen.getByRole("heading", { name: "Disponíveis abaixo de 25 % de bateria" }),
    ).toBeInTheDocument();
    const low = within(screen.getByRole("list", { name: "Bateria abaixo do mínimo" })).getAllByRole(
      "listitem",
    );
    expect(low.map((item) => item.textContent)).toEqual([
      "B-05 24 % · Hotel Alvina Mar",
      "B-07 0 % · Hotel Alvina Mar",
    ]);
    expect(inShortcuts().getByRole("link", { name: "Contrato" })).toBeInTheDocument();
    expect(inShortcuts().getByRole("link", { name: "Frota" })).toHaveAttribute("href", "/painel/frota");
    expect(inShortcuts().getByRole("link", { name: "Bilhetes de manutenção" })).toHaveAttribute(
      "href",
      "/painel/bilhetes",
    );
    expect(inShortcuts().getByRole("link", { name: "Viagens em curso" })).toHaveAttribute(
      "href",
      "/painel/viagens",
    );
  });

  it("diz quando nenhuma disponível está abaixo do mínimo", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json([vehicle("B-03", "AVAILABLE", 80)]),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      RUI,
    );
    renderAt("/painel");

    expect(
      await screen.findByText("Nenhuma bicicleta disponível está abaixo do mínimo do contrato."),
    ).toBeInTheDocument();
  });

  it("o técnico vê a frota e os atalhos da frota e dos seus bilhetes, sem o contrato", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/contract": () => problem(403),
      },
      NIDIA,
    );
    renderAt("/painel");

    expect(await screen.findByRole("list", { name: "Frota por estado" })).toBeInTheDocument();
    expect(stats()).toContain("4Disponíveis");
    expect(shortcuts()).toHaveLength(3);
    expect(inShortcuts().getByRole("link", { name: "Frota" })).toHaveAttribute("href", "/painel/frota");
    expect(shortcuts()[2]).toHaveTextContent("Os meus bilhetes");
    expect(inShortcuts().getByRole("link", { name: "Os meus bilhetes" })).toHaveAttribute(
      "href",
      "/painel/meus-bilhetes",
    );
    expect(inShortcuts().queryByRole("link", { name: "Contrato" })).not.toBeInTheDocument();
  });

  it("a gestora do cliente vê o contrato e os indicadores com ligação, sem a frota", async () => {
    fakeApi({}, HELENA);
    renderAt("/painel");

    expect(
      await within(await screen.findByRole("list", { name: "Atalhos" })).findByRole("link", {
        name: "Contrato",
      }),
    ).toBeInTheDocument();
    expect(inShortcuts().getByRole("link", { name: "Indicadores" })).toHaveAttribute(
      "href",
      "/painel/indicadores",
    );
    expect(inShortcuts().queryByRole("link", { name: "Frota" })).not.toBeInTheDocument();
  });

  it.each([
    ["o coordenador", true, RUI],
    ["o técnico", true, NIDIA],
    ["a administradora", false, SOFIA],
    ["a gestora do cliente", false, HELENA],
  ])("%s: vê o atalho Gestão da frota: %s", async (_name, visible, account) => {
    fakeApi({}, account);
    renderAt("/painel");

    await screen.findByRole("list", { name: "Atalhos" });
    const link = inShortcuts().queryByRole("link", { name: "Gestão da frota" });
    if (visible) {
      expect(link).toHaveAttribute("href", "/painel/frota/gestao");
      expect(link?.closest("li")).toHaveTextContent("Registar bicicletas e ativar, desativar ou abater.");
    } else {
      expect(link).not.toBeInTheDocument();
    }
  });

  it("mostra um erro quando a frota não carrega", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => problem(500),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      RUI,
    );
    renderAt("/painel");

    expect(await screen.findByText("Não foi possível carregar a frota.")).toHaveAttribute("role", "alert");
  });

  it.each([
    ["administradora", SOFIA],
    ["coordenador", RUI],
    ["gestora do cliente", HELENA],
  ])("mostra o atalho das métricas técnicas a: %s", async (_name, account) => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      account,
    );
    renderAt("/painel");

    expect(
      await within(await screen.findByRole("list", { name: "Atalhos" })).findByRole("link", {
        name: "Métricas técnicas",
      }),
    ).toHaveAttribute("href", "/painel/metricas");
  });

  it("o técnico não tem o atalho das métricas técnicas", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/contract": () => problem(403),
      },
      NIDIA,
    );
    renderAt("/painel");

    await screen.findByRole("list", { name: "Frota por estado" });
    expect(screen.queryByText("Métricas técnicas")).not.toBeInTheDocument();
  });

  it.each([
    ["administradora", SOFIA],
    ["coordenador", RUI],
    ["gestora do cliente", HELENA],
  ])("mostra o atalho dos indicadores a: %s", async (_name, account) => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      account,
    );
    renderAt("/painel");

    expect(
      await within(await screen.findByRole("list", { name: "Atalhos" })).findByRole("link", {
        name: "Indicadores",
      }),
    ).toHaveAttribute("href", "/painel/indicadores");
  });

  it("o técnico não tem o atalho dos indicadores", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/contract": () => problem(403),
      },
      NIDIA,
    );
    renderAt("/painel");

    await screen.findByRole("list", { name: "Frota por estado" });
    expect(screen.queryByText("Indicadores")).not.toBeInTheDocument();
  });

  it.each([
    ["administradora", SOFIA],
    ["gestora do cliente", HELENA],
  ])("mostra o atalho das regras de uso a: %s", async (_name, account) => {
    fakeApi({}, account);
    renderAt("/painel");

    expect(
      await within(await screen.findByRole("list", { name: "Atalhos" })).findByRole("link", {
        name: "Regras de uso",
      }),
    ).toHaveAttribute("href", "/painel/regras");
  });

  it.each([
    ["coordenador", RUI],
    ["técnico", NIDIA],
  ])("não mostra o atalho das regras de uso a: %s", async (_name, account) => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        "GET /api/vehicles/low-battery-threshold": () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/contract": () => problem(403),
      },
      account,
    );
    renderAt("/painel");

    await screen.findByRole("list", { name: "Frota por estado" });
    expect(screen.queryByText("Regras de uso")).not.toBeInTheDocument();
  });
});
