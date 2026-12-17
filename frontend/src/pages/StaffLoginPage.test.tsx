import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { callTo, CONTRACT_V1, fakeApi, problem, renderAt, SOFIA } from "../test/fakeApi";

async function signInAs(email: string, password: string) {
  await userEvent.type(await screen.findByLabelText("Email profissional"), email);
  await userEvent.type(screen.getByLabelText("Palavra-passe"), password);
  await userEvent.click(screen.getByRole("button", { name: "Entrar" }));
}

describe("StaffLoginPage", () => {
  it("entra, mostra o painel e o utilizador no cabeçalho", async () => {
    const fetchMock = fakeApi({ "POST /api/auth/login": () => Response.json(SOFIA) });
    renderAt("/entrar");

    await signInAs("sofia@marazul.test", "uma-palavra-passe-segura");

    expect(await screen.findByRole("heading", { level: 1, name: "Olá, Sofia" })).toBeInTheDocument();
    const header = screen.getByRole("complementary", { name: "Área da equipa" });
    expect(within(header).getByText("Sofia Andrade")).toBeInTheDocument();
    expect(within(header).getByText("Administradora")).toBeInTheDocument();
    expect(within(header).getByRole("button", { name: "Sair" })).toBeInTheDocument();
    const login = callTo(fetchMock, "POST", "/api/auth/login");
    expect(JSON.parse(login?.body as string)).toEqual({
      email: "sofia@marazul.test",
      password: "uma-palavra-passe-segura",
    });
    expect(new Headers(login?.headers).get("X-XSRF-TOKEN")).toBe("csrf-token");
  });

  it("depois de entrar pede um token CSRF novo antes do pedido seguinte que altera dados", async () => {
    const fetchMock = fakeApi({
      "POST /api/auth/login": () => Response.json(SOFIA),
      "GET /api/auth/staff": () => Response.json([SOFIA]),
      "POST /api/auth/staff": () =>
        Response.json({ ...SOFIA, id: "n9", email: "nidia@marazul.test" }, { status: 201 }),
    });
    renderAt("/entrar");
    await signInAs("sofia@marazul.test", "uma-palavra-passe-segura");
    await screen.findByRole("heading", { level: 1, name: "Olá, Sofia" });

    await userEvent.click(
      within(screen.getByRole("list", { name: "Atalhos" })).getByRole("link", { name: "Contas de staff" }),
    );
    await userEvent.type(await screen.findByLabelText("Nome"), "Nídia");
    await userEvent.type(screen.getByLabelText("Email"), "nidia@marazul.test");
    await userEvent.type(screen.getByLabelText("Palavra-passe inicial"), "uma-palavra-passe-segura");
    await userEvent.click(screen.getByRole("button", { name: "Criar conta" }));
    await screen.findByRole("status");

    const calls = fetchMock.mock.calls.map(
      ([url, init]) => `${(init as RequestInit | undefined)?.method ?? "GET"} ${url}`,
    );
    const login = calls.indexOf("POST /api/auth/login");
    const create = calls.indexOf("POST /api/auth/staff");
    expect(calls.slice(login + 1, create)).toContain("GET /api/auth/csrf");
  });

  it.each([
    [401, "Email ou palavra-passe errados, ou a conta está desativada."],
    [400, "Indique um email válido e a palavra-passe."],
    [500, "Não foi possível entrar. Tente novamente dentro de momentos."],
  ])("mostra a mensagem certa quando o login dá %i", async (status, message) => {
    fakeApi({ "POST /api/auth/login": () => problem(status) });
    renderAt("/entrar");

    await signInAs("sofia@marazul.test", "errada");

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByRole("button", { name: "Entrar" })).toBeEnabled();
  });

  it("quem já tem sessão vai direto ao painel", async () => {
    fakeApi({}, SOFIA);
    renderAt("/entrar");

    expect(await screen.findByRole("heading", { level: 1, name: "Olá, Sofia" })).toBeInTheDocument();
  });

  it("o hóspede tem a ligação para entrar com o código do check-in", async () => {
    fakeApi({});
    renderAt("/entrar");

    expect(await screen.findByRole("link", { name: "Entre com o código do check-in" })).toHaveAttribute(
      "href",
      "/login",
    );
    expect(screen.queryByText(/chega em breve/)).not.toBeInTheDocument();
  });

  it("sem sessão, o painel leva ao login e depois volta à página pedida", async () => {
    fakeApi({
      "POST /api/auth/login": () => Response.json(SOFIA),
      "GET /api/contract": () => Response.json(CONTRACT_V1),
    });
    renderAt("/painel/contrato");

    expect(await screen.findByRole("heading", { level: 1, name: "Entrar" })).toBeInTheDocument();
    await signInAs("sofia@marazul.test", "uma-palavra-passe-segura");

    expect(await screen.findByRole("heading", { level: 1, name: "Contrato em vigor" })).toBeInTheDocument();
  });

  it("sair termina a sessão no servidor e volta ao início", async () => {
    const fetchMock = fakeApi({ "POST /api/auth/logout": () => new Response(null, { status: 204 }) }, SOFIA);
    renderAt("/painel");

    await userEvent.click(await screen.findByRole("button", { name: "Sair" }));

    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/entrar");
    expect(screen.getByRole("heading", { level: 1 })).toHaveTextContent("Pedale sem pensar na bateria.");
    expect(callTo(fetchMock, "POST", "/api/auth/logout")).toBeDefined();
  });

  it("mesmo que o servidor falhe ao sair, a sessão local termina", async () => {
    fakeApi({ "POST /api/auth/logout": () => problem(500) }, SOFIA);
    renderAt("/painel");

    await userEvent.click(await screen.findByRole("button", { name: "Sair" }));

    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/entrar");
  });
});
