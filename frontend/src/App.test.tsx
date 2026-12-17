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
    vi.fn((path: string) => {
      if (path === "/api/guests/me/stay") {
        return Promise.resolve(Response.json({ me: { id: "g", adult: false }, occupants: [] }));
      }
      return path === "/api/locations" ? Promise.resolve(Response.json([])) : response;
    }),
  );
}

const SESSION = { token: "t", guestId: "g", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" };

beforeEach(() => sessionStorage.setItem("marazul.session", JSON.stringify(SESSION)));
afterEach(() => sessionStorage.clear());

describe("App", () => {
  it("mostra a página inicial e o serviço operacional", async () => {
    sessionStorage.clear();
    stubHealth(Promise.resolve(Response.json({ status: "UP" })));

    renderAt("/");

    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("Pedale sem pensar na bateria.");
    expect(await screen.findByText("Serviço operacional")).toBeInTheDocument();
  });

  it("mostra o serviço indisponível quando o estado não é UP", async () => {
    sessionStorage.clear();
    stubHealth(Promise.resolve(Response.json({ status: "DOWN" })));

    renderAt("/");

    expect(await screen.findByText("Serviço indisponível")).toBeInTheDocument();
  });

  it("mostra o serviço indisponível quando o pedido falha", async () => {
    sessionStorage.clear();
    stubHealth(Promise.reject(new Error("rede em baixo")));

    renderAt("/");

    expect(await screen.findByText("Serviço indisponível")).toBeInTheDocument();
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

  it("sem sessão a página inicial é pública e oferece a entrada do hóspede", () => {
    sessionStorage.clear();
    stubHealth(new Promise(() => {}));

    renderAt("/");

    expect(
      screen.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Entrar" })).toHaveAttribute("href", "/login");
  });
});
