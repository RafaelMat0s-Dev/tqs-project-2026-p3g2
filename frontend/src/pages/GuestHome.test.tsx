import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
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
  it("cumprimenta o hóspede, destaca a reserva ativa e leva à pesquisa do hub escolhido", async () => {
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
