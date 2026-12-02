import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "./App";

function renderAt(path: string) {
  return render(
    <MemoryRouter initialEntries={[path]}>
      <App />
    </MemoryRouter>,
  );
}

function stubHealth(response: Promise<Response>) {
  vi.stubGlobal(
    "fetch",
    vi.fn((path: string) =>
      path === "/api/guests/me/stay"
        ? Promise.resolve(Response.json({ me: { id: "g", adult: false }, occupants: [] }))
        : response,
    ),
  );
}

const SESSION = { token: "t", guestId: "g", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" };

beforeEach(() => sessionStorage.setItem("marazul.session", JSON.stringify(SESSION)));
afterEach(() => sessionStorage.clear());

describe("App", () => {
  it("mostra a página inicial e a API disponível", async () => {
    stubHealth(Promise.resolve(Response.json({ status: "UP" })));

    renderAt("/");

    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("chegam ao seu destino");
    expect(await screen.findByText("API disponível")).toBeInTheDocument();
  });

  it("mostra a API indisponível quando o estado não é UP", async () => {
    stubHealth(Promise.resolve(Response.json({ status: "DOWN" })));

    renderAt("/");

    expect(await screen.findByText("API indisponível")).toBeInTheDocument();
  });

  it("mostra a API indisponível quando o pedido falha", async () => {
    stubHealth(Promise.reject(new Error("rede em baixo")));

    renderAt("/");

    expect(await screen.findByText("API indisponível")).toBeInTheDocument();
  });

  it("mostra a página não encontrada para rotas desconhecidas", () => {
    stubHealth(new Promise(() => {}));

    renderAt("/nao-existe");

    expect(screen.getByRole("heading", { name: "Página não encontrada" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Voltar ao início" })).toHaveAttribute("href", "/");
  });

  it("mostra a secção A minha estadia com sessão de adulto", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn((path: string) =>
        Promise.resolve(
          path === "/api/guests/me/stay"
            ? Response.json({ me: { id: "g", adult: true }, occupants: [] })
            : Response.json({ status: "UP" }),
        ),
      ),
    );

    renderAt("/");

    expect(await screen.findByRole("heading", { name: "A minha estadia" })).toBeInTheDocument();
  });

  it("sem sessão a página inicial redireciona para /login", () => {
    sessionStorage.clear();
    stubHealth(new Promise(() => {}));

    renderAt("/");

    expect(screen.getByRole("heading", { name: "Entrar" })).toBeInTheDocument();
  });
});
