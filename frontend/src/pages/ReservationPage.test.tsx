import { render, screen, waitFor } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { readSession, saveSession } from "../auth/session";

const BOOKING = {
  id: "r1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  status: "RESERVED",
  startsAt: "2026-11-20T09:00:00Z",
  expiresAt: "2026-11-20T09:15:00Z",
  endsAt: "2026-11-20T13:00:00Z",
  depositCents: 2500,
};

function renderReservation() {
  render(
    <MemoryRouter initialEntries={["/reservas/r1"]}>
      <App />
    </MemoryRouter>,
  );
}

let termsMinutes: number | null = 15;

function answering(reply: () => Response, trips: object[] = []) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async (url: string) => {
      if (url === "/api/bookings/terms") {
        return termsMinutes === null
          ? new Response("{}", { status: 500 })
          : Response.json({ depositCents: 2500, pickupWindowMinutes: termsMinutes, maxDurationMinutes: 240 });
      }
      if (url === "/api/trips?mine") {
        return Response.json(trips);
      }
      return reply();
    }),
  );
}

beforeEach(() => {
  termsMinutes = 15;
  vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-11-20T09:05:00Z") });
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("ReservationPage", () => {
  it("mostra a bicicleta reservada e a hora limite em Lisboa", async () => {
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByText("B-17 reservada")).toBeInTheDocument();
    expect(
      await screen.findByText("Pelas condições atuais, levante a bicicleta até 09:15"),
    ).toBeInTheDocument();
  });

  it("usa a hora de Lisboa no verão (UTC+1)", async () => {
    vi.setSystemTime(new Date("2026-07-20T09:05:00Z"));
    answering(() => Response.json({ ...BOOKING, startsAt: "2026-07-20T09:00:00Z" }));
    renderReservation();

    expect(
      await screen.findByText("Pelas condições atuais, levante a bicicleta até 10:15"),
    ).toBeInTheDocument();
  });

  it("mostra a caução vinda do servidor", async () => {
    answering(() => Response.json({ ...BOOKING, depositCents: 4000 }));
    renderReservation();

    expect(await screen.findByText(/^Caução de 40,00\s€ pré-autorizada$/)).toBeInTheDocument();
  });

  it("liga a Desbloquear agora para o desbloqueio da reserva", async () => {
    answering(() => Response.json(BOOKING));
    renderReservation();

    const link = await screen.findByRole("link", { name: "Desbloquear agora" });
    expect(link).toHaveAttribute("href", "/reservas/r1/desbloquear");
  });

  it("mostra o tempo que falta calculado a partir do contrato em vigor", async () => {
    termsMinutes = 20;
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByRole("timer")).toHaveTextContent("15:00");
  });

  it("depois do prazo estimado avisa mas mantém a tentativa de desbloqueio", async () => {
    vi.setSystemTime(new Date("2026-11-20T09:15:01Z"));
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByText(/o prazo de levantamento terminou às 09:15/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Tentar desbloquear" })).toHaveAttribute(
      "href",
      "/reservas/r1/desbloquear",
    );
  });

  it("no limite exato a janela continua aberta", async () => {
    vi.setSystemTime(new Date("2026-11-20T09:15:00Z"));
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByRole("timer")).toHaveTextContent("00:00");
    expect(screen.getByRole("link", { name: "Desbloquear agora" })).toBeInTheDocument();
  });

  it("contrato alterado para menos tempo: o prazo estimado segue o contrato, não o expiresAt original", async () => {
    termsMinutes = 10;
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(
      await screen.findByText("Pelas condições atuais, levante a bicicleta até 09:10"),
    ).toBeInTheDocument();
    expect(screen.queryByText(/09:15/)).not.toBeInTheDocument();
  });

  it("sem as condições atuais não mostra hora limite e mantém o desbloqueio", async () => {
    termsMinutes = null;
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByText(/enquanto a reserva estiver ativa/)).toBeInTheDocument();
    expect(screen.queryByText(/levante a bicicleta até/i)).not.toBeInTheDocument();
    expect(screen.queryByRole("timer")).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear agora" })).toBeInTheDocument();
  });

  it("uma reserva futura mostra quando começa e mantém a tentativa de desbloqueio", async () => {
    vi.setSystemTime(new Date("2026-11-19T09:00:00Z"));
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByText(/Reserva futura: começa a/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Tentar desbloquear" })).toBeInTheDocument();
  });

  it.each([
    ["RESERVED", "B-17 reservada", /pré-autorizada/],
    ["CONVERTED", "B-17 em viagem", /pré-autorizada/],
    ["CANCELLED", "Reserva da B-17 cancelada", /^Valor inicial de 25,00\s€$/],
    ["EXPIRED", "Reserva da B-17 expirada", /^Valor inicial de 25,00\s€$/],
    ["COMPLETED", "Viagem com a B-17 concluída", /^Valor inicial de 25,00\s€$/],
  ])("uma reserva %s tem o título e a caução certos", async (status, title, deposit) => {
    answering(() => Response.json({ ...BOOKING, status }));
    renderReservation();

    expect(await screen.findByRole("heading", { level: 1, name: title })).toBeInTheDocument();
    expect(screen.getByText(deposit)).toBeInTheDocument();
    if (status === "CANCELLED" || status === "EXPIRED" || status === "COMPLETED") {
      expect(screen.queryByText(/pré-autorizada/)).not.toBeInTheDocument();
    }
  });

  it("uma reserva concluída liga ao recibo da viagem", async () => {
    answering(
      () => Response.json({ ...BOOKING, status: "COMPLETED" }),
      [{ id: "t9", reservationId: "r1", status: "COMPLETED" }],
    );
    renderReservation();

    expect(await screen.findByRole("link", { name: "Ver o recibo" })).toHaveAttribute("href", "/viagens/t9");
  });

  it("uma reserva concluída sem viagem encontrada liga ao histórico", async () => {
    answering(
      () => Response.json({ ...BOOKING, status: "COMPLETED" }),
      [{ id: "t8", reservationId: "outra", status: "COMPLETED" }],
    );
    renderReservation();

    expect(await screen.findByRole("link", { name: "Ver o histórico" })).toHaveAttribute(
      "href",
      "/historico",
    );
  });

  it.each([
    ["CANCELLED", "Esta reserva foi cancelada."],
    ["EXPIRED", "Esta reserva expirou sem levantamento."],
    ["COMPLETED", "A viagem desta reserva já terminou."],
  ])("uma reserva %s explica o estado", async (status, text) => {
    answering(() => Response.json({ ...BOOKING, status }));
    renderReservation();

    expect(await screen.findByText(text)).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Desbloquear agora" })).not.toBeInTheDocument();
  });

  it("reserva inexistente ou de outro mostra a mensagem 404", async () => {
    answering(
      () =>
        new Response(JSON.stringify({ detail: "Reserva não encontrada." }), {
          status: 404,
          headers: { "Content-Type": "application/problem+json" },
        }),
    );
    renderReservation();

    expect(await screen.findByRole("alert")).toHaveTextContent("Reserva não encontrada.");
  });

  it("401 limpa a sessão e vai para o login", async () => {
    answering(
      () => new Response("{}", { status: 401, headers: { "Content-Type": "application/problem+json" } }),
    );
    renderReservation();

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    await waitFor(() => expect(readSession()).toBeNull());
  });
});
