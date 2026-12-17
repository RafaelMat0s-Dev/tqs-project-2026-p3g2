import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { callTo, fakeApi, problem, renderAt } from "../test/fakeApi";
import { MARTA_BOOKING, OPEN_WINDOW_BOOKING, RUNNING_BOOKING, signInAsMarta } from "../test/bookingFixtures";

const CANCELLED = { ...MARTA_BOOKING, status: "CANCELLED", cancelledAt: "2026-12-04T09:00:00Z" };

function lifecycle(status: number, rule: string) {
  return new Response(JSON.stringify({ status, rule }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

beforeEach(signInAsMarta);
afterEach(() => {
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

describe("MyBookingsPage", () => {
  it("mostra A carregar enquanto espera pela lista", async () => {
    fakeApi({ "GET /api/bookings/mine": () => new Promise<Response>(() => undefined) });
    renderAt("/reservas");

    expect(await screen.findByRole("status")).toHaveTextContent("A carregar as suas reservas…");
  });

  it("mostra o vazio quando não há reservas", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([]) });
    renderAt("/reservas");

    expect(await screen.findByText("Ainda não tem reservas.")).toBeInTheDocument();
  });

  it("mostra um erro quando a lista falha", async () => {
    fakeApi({ "GET /api/bookings/mine": () => problem(500) });
    renderAt("/reservas");

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar as reservas. Tente novamente dentro de momentos.",
    );
  });

  it("cada reserva liga ao seu detalhe em /reservas/:id", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING, RUNNING_BOOKING]) });
    renderAt("/reservas");

    const links = await screen.findAllByRole("link", { name: "Ver detalhe" });
    expect(links.map((link) => link.getAttribute("href"))).toEqual([
      `/reservas/${MARTA_BOOKING.id}`,
      `/reservas/${RUNNING_BOOKING.id}`,
    ]);
  });

  it("lista o código, o hub pelo nome, o intervalo e o estado", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING, RUNNING_BOOKING]) });
    renderAt("/reservas");

    const items = within(await screen.findByRole("list", { name: "As minhas reservas" })).getAllByRole(
      "listitem",
    );
    expect(items).toHaveLength(2);
    expect(items[0]).toHaveTextContent("B-17");
    expect(items[0]).toHaveTextContent("Hotel Alvina Mar");
    expect(items[0]).toHaveTextContent("Reservada das 10:00 às 14:00 de 05/12");
    expect(items[0]).toHaveTextContent("Levantamento a partir das 10:00");
    expect(items[0]).toHaveTextContent("Reserva futura");
    expect(items[1]).toHaveTextContent("B-21");
    expect(items[1]).toHaveTextContent("Em curso");
  });

  it("uma reserva que ainda não começou tem Cancelar e mantém a tentativa de Desbloquear", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING]) });
    renderAt("/reservas");

    expect(await screen.findByRole("button", { name: "Cancelar reserva" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();
  });

  it("o tempo que falta segue o contrato em vigor e não o expiresAt original", async () => {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-11-20T09:16:00Z") });
    const created = { ...MARTA_BOOKING, startsAt: "2026-11-20T09:00:00Z", expiresAt: "2026-11-20T09:15:00Z" };
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([created]),
      "GET /api/bookings/terms": () =>
        Response.json({ depositCents: 2500, pickupWindowMinutes: 20, maxDurationMinutes: 240 }),
    });
    renderAt("/reservas");

    expect(await screen.findByText(/Levantamento disponível · faltam cerca de 04:00/)).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();
  });

  it("com o contrato reduzido o prazo estimado terminou mas a tentativa continua disponível", async () => {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-11-20T09:12:00Z") });
    const created = { ...MARTA_BOOKING, startsAt: "2026-11-20T09:00:00Z", expiresAt: "2026-11-20T09:15:00Z" };
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([created]),
      "GET /api/bookings/terms": () =>
        Response.json({ depositCents: 2500, pickupWindowMinutes: 10, maxDurationMinutes: 240 }),
    });
    renderAt("/reservas");

    expect(await screen.findByText("Prazo de levantamento provavelmente terminado")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();
  });

  it("sem as condições atuais não mostra contagem e mantém Desbloquear", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([OPEN_WINDOW_BOOKING]) });
    renderAt("/reservas");

    expect(await screen.findByText("Levantamento em curso")).toBeInTheDocument();
    expect(screen.queryByText(/faltam/)).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();
  });

  it("uma reserva com a janela aberta tem Desbloquear e Cancelar", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([OPEN_WINDOW_BOOKING]) });
    renderAt("/reservas");

    expect(await screen.findByRole("link", { name: "Desbloquear" })).toHaveAttribute(
      "href",
      "/reservas/b2/desbloquear",
    );
    expect(screen.getByRole("button", { name: "Cancelar reserva" })).toBeInTheDocument();
  });

  it("uma reserva fora do prazo de levantamento não tem Cancelar", async () => {
    const late = { ...MARTA_BOOKING, startsAt: "2000-01-01T10:00:00Z", expiresAt: "2000-01-01T10:15:00Z" };
    fakeApi({ "GET /api/bookings/mine": () => Response.json([late]) });
    renderAt("/reservas");

    await screen.findByText("B-17");
    expect(screen.queryByRole("button", { name: "Cancelar reserva" })).not.toBeInTheDocument();
  });

  it("uma reserva em curso não tem ações", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([RUNNING_BOOKING]) });
    renderAt("/reservas");

    await screen.findByText("B-21");
    expect(screen.queryByRole("link", { name: "Desbloquear" })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Cancelar reserva" })).not.toBeInTheDocument();
  });

  it("pede confirmação acessível e o Não volta atrás sem cancelar", async () => {
    const fetchMock = fakeApi({ "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING]) });
    renderAt("/reservas");

    await userEvent.click(await screen.findByRole("button", { name: "Cancelar reserva" }));

    const confirmation = screen.getByRole("alertdialog", { name: "Cancelar a reserva da B-17?" });
    expect(within(confirmation).getByRole("button", { name: "Não" })).toHaveFocus();
    await userEvent.click(within(confirmation).getByRole("button", { name: "Não" }));

    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cancelar reserva" })).toHaveFocus();
    expect(callTo(fetchMock, "DELETE", "/api/bookings/b1")).toBeUndefined();
  });

  it("o Escape fecha a confirmação", async () => {
    fakeApi({ "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING]) });
    renderAt("/reservas");

    await userEvent.click(await screen.findByRole("button", { name: "Cancelar reserva" }));
    await userEvent.keyboard("{Escape}");

    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  });

  it("o Sim, cancelar cancela, liberta a caução e tira a reserva da lista", async () => {
    let cancelled = false;
    const fetchMock = fakeApi({
      "GET /api/bookings/mine": () => Response.json(cancelled ? [] : [MARTA_BOOKING]),
      "DELETE /api/bookings/b1": () => {
        cancelled = true;
        return Response.json(CANCELLED);
      },
    });
    renderAt("/reservas");

    await userEvent.click(await screen.findByRole("button", { name: "Cancelar reserva" }));
    await userEvent.click(screen.getByRole("button", { name: "Sim, cancelar" }));

    expect(await screen.findByText("Reserva cancelada. A caução foi libertada.")).toBeInTheDocument();
    expect(callTo(fetchMock, "DELETE", "/api/bookings/b1")).toBeDefined();
    expect(await screen.findByText("Ainda não tem reservas.")).toBeInTheDocument();
  });

  it.each([
    [problem(403), "Esta reserva pertence a outro hóspede."],
    [problem(404), "Não encontrámos esta reserva."],
    [
      lifecycle(409, "RESERVATION_LIFECYCLE"),
      "Esta reserva já não pode ser cancelada: a viagem já começou ou o prazo terminou.",
    ],
    [problem(500), "Não foi possível cancelar a reserva. Tente novamente dentro de momentos."],
  ])("o erro do cancelamento %# é traduzido", async (response, message) => {
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([MARTA_BOOKING]),
      "DELETE /api/bookings/b1": () => response.clone(),
    });
    renderAt("/reservas");

    await userEvent.click(await screen.findByRole("button", { name: "Cancelar reserva" }));
    await userEvent.click(screen.getByRole("button", { name: "Sim, cancelar" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByRole("button", { name: "Cancelar reserva" })).toBeInTheDocument();
  });

  it("sem sessão de hóspede reencaminha para a entrada", async () => {
    sessionStorage.clear();
    fakeApi({});
    renderAt("/reservas");

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
  });

  it("o prazo de levantamento que termina com a página aberta retira o Cancelar e mantém a tentativa de Desbloquear", async () => {
    vi.useFakeTimers({
      toFake: ["Date"],
      now: new Date("2998-12-31T23:59:50Z"),
    });
    const open = {
      ...OPEN_WINDOW_BOOKING,
      startsAt: "2998-12-31T23:50:53Z",
      expiresAt: "2998-12-31T23:59:53Z",
    };
    fakeApi({
      "GET /api/bookings/mine": () => Response.json([open]),
      "GET /api/bookings/terms": () =>
        Response.json({ depositCents: 2500, pickupWindowMinutes: 9, maxDurationMinutes: 240 }),
    });
    renderAt("/reservas");

    expect(await screen.findByText(/Levantamento disponível · faltam cerca de 00:03/)).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Cancelar reserva" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();

    vi.setSystemTime(new Date("2998-12-31T23:59:54Z"));

    expect(await screen.findByText("Prazo de levantamento provavelmente terminado")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Cancelar reserva" })).not.toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Desbloquear" })).toBeInTheDocument();
    vi.useRealTimers();
  });
});
