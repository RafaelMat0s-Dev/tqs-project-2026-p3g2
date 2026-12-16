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

function answering(reply: () => Response) {
  vi.stubGlobal(
    "fetch",
    vi.fn(async () => reply()),
  );
}

beforeEach(() => {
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
    expect(screen.getByText("Levante a bicicleta até 09:15")).toBeInTheDocument();
  });

  it("usa a hora de Lisboa no verão (UTC+1)", async () => {
    vi.setSystemTime(new Date("2026-07-20T09:05:00Z"));
    answering(() => Response.json({ ...BOOKING, expiresAt: "2026-07-20T09:15:00Z" }));
    renderReservation();

    expect(await screen.findByText("Levante a bicicleta até 10:15")).toBeInTheDocument();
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

  it("mostra o tempo que falta calculado a partir do prazo do servidor", async () => {
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByRole("timer")).toHaveTextContent("10:00");
  });

  it("depois do prazo não oferece desbloquear", async () => {
    vi.setSystemTime(new Date("2026-11-20T09:15:01Z"));
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByRole("alert")).toHaveTextContent("O prazo de levantamento terminou");
    expect(screen.queryByRole("link", { name: "Desbloquear agora" })).not.toBeInTheDocument();
  });

  it("uma reserva futura mostra quando começa e não oferece desbloquear", async () => {
    vi.setSystemTime(new Date("2026-11-19T09:00:00Z"));
    answering(() => Response.json(BOOKING));
    renderReservation();

    expect(await screen.findByText(/Reserva futura: começa a/)).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: "Desbloquear agora" })).not.toBeInTheDocument();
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
