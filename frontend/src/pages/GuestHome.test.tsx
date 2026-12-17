import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { saveSession } from "../auth/session";
import { fakeApi, problem, renderAt } from "../test/fakeApi";

function booking(status: string) {
  return {
    id: "r1",
    vehicleId: "v1",
    vehicleCode: "B-09",
    hubId: "sao-bras",
    status,
    startsAt: "2026-12-16T10:00:00Z",
    expiresAt: "2026-12-16T10:15:00Z",
    endsAt: "2026-12-16T14:00:00Z",
    depositCents: 2500,
    cancelledAt: null,
  };
}

function signIn() {
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
}

describe("GuestHome", () => {
  afterEach(() => vi.useRealTimers());

  it("cumprimenta o hóspede, destaca a reserva ativa e leva à pesquisa do hub escolhido", async () => {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-12-15T10:00:00Z") });
    signIn();
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([booking("RESERVED")]),
      "GET /api/hubs/sao-bras/vehicles": () => Response.json([]),
    });
    renderAt("/");

    expect(screen.getByRole("heading", { level: 1, name: "Olá, Marta" })).toBeInTheDocument();
    const highlight = await screen.findByRole("heading", { level: 2, name: /B-09/ });
    expect(highlight).toHaveTextContent("São Brás");
    expect(screen.getByRole("link", { name: "Abrir reserva" })).toHaveAttribute("href", "/reservas/r1");
    await userEvent.selectOptions(screen.getByLabelText("Onde está?"), "São Brás");
    await userEvent.click(screen.getByRole("button", { name: "Ver bicicletas" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Bicicletas disponíveis" }),
    ).toBeInTheDocument();
  });

  it("sem reservas ativas diz-o e mostra os atalhos", async () => {
    signIn();
    fakeApi({ "GET /api/bookings/mine": () => Response.json([booking("CANCELLED")]) });
    renderAt("/");

    expect(await screen.findByRole("heading", { name: "Sem reservas ativas" })).toBeInTheDocument();
    const links = within(screen.getByRole("list", { name: "Atalhos" }));
    expect(links.getByRole("link", { name: "O meu histórico" })).toHaveAttribute("href", "/historico");
  });

  it("uma reserva em curso aparece como em curso", async () => {
    signIn();
    fakeApi({ "GET /api/bookings/mine": () => Response.json([booking("CONVERTED")]) });
    renderAt("/");

    expect(await screen.findByText("Em curso")).toBeInTheDocument();
  });

  it("se as reservas não carregam avisa sem esconder a pesquisa", async () => {
    signIn();
    fakeApi({ "GET /api/bookings/mine": () => problem(500) });
    renderAt("/");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar as suas reservas.");
    expect(screen.getByLabelText("Onde está?")).toBeInTheDocument();
  });

  it("a ligação Como funciona mostra a apresentação completa do serviço", async () => {
    signIn();
    fakeApi({ "GET /api/bookings/mine": () => Response.json([]) });
    renderAt("/#como-funciona");

    expect(
      screen.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeInTheDocument();
  });
});

describe("GuestHome: estados da reserva", () => {
  afterEach(() => vi.useRealTimers());

  function at(iso: string) {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date(iso) });
    signIn();
  }

  const TERMS = (minutes: number) => () =>
    Response.json({ depositCents: 2500, pickupWindowMinutes: minutes, maxDurationMinutes: 240 });

  it("levantamento disponível mostra o tempo estimado pelo contrato e leva ao desbloqueio", async () => {
    at("2026-12-16T10:16:00Z");
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([booking("RESERVED")]),
      "GET /api/bookings/terms": TERMS(20),
    });
    renderAt("/");

    expect(await screen.findByText("Levantamento disponível")).toBeInTheDocument();
    expect(screen.getByText(/04:00, aproximadamente/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear agora" })).toHaveAttribute(
      "href",
      "/reservas/r1/desbloquear",
    );
  });

  it("reserva futura mostra quando é e mantém um caminho para a reserva", async () => {
    at("2026-12-15T10:00:00Z");
    fakeApi({ "GET /api/bookings/mine": () => Response.json([booking("RESERVED")]) });
    renderAt("/");

    expect(await screen.findByText("Reserva futura")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Abrir reserva" })).toHaveAttribute("href", "/reservas/r1");
  });

  it("prazo estimado terminado avisa mas mantém a tentativa de desbloqueio", async () => {
    at("2026-12-16T10:20:00Z");
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([booking("RESERVED")]),
      "GET /api/bookings/terms": TERMS(15),
    });
    renderAt("/");

    expect(await screen.findByText("Prazo provavelmente terminado")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear agora" })).toBeInTheDocument();
  });

  it("sem as condições atuais não mostra contagem e mantém o desbloqueio", async () => {
    at("2026-12-16T10:05:00Z");
    fakeApi({ "GET /api/bookings/mine": () => Response.json([booking("RESERVED")]) });
    renderAt("/");

    expect(await screen.findByText("Levantamento em curso")).toBeInTheDocument();
    expect(screen.queryByText(/aproximadamente/)).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear agora" })).toBeInTheDocument();
  });

  it("viagem em curso leva de volta à viagem", async () => {
    at("2026-12-16T11:00:00Z");
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([booking("CONVERTED")]),
      "GET /api/trips?mine": () =>
        Response.json([
          { id: "t1", reservationId: "r1", status: "IN_PROGRESS", startedAt: "2026-12-16T10:30:00Z" },
        ]),
    });
    renderAt("/");

    expect(await screen.findByText("Viagem em curso")).toBeInTheDocument();
    expect(screen.getByText("Começou às 10:30.")).toBeInTheDocument();
    expect(await screen.findByRole("link", { name: "Voltar à viagem" })).toHaveAttribute(
      "href",
      "/viagens/t1",
    );
  });
});
