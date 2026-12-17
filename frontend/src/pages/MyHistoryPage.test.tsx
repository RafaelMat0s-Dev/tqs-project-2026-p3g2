import { screen, within } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { clearSession, readSession, saveSession } from "../auth/session";
import { fakeApi, renderAt } from "../test/fakeApi";

const MARTA = {
  token: "tok-marta",
  guestId: "g-marta",
  name: "Marta",
  expiresAt: "2999-01-01T00:00:00Z",
};

beforeEach(() => saveSession(MARTA));
afterEach(() => clearSession());

describe("MyHistoryPage", () => {
  it("mostra duas viagens terminadas e uma em curso com duração, encargo separado e pendente destacado", async () => {
    fakeApi({
      "GET /api/trips?mine": () =>
        Response.json([
          {
            id: "t-ongoing",
            reservationId: "r-3",
            vehicleId: "v-3",
            vehicleCode: "B-03",
            startedAt: "2026-12-08T10:00:00Z",
            originHubCode: "sao-bras",
            destinationCode: null,
            returnRequiredPercentage: null,
            returnWarning: null,
            tripReturn: null,
            status: "IN_PROGRESS",
            durationSeconds: 900,
            chargedMinutes: 15,
            unlockFeeCents: 100,
            timeCents: 75,
            surchargeMinutes: 0,
            surchargeCents: 0,
            chargeCents: 175,
            pendingCents: 0,
          },
          {
            id: "t-pending",
            reservationId: "r-2",
            vehicleId: "v-2",
            vehicleCode: "B-02",
            startedAt: "2026-12-07T09:00:00Z",
            originHubCode: "hotel-alvina-mar",
            destinationCode: null,
            returnRequiredPercentage: null,
            returnWarning: null,
            tripReturn: {
              tripId: "t-pending",
              hubCode: "praia-da-ribeira",
              startedAt: "2026-12-07T09:00:00Z",
              endedAt: "2026-12-07T19:00:00Z",
              durationSeconds: 36000,
              contractVersion: 1,
              chargedMinutes: 600,
              unlockFeeCents: 100,
              timeCents: 3000,
              surchargeMinutes: 355,
              surchargeCents: 2500,
              chargeCents: 5600,
              settlement: {
                depositCents: 2500,
                capturedCents: 2500,
                releasedCents: 0,
                extraCents: 3100,
                status: "PENDING",
                retrying: false,
                pendingCents: 3100,
              },
            },
            status: "FINISHED",
            durationSeconds: 36000,
            chargedMinutes: 600,
            unlockFeeCents: 100,
            timeCents: 3000,
            surchargeMinutes: 355,
            surchargeCents: 2500,
            chargeCents: 5600,
            pendingCents: 3100,
          },
          {
            id: "t-ok",
            reservationId: "r-1",
            vehicleId: "v-1",
            vehicleCode: "B-01",
            startedAt: "2026-12-06T09:00:00Z",
            originHubCode: "hotel-alvina-mar",
            destinationCode: null,
            returnRequiredPercentage: null,
            returnWarning: null,
            tripReturn: null,
            status: "FINISHED",
            durationSeconds: 1800,
            chargedMinutes: 30,
            unlockFeeCents: 100,
            timeCents: 150,
            surchargeMinutes: 0,
            surchargeCents: 0,
            chargeCents: 250,
            pendingCents: 0,
          },
        ]),
      "GET /api/charges": () => Response.json({ charges: [], pendingCents: 3100 }),
    });

    renderAt("/historico");

    expect(await screen.findByRole("heading", { name: "O meu histórico" })).toBeInTheDocument();

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent("Valor em falta: 31,00 €");

    const list = screen.getByRole("list", { name: "O meu histórico de viagens" });
    const items = within(list).getAllByRole("listitem");
    expect(items).toHaveLength(3);

    expect(items[0]).toHaveTextContent("B-03");
    expect(items[0]).toHaveTextContent("Em curso");
    expect(items[0]).toHaveTextContent("Duração: 15 min 00 s");
    expect(items[0]).toHaveTextContent("Desbloqueio1,00 €");
    expect(items[0]).toHaveTextContent("Tempo0,75 €");

    expect(items[1]).toHaveTextContent("B-02");
    expect(items[1]).toHaveTextContent("Terminada");
    expect(items[1]).toHaveTextContent("Encargo pendente");
    expect(items[1]).toHaveTextContent("Sobretaxa25,00 €");
    expect(items[1]).toHaveTextContent("Encargo pendente: 31,00 € em falta.");

    expect(items[2]).toHaveTextContent("B-01");
    expect(items[2]).toHaveTextContent("Total2,50 €");
  });

  it("mostra estado vazio quando o hóspede ainda não tem viagens", async () => {
    fakeApi({
      "GET /api/trips?mine": () => Response.json([]),
      "GET /api/charges": () => Response.json({ charges: [], pendingCents: 0 }),
    });

    renderAt("/historico");

    expect(await screen.findByText("Ainda não tem viagens registadas.")).toBeInTheDocument();
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("mostra erro quando o carregamento falha", async () => {
    fakeApi({
      "GET /api/trips?mine": () => Response.json({ detail: "erro" }, { status: 500 }),
      "GET /api/charges": () => Response.json({ charges: [], pendingCents: 0 }),
    });

    renderAt("/historico");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar o histórico. Tente novamente dentro de momentos.",
    );
  });

  it("401 limpa a sessão de hóspede e redireciona para o login", async () => {
    fakeApi({
      "GET /api/trips?mine": () => Response.json({ title: "Não autenticado" }, { status: 401 }),
      "GET /api/charges": () => Response.json({ charges: [], pendingCents: 0 }),
    });

    renderAt("/historico");

    expect(await screen.findByText("A sua sessão terminou. Entre novamente.")).toBeInTheDocument();
    expect(readSession()).toBeNull();
  });

  it("401 em /api/charges também limpa a sessão e redireciona para o login", async () => {
    fakeApi({
      "GET /api/trips?mine": () => Response.json([]),
      "GET /api/charges": () => Response.json({ title: "Não autenticado" }, { status: 401 }),
    });

    renderAt("/historico");

    expect(await screen.findByText("A sua sessão terminou. Entre novamente.")).toBeInTheDocument();
    expect(readSession()).toBeNull();
  });

  it("mostra «Pagamento concluído» só quando a liquidação está capturada ou cobrada", async () => {
    const finished = (id: string, status: string) => ({
      id,
      reservationId: "r" + id,
      vehicleId: "v1",
      vehicleCode: "B-" + id,
      startedAt: "2026-12-01T10:00:00Z",
      originHubCode: "sao-bras",
      destinationCode: null,
      returnRequiredPercentage: null,
      returnWarning: null,
      status: "FINISHED",
      tripReturn: {
        tripId: id,
        hubCode: "sao-bras",
        startedAt: "2026-12-01T10:00:00Z",
        endedAt: "2026-12-01T10:10:00Z",
        durationSeconds: 600,
        contractVersion: 1,
        chargedMinutes: 10,
        unlockFeeCents: 100,
        timeCents: 50,
        surchargeMinutes: 0,
        surchargeCents: 0,
        chargeCents: 150,
        settlement: {
          depositCents: 2500,
          capturedCents: 150,
          releasedCents: 2350,
          extraCents: 0,
          status,
          retrying: false,
        },
      },
    });
    fakeApi({
      "GET /api/trips?mine": () => Response.json([finished("1", "CAPTURED"), finished("2", "SETTLING")]),
      "GET /api/charges": () => Response.json({ pendingCents: 0, charges: [] }),
    });
    renderAt("/historico");

    const items = within(
      await screen.findByRole("list", { name: "O meu histórico de viagens" }),
    ).getAllByRole("listitem");
    expect(items[0]).toHaveTextContent("Pagamento concluído");
    expect(items[1]).not.toHaveTextContent("Pagamento concluído");
  });
});
