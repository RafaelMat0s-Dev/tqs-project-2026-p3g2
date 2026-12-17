import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { readSession, saveSession } from "../auth/session";

const SESSION = { token: "t1", guestId: "g1", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" };

function renderAt(path: string, state?: unknown) {
  render(
    <MemoryRouter
      initialEntries={[
        { pathname: path.split("?")[0], search: path.includes("?") ? "?" + path.split("?")[1] : "", state },
      ]}
    >
      <App />
    </MemoryRouter>,
  );
}

function problem(status: number, body: object) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

async function submitCode(code: string) {
  await userEvent.type(screen.getByLabelText("Código pessoal"), code);
  await userEvent.click(screen.getByRole("button", { name: "Entrar" }));
}

beforeEach(() => sessionStorage.clear());
afterEach(() => vi.unstubAllGlobals());

describe("LoginPage", () => {
  it("guarda a sessão, vai para a página inicial e mostra o nome na barra", async () => {
    const fetchMock = vi
      .fn()
      .mockImplementation(async (url: string) =>
        url === "/api/guests/me/stay"
          ? Response.json({ me: { id: "g1", adult: false }, occupants: [] })
          : Response.json(SESSION),
      );
    vi.stubGlobal("fetch", fetchMock);
    renderAt("/login");

    await submitCode("MARTA-2026");

    expect(await screen.findByRole("heading", { level: 1, name: "Olá, Marta" })).toBeInTheDocument();
    expect(await screen.findByRole("button", { name: "Conta de Marta" })).toBeInTheDocument();
    expect(screen.queryByLabelText("Código pessoal")).not.toBeInTheDocument();
    expect(readSession()).toEqual(SESSION);
    const [path, init] = fetchMock.mock.calls.find(([url]) => url === "/api/auth/guest") as [
      string,
      RequestInit,
    ];
    expect(path).toBe("/api/auth/guest");
    expect(JSON.parse(init.body as string)).toEqual({ code: "MARTA-2026" });
  });

  it("desativa o botão durante o pedido", async () => {
    vi.stubGlobal("fetch", vi.fn().mockReturnValue(new Promise(() => undefined)));
    renderAt("/login");

    await submitCode("X");

    expect(await screen.findByRole("button", { name: "A entrar…" })).toBeDisabled();
  });

  it.each([
    [401, {}, "Código incorreto. Confirme o código que recebeu no check-in."],
    [
      422,
      { rule: "BR13" },
      "Este código não é válido neste momento. Vale do check-in até 2 horas depois do check-out.",
    ],
    [429, {}, "Demasiadas tentativas. Aguarde um minuto e tente novamente."],
    [400, {}, "Escreva o seu código pessoal."],
    [500, {}, "Não foi possível entrar. Tente novamente dentro de momentos."],
  ])("mostra a mensagem do estado %i", async (status, body, message) => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async () => problem(status, body)),
    );
    renderAt("/login");

    await submitCode("ERRADO");

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent(message);
    const input = screen.getByLabelText("Código pessoal");
    expect(input).toHaveAttribute("aria-invalid", "true");
    expect(input).toHaveAttribute("aria-describedby", alert.id);
  });

  it("no 422 BR13 mostra o detalhe devolvido pela API", async () => {
    const detail =
      "Este código não é válido neste momento. Vale do check-in até 3 horas depois do check-out.";
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async () => problem(422, { rule: "BR13", detail })),
    );
    renderAt("/login");

    await submitCode("ERRADO");

    expect(await screen.findByRole("alert")).toHaveTextContent(detail);
  });

  it("uma falha de rede mostra a mensagem genérica", async () => {
    vi.stubGlobal("fetch", vi.fn().mockRejectedValue(new TypeError("rede")));
    renderAt("/login");

    await submitCode("X");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível entrar.");
  });

  it("um 429 não apaga a sessão já guardada", async () => {
    saveSession(SESSION);
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async () => problem(429, {})),
    );
    renderAt("/login");

    await submitCode("X");

    expect(await screen.findByRole("alert")).toHaveTextContent("Demasiadas tentativas.");
    expect(readSession()).toEqual(SESSION);
  });
});

describe("regresso à página pedida", () => {
  function stubLogin() {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(async (url: string) => {
        if (url === "/api/auth/guest") {
          return Response.json(SESSION);
        }
        if (url === "/api/guests/me/stay") {
          return Response.json({ me: { id: "g1", adult: false }, occupants: [] });
        }
        return Response.json({ status: "UP" });
      }),
    );
  }

  it("depois de entrar volta à página de origem", async () => {
    stubLogin();
    renderAt("/login", { from: "/reservas/r1/desbloquear" });

    await submitCode("MARTA-2026");

    expect(await screen.findByRole("heading", { name: "Desbloquear bicicleta" })).toBeInTheDocument();
  });

  it.each([["//evil.com"], ["https://evil.com"], ["/\\evil.com"], [42], [undefined]])(
    "ignora a origem inválida %s e vai para a página inicial",
    async (from) => {
      stubLogin();
      renderAt("/login", { from });

      await submitCode("MARTA-2026");

      expect(await screen.findByRole("heading", { level: 1, name: "Olá, Marta" })).toBeInTheDocument();
    },
  );

  it("sem origem vai para a página inicial", async () => {
    stubLogin();
    renderAt("/login");

    await submitCode("MARTA-2026");

    expect(await screen.findByRole("heading", { level: 1, name: "Olá, Marta" })).toBeInTheDocument();
  });

  it("uma sessão expirada em /reservas/... volta aí depois de entrar", async () => {
    saveSession({ ...SESSION, expiresAt: "2000-01-01T00:00:00Z" });
    stubLogin();
    renderAt("/reservas/r1/desbloquear");
    await screen.findByText("A sua sessão terminou. Entre novamente.");

    await submitCode("MARTA-2026");

    expect(await screen.findByRole("heading", { name: "Desbloquear bicicleta" })).toBeInTheDocument();
  });
});

describe("barra de topo e sessão", () => {
  it("sem sessão mostra a ligação Entrar", () => {
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar" })).toHaveAttribute("href", "/login");
  });

  it("Sair limpa a sessão", async () => {
    saveSession(SESSION);
    renderAt("/");

    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));
    await userEvent.click(screen.getByRole("button", { name: "Sair" }));

    expect(readSession()).toBeNull();
    expect(screen.getByRole("link", { name: "Entrar" })).toBeInTheDocument();
  });

  it("uma sessão expirada leva a /login com a mensagem de sessão terminada", async () => {
    saveSession({ ...SESSION, expiresAt: "2000-01-01T00:00:00Z" });
    renderAt("/");

    expect(await screen.findByRole("status")).toHaveTextContent("A sua sessão terminou. Entre novamente.");
    expect(screen.getByLabelText("Código pessoal")).toBeInTheDocument();
    expect(sessionStorage.length).toBe(0);
  });
});
