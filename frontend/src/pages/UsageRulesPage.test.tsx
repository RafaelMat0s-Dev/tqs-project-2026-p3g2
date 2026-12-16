import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { type ContractHistoryEntry } from "../api/contract";
import { type Location } from "../api/locations";
import { callTo, CONTRACT_V1, fakeApi, HELENA, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

const LOCATIONS: Location[] = [
  {
    code: "hotel-alvina-mar",
    name: "Hotel Alvina Mar",
    kind: "HUB",
    latitude: 37.0894,
    longitude: -8.2475,
    docks: 12,
    freeDocks: 2,
    acceptsReturns: true,
  },
  {
    code: "miradouro-costa-norte",
    name: "Miradouro da Costa Norte",
    kind: "POINT_OF_INTEREST",
    latitude: 37.13,
    longitude: -8.29,
    docks: 0,
    freeDocks: 0,
    acceptsReturns: false,
  },
];

const HISTORY_V1: ContractHistoryEntry[] = [
  {
    version: 1,
    effectiveFrom: CONTRACT_V1.effectiveFrom,
    publishedAt: "1970-01-01T00:00:00Z",
    author: null,
    changes: [],
    contract: CONTRACT_V1,
  },
];

function serveDefault(session = HELENA, routes: Record<string, (init: RequestInit) => Response> = {}) {
  return fakeApi(
    {
      "GET /api/contract": () => Response.json(CONTRACT_V1),
      "GET /api/contract/versions": () => Response.json(HISTORY_V1),
      "GET /api/locations": () => Response.json(LOCATIONS),
      ...routes,
    },
    session,
  );
}

describe("UsageRulesPage", () => {
  it("carrega regras de uso, hubs (sem pontos de interesse) e histórico de versões", async () => {
    serveDefault();
    renderAt("/painel/regras");

    expect(await screen.findByLabelText("Duração máxima da reserva (min)")).toHaveValue(240);
    expect(screen.getByRole("heading", { level: 1, name: "Regras de uso e histórico" })).toBeInTheDocument();
    expect(screen.getByLabelText("Idade mínima para reservar (anos)")).toHaveValue(16);
    expect(screen.getByLabelText("Idade adulta (anos)")).toHaveValue(18);
    expect(screen.getByLabelText("Hora-limite de regresso (HH:MM)")).toHaveValue("18:00");
    expect(screen.getByLabelText("Velocidade de ida e volta (km/h)")).toHaveValue(15);

    const hubsList = within(screen.getByRole("list", { name: "Hubs registados" }));
    expect(hubsList.getByText("Hotel Alvina Mar")).toBeInTheDocument();
    expect(hubsList.getByText("10 bicicletas estacionadas · 2 docas livres")).toBeInTheDocument();
    expect(hubsList.queryByText("Miradouro da Costa Norte")).not.toBeInTheDocument();

    const historyList = within(screen.getByRole("list", { name: "Versões do contrato" }));
    expect(historyList.getByText("Versão 1")).toBeInTheDocument();
    expect(historyList.getByText("Versão inicial do contrato.")).toBeInTheDocument();
  });

  it("cada campo das regras tem a sua ajuda ligada ao campo", async () => {
    serveDefault();
    renderAt("/painel/regras");

    expect(await screen.findByLabelText("Duração máxima da reserva (min)")).toHaveAccessibleDescription(
      "Intervalo permitido: 30 a 480 minutos (regra BR11).",
    );
    expect(screen.getByLabelText("Idade mínima para reservar (anos)")).toHaveAccessibleDescription(
      "Abaixo desta idade não se pode reservar (regra BR14).",
    );
    expect(screen.getByLabelText("Idade adulta (anos)")).toHaveAccessibleDescription(
      "Igual ou superior à idade mínima (regra BR14).",
    );
    expect(screen.getByLabelText("Hora-limite de regresso (HH:MM)")).toHaveAccessibleDescription(
      "Formato de 24 horas, por exemplo 18:00 (regra BR5).",
    );
    expect(screen.getByLabelText("Velocidade de ida e volta (km/h)")).toHaveAccessibleDescription(
      "Intervalo permitido: 1 a 100 km/h (regra BR5).",
    );
  });

  it("mostra erro quando falha o carregamento inicial", async () => {
    serveDefault(HELENA, { "GET /api/contract/versions": () => problem(500) });
    renderAt("/painel/regras");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar as regras de uso e os hubs.",
    );
  });

  it("permite à gestora alterar as regras de uso e atualiza o histórico", async () => {
    const user = userEvent.setup();
    const v2 = {
      ...CONTRACT_V1,
      version: 2,
      maxDurationMinutes: 180,
      returnDeadline: "19:00",
      roundTripSpeedKmh: 20,
    };
    const historyV2: ContractHistoryEntry[] = [
      {
        version: 2,
        effectiveFrom: "2026-11-10T10:00:00Z",
        publishedAt: "2026-11-10T10:00:00Z",
        author: "helena@marazul.test",
        changes: [
          { field: "maxDurationMinutes", previousValue: "240", newValue: "180" },
          { field: "returnDeadline", previousValue: "18:00", newValue: "19:00" },
          { field: "roundTripSpeedKmh", previousValue: "15", newValue: "20" },
        ],
        contract: v2,
      },
      ...HISTORY_V1,
    ];
    let versionCalls = 0;
    const fetchMock = serveDefault(HELENA, {
      "GET /api/contract/versions": () => {
        versionCalls += 1;
        return Response.json(versionCalls === 1 ? HISTORY_V1 : historyV2);
      },
      "PATCH /api/contract/usage-rules": () => Response.json(v2, { status: 201 }),
    });
    renderAt("/painel/regras");

    const durationInput = await screen.findByLabelText("Duração máxima da reserva (min)");
    const deadlineInput = screen.getByLabelText("Hora-limite de regresso (HH:MM)");
    const speedInput = screen.getByLabelText("Velocidade de ida e volta (km/h)");
    await user.clear(durationInput);
    await user.type(durationInput, "180");
    await user.clear(deadlineInput);
    await user.type(deadlineInput, "19:00");
    await user.clear(speedInput);
    await user.type(speedInput, "20");
    await user.click(screen.getByRole("button", { name: "Guardar regras" }));

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Versão 2 publicada. Só se aplica às reservas criadas depois.",
    );
    expect(JSON.parse(callTo(fetchMock, "PATCH", "/api/contract/usage-rules")?.body as string)).toEqual({
      maxDurationMinutes: 180,
      minimumAge: 16,
      adultAge: 18,
      returnDeadline: "19:00",
      roundTripSpeedKmh: 20,
    });

    const historyList = within(screen.getByRole("list", { name: "Versões do contrato" }));
    expect(historyList.getByText("Versão 2")).toBeInTheDocument();
    expect(historyList.getByText(/helena@marazul\.test/)).toBeInTheDocument();
    expect(historyList.getByText(/240 min para 180 min/)).toBeInTheDocument();
    expect(historyList.getByText(/18:00 para 19:00/)).toBeInTheDocument();
    expect(historyList.getByText(/15 km\/h para 20 km\/h/)).toBeInTheDocument();
  });

  it("valida localmente duração fora de 30-480 (BR11) e idade adulta abaixo da mínima (BR14)", async () => {
    const user = userEvent.setup();
    const fetchMock = serveDefault();
    renderAt("/painel/regras");

    const durationInput = await screen.findByLabelText("Duração máxima da reserva (min)");
    await user.clear(durationInput);
    await user.type(durationInput, "500");
    await user.click(screen.getByRole("button", { name: "Guardar regras" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("regra BR11");

    await user.clear(durationInput);
    await user.type(durationInput, "180");
    const minAgeInput = screen.getByLabelText("Idade mínima para reservar (anos)");
    const adultAgeInput = screen.getByLabelText("Idade adulta (anos)");
    await user.clear(minAgeInput);
    await user.type(minAgeInput, "18");
    await user.clear(adultAgeInput);
    await user.type(adultAgeInput, "16");
    await user.click(screen.getByRole("button", { name: "Guardar regras" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("regra BR14");

    await user.clear(adultAgeInput);
    await user.type(adultAgeInput, "18");
    const deadlineInput = screen.getByLabelText("Hora-limite de regresso (HH:MM)");
    await user.clear(deadlineInput);
    await user.type(deadlineInput, "25:00");
    await user.click(screen.getByRole("button", { name: "Guardar regras" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("regra BR5");

    await user.clear(deadlineInput);
    await user.type(deadlineInput, "18:00");
    const speedInput = screen.getByLabelText("Velocidade de ida e volta (km/h)");
    await user.clear(speedInput);
    await user.type(speedInput, "101");
    await user.click(screen.getByRole("button", { name: "Guardar regras" }));
    expect(await screen.findByRole("alert")).toHaveTextContent("regra BR5");

    expect(callTo(fetchMock, "PATCH", "/api/contract/usage-rules")).toBeUndefined();
  });

  it("atualiza lotação de um hub e mostra erro BR12 do servidor se inferior às estacionadas", async () => {
    const user = userEvent.setup();
    serveDefault(HELENA, {
      "PATCH /api/hubs/hotel-alvina-mar/capacity": (init) => {
        const body = JSON.parse(init.body as string) as { docks: number };
        if (body.docks < 10) {
          return new Response(
            JSON.stringify({
              status: 422,
              rule: "BR12",
              detail: "A lotação não pode ser inferior às 10 bicicletas estacionadas neste hub.",
            }),
            { status: 422, headers: { "Content-Type": "application/problem+json" } },
          );
        }
        return Response.json({ ...LOCATIONS[0], docks: body.docks, freeDocks: body.docks - 10 });
      },
    });
    renderAt("/painel/regras");

    const docksInput = await screen.findByLabelText("Lotação (docas)");
    await user.clear(docksInput);
    await user.type(docksInput, "8");
    await user.click(screen.getByRole("button", { name: "Guardar" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "A lotação não pode ser inferior às 10 bicicletas estacionadas neste hub. (regra BR12)",
    );

    await user.clear(docksInput);
    await user.type(docksInput, "10");
    await user.click(screen.getByRole("button", { name: "Guardar" }));

    expect(await screen.findByRole("status")).toHaveTextContent(
      "Lotação de Hotel Alvina Mar atualizada para 10 docas.",
    );
    expect(screen.getByText("10 bicicletas estacionadas · 0 docas livres")).toBeInTheDocument();
  });

  it("valida localmente lotação fora de 4-40 (BR12)", async () => {
    const user = userEvent.setup();
    const fetchMock = serveDefault();
    renderAt("/painel/regras");

    const docksInput = await screen.findByLabelText("Lotação (docas)");
    await user.clear(docksInput);
    await user.type(docksInput, "3");
    await user.click(screen.getByRole("button", { name: "Guardar" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("regra BR12");
    expect(callTo(fetchMock, "PATCH", "/api/hubs/hotel-alvina-mar/capacity")).toBeUndefined();
  });

  it.each([
    ["administradora", SOFIA, true],
    ["gestora do cliente", HELENA, true],
    ["coordenador", RUI, false],
    ["técnico", NIDIA, false],
  ])("controlo de acesso para %s: %s", async (_role, account, allowed) => {
    serveDefault(account);
    renderAt("/painel/regras");

    if (allowed) {
      expect(
        await screen.findByRole("heading", { level: 1, name: "Regras de uso e histórico" }),
      ).toBeInTheDocument();
    } else {
      expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    }
  });
});
