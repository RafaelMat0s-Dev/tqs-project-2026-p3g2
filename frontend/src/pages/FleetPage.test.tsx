import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { isLowBattery } from "../api/fleet";
import { fakeApi, HELENA, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

const THRESHOLD = "GET /api/vehicles/low-battery-threshold";

function vehicle(
  code: string,
  status: string,
  battery: number | null,
  hub = "hotel-alvina-mar",
  lastReadingAt: string | null = "2026-11-20T14:31:07Z",
) {
  return {
    id: code,
    code,
    type: "E_BIKE",
    baseHubCode: hub,
    status,
    batteryPercentage: battery,
    lastReadingAt,
  };
}

const FLEET = [
  vehicle("B-03", "AVAILABLE", 80),
  vehicle("B-05", "AVAILABLE", 24),
  vehicle("B-06", "AVAILABLE", 25, "praia-da-ribeira"),
  vehicle("B-07", "AVAILABLE", null, "sao-bras", null),
  vehicle("B-09", "RESERVED", 70, "praia-da-ribeira"),
  vehicle("B-11", "IN_USE", 50, "sao-bras"),
  vehicle("B-17", "MAINTENANCE", 10, "sao-bras"),
  vehicle("B-33", "DISABLED", 45, "marina-norte"),
];

function fleetApi(minimum = 25, vehicles: unknown[] = FLEET, session = RUI) {
  return fakeApi(
    {
      "GET /api/vehicles": () => Response.json(vehicles),
      [THRESHOLD]: () => Response.json({ minimumBatteryPercentage: minimum }),
    },
    session,
  );
}

async function rows() {
  const table = await screen.findByRole("table", { name: "Bicicletas da frota" });
  return within(table)
    .getAllByRole("row")
    .slice(1)
    .map((row) => within(row).getByRole("rowheader").textContent);
}

describe("isLowBattery", () => {
  it.each([
    [24, 25, true],
    [25, 25, false],
    [26, 25, false],
    [29, 30, true],
    [30, 30, false],
    [0, 0, false],
  ])("%i %% com mínimo de %i %% é baixa: %s", (battery, minimum, low) => {
    expect(isLowBattery({ batteryPercentage: battery }, minimum)).toBe(low);
  });

  it("uma bicicleta sem leitura não conta como bateria baixa", () => {
    expect(isLowBattery({ batteryPercentage: null }, 25)).toBe(false);
  });
});

describe("FleetPage", () => {
  it("mostra no topo do painel a faixa de choque da B-17 em São Brás", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json(FLEET),
        [THRESHOLD]: () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/alerts": () =>
          Response.json([
            {
              id: "a1",
              vehicleCode: "B-17",
              hubId: "sao-bras",
              severity: "CRITICAL",
              detectedAt: new Date(Date.now() - 5000).toISOString(),
              acknowledgedBy: null,
              acknowledgedAt: null,
            },
          ]),
      },
      RUI,
    );
    renderAt("/painel/frota");

    expect(await screen.findByRole("alert")).toHaveTextContent("Choque · B-17 · São Brás");
    expect(screen.getByText(/há \d+ s/)).toBeInTheDocument();
  });

  it("o Rui vê o estado, o tipo, a bateria, o hub e a última leitura de cada bicicleta", async () => {
    fleetApi();
    renderAt("/painel/frota");

    expect(await screen.findByRole("heading", { level: 1, name: "Painel da frota" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Voltar ao painel" })).toHaveAttribute("href", "/painel");
    expect(await rows()).toEqual(["B-03", "B-05", "B-06", "B-07", "B-09", "B-11", "B-17", "B-33"]);

    const b05 = screen.getByRole("row", { name: /B-05/ });
    expect(within(b05).getByRole("rowheader")).toHaveTextContent("B-05");
    expect(
      within(b05)
        .getAllByRole("cell")
        .map((cell) => cell.textContent),
    ).toEqual([
      "Elétrica",
      "Disponível",
      "24 %Baixa",
      "Hotel Alvina Mar",
      expect.stringMatching(/^há \d+ d$/),
    ]);
    const b07 = screen.getByRole("row", { name: /B-07/ });
    expect(within(b07).getAllByRole("cell")[2]).toHaveTextContent("Sem leitura");
    expect(within(b07).getAllByRole("cell")[4]).toHaveTextContent("—");
    expect(screen.getByRole("row", { name: /B-33/ })).toHaveTextContent("marina-norte");
    expect(screen.getByText("8 de 8 bicicletas")).toBeInTheDocument();
  });

  it("resume a frota por estado e conta as de bateria baixa pelo mínimo do contrato", async () => {
    fleetApi();
    renderAt("/painel/frota");

    const stats = within(await screen.findByRole("list", { name: "Frota por estado" })).getAllByRole(
      "listitem",
    );
    expect(stats.map((stat) => stat.textContent)).toEqual([
      "4Disponíveis",
      "1Reservadas",
      "1Em uso",
      "1Em manutenção",
      "1Inativas",
      "0Abatidas",
      "2Abaixo de 25 %",
    ]);
  });

  it("o filtro de bateria baixa mostra a de 24 % e não a de 25 %, com o mínimo do contrato", async () => {
    const user = userEvent.setup();
    fleetApi(25);
    renderAt("/painel/frota");

    await user.click(await screen.findByRole("checkbox", { name: "Bateria baixa (abaixo de 25 %)" }));

    expect(await rows()).toEqual(["B-05", "B-17"]);
    expect(screen.getByText("2 de 8 bicicletas")).toBeInTheDocument();
  });

  it("o limiar acompanha o contrato: com mínimo de 26 % a de 25 % também é baixa", async () => {
    const user = userEvent.setup();
    fleetApi(26);
    renderAt("/painel/frota");

    await user.click(await screen.findByRole("checkbox", { name: "Bateria baixa (abaixo de 26 %)" }));

    expect(await rows()).toEqual(["B-05", "B-06", "B-17"]);
  });

  it("filtra por estado e por hub e combina os filtros", async () => {
    const user = userEvent.setup();
    fleetApi();
    renderAt("/painel/frota");

    await user.selectOptions(await screen.findByLabelText("Estado"), "AVAILABLE");
    expect(await rows()).toEqual(["B-03", "B-05", "B-06", "B-07"]);

    await user.selectOptions(screen.getByLabelText("Hub"), "praia-da-ribeira");
    expect(await rows()).toEqual(["B-06"]);

    await user.selectOptions(screen.getByLabelText("Estado"), "");
    expect(await rows()).toEqual(["B-06", "B-09"]);

    const hubs = within(screen.getByLabelText("Hub"))
      .getAllByRole("option")
      .map((option) => option.textContent);
    expect(hubs).toEqual(["Todos", "Hotel Alvina Mar", "marina-norte", "Praia da Ribeira", "São Brás"]);
  });

  it("diz quando nenhuma bicicleta corresponde aos filtros e limpa-os", async () => {
    const user = userEvent.setup();
    fleetApi();
    renderAt("/painel/frota");

    await user.selectOptions(await screen.findByLabelText("Estado"), "RETIRED");

    expect(screen.getByText("Nenhuma bicicleta corresponde aos filtros.")).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Limpar filtros" }));
    expect(await rows()).toHaveLength(8);
  });

  it("diz quando ainda não há bicicletas registadas", async () => {
    fleetApi(25, []);
    renderAt("/painel/frota");

    expect(await screen.findByText("Ainda não há bicicletas registadas na frota.")).toBeInTheDocument();
  });

  it("a técnica também abre o painel da frota", async () => {
    fleetApi(25, FLEET, NIDIA);
    renderAt("/painel/frota");

    expect(await rows()).toHaveLength(8);
  });

  it.each([
    ["a Helena", HELENA],
    ["a Sofia", SOFIA],
  ])("%s não tem acesso ao painel da frota", async (_name, account) => {
    const fetchMock = fleetApi(25, FLEET, account);
    renderAt("/painel/frota");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(fetchMock.mock.calls.map(([url]) => url)).not.toContain("/api/vehicles");
  });

  it("um 403 da API mostra a página Sem acesso", async () => {
    fakeApi({ "GET /api/vehicles": () => problem(403), [THRESHOLD]: () => problem(403) }, RUI);
    renderAt("/painel/frota");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Voltar ao painel" })).toBeInTheDocument();
  });

  it("mostra um erro quando a frota não carrega e volta a tentar", async () => {
    const user = userEvent.setup();
    let calls = 0;
    fakeApi(
      {
        "GET /api/vehicles": () => (++calls === 1 ? problem(500) : Response.json(FLEET)),
        [THRESHOLD]: () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      RUI,
    );
    renderAt("/painel/frota");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar a frota.");
    await user.click(screen.getByRole("button", { name: "Tentar de novo" }));

    await waitFor(async () => expect(await rows()).toHaveLength(8));
  });

  it("mostra que está a carregar enquanto espera pela API", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => new Promise<Response>(() => undefined),
        [THRESHOLD]: () => Response.json({ minimumBatteryPercentage: 25 }),
      },
      RUI,
    );
    renderAt("/painel/frota");

    expect(await screen.findByText("A carregar a frota…")).toBeInTheDocument();
  });
});

describe("FleetPage e os hubs da rede", () => {
  it("mostra no filtro e na tabela os nomes dos hubs devolvidos pela API", async () => {
    fakeApi(
      {
        "GET /api/vehicles": () => Response.json([vehicle("B-33", "AVAILABLE", 45, "marina-norte")]),
        [THRESHOLD]: () => Response.json({ minimumBatteryPercentage: 25 }),
        "GET /api/locations": () =>
          Response.json([{ code: "marina-norte", name: "Marina do Norte", kind: "HUB" }]),
      },
      RUI,
    );
    renderAt("/painel/frota");

    expect(await screen.findByRole("cell", { name: "Marina do Norte" })).toBeInTheDocument();
    expect(screen.getByRole("option", { name: "Marina do Norte" })).toBeInTheDocument();
  });
});
