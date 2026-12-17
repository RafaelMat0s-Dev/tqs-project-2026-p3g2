import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { SOFIA } from "../test/fakeApi";
import { CSRF_URL } from "../test/mockApi";

const RESULT = {
  created: 2,
  updated: 1,
  occupantsRemoved: 3,
  codes: [
    { externalRef: "MAR-1", ref: "marta", name: "Marta", code: "K7QM-3XPA" },
    { externalRef: "MAR-1", ref: "rui", name: "Rui", code: "AAAA-BBBB" },
  ],
};

type Reply = () => Response | Promise<Response>;

function stubApi(...replies: Reply[]) {
  let next = 0;
  const fetchMock = vi.fn(async (url: string) => {
    if (url === CSRF_URL) {
      return Response.json({ headerName: "X-XSRF-TOKEN", token: "tok" });
    }
    if (url === "/api/auth/session") {
      return Response.json(SOFIA);
    }
    const reply = replies[Math.min(next, replies.length - 1)];
    next += 1;
    return reply();
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

function apiCalls(fetchMock: ReturnType<typeof stubApi>): [string, RequestInit][] {
  return (fetchMock.mock.calls as unknown as [string, RequestInit][]).filter(
    ([url]) => url !== CSRF_URL && url !== "/api/auth/session",
  );
}

function renderPage() {
  render(
    <MemoryRouter initialEntries={["/admin/estadias"]}>
      <App />
    </MemoryRouter>,
  );
}

function jsonFile(text = '{"stays":[]}') {
  return new File([text], "estadias.json", { type: "application/json" });
}

async function submit(file: File | null = jsonFile()) {
  const input = await screen.findByLabelText("Ficheiro de estadias (JSON)");
  if (file !== null) {
    await userEvent.upload(input, file);
  }
  await userEvent.click(screen.getByRole("button", { name: "Importar" }));
}

function problem(status: number, body: object) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

describe("AdminStaysPage", () => {
  it("não tem ligação na barra de topo", () => {
    renderPage();
    expect(screen.queryByRole("link", { name: /estadias/i })).not.toBeInTheDocument();
  });

  it("importa com o token CSRF, mostra o resumo e a tabela de códigos", async () => {
    const fetchMock = stubApi(() => Response.json(RESULT));
    renderPage();

    await submit();

    expect(
      await screen.findByText(/2 estadias criadas, 1 atualizadas, 3 ocupantes removidos/),
    ).toBeInTheDocument();
    expect(screen.getByText("Guarde estes códigos agora: não voltam a aparecer.")).toBeInTheDocument();
    expect(screen.getByText("K7QM-3XPA")).toBeInTheDocument();
    const stayCalls = apiCalls(fetchMock).filter(([url]) => url === "/api/stays");
    expect(stayCalls).toHaveLength(1);
    const [path, init] = stayCalls[0] ?? ["", {}];
    expect(path).toBe("/api/stays");
    expect(new Headers(init.headers).get("X-XSRF-TOKEN")).toBe("tok");
    expect(new Headers(init.headers).has("X-Admin-Key")).toBe(false);
    expect(init.body).toBe('{"stays":[]}');
  });

  it("não mostra a tabela quando não há códigos novos", async () => {
    stubApi(() => Response.json({ ...RESULT, codes: [] }));
    renderPage();
    await submit();
    expect(await screen.findByText(/estadias criadas/)).toBeInTheDocument();
    expect(screen.queryByRole("table")).not.toBeInTheDocument();
  });

  it("lista os erros 422", async () => {
    const errors = [
      { index: 1, externalRef: "MAR-2", field: "checkOut", message: "Check-out antes do check-in" },
      { index: 0, externalRef: null, field: null, message: "Estadia sem ocupantes" },
    ];
    stubApi(() => problem(422, { errors }));
    renderPage();

    await submit();

    expect(await screen.findByText("Importação recusada. Nada foi gravado.")).toBeInTheDocument();
    expect(
      screen.getByText("Estadia n.º 2 · MAR-2 · checkOut: Check-out antes do check-in"),
    ).toBeInTheDocument();
    expect(screen.getByText("Estadia n.º 1 · Estadia sem ocupantes")).toBeInTheDocument();
  });

  it("lista o erro 400 sem posição", async () => {
    const errors = [{ index: null, externalRef: null, field: null, message: "JSON malformado" }];
    stubApi(() => problem(400, { errors }));
    renderPage();
    await submit();
    expect(await screen.findByText("Pedido inválido.")).toBeInTheDocument();
    expect(screen.getByText("JSON malformado")).toBeInTheDocument();
  });

  it("400 sem lista mostra só a mensagem", async () => {
    stubApi(() => problem(400, {}));
    renderPage();
    await submit();
    expect(await screen.findByText("Pedido inválido.")).toBeInTheDocument();
    expect(within(screen.getByRole("main")).queryByRole("listitem")).not.toBeInTheDocument();
  });

  it("401 pede para entrar como administrador", async () => {
    stubApi(() => problem(401, { title: "Não autenticado" }));
    renderPage();
    await submit();
    expect(await screen.findByText("Entre como administrador para importar estadias.")).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("Entre como administrador");
  });

  it("403 pede o papel de administrador", async () => {
    stubApi(() => problem(403, { title: "Proibido" }));
    renderPage();
    await submit();
    expect(
      await screen.findByText("Precisa do papel de administrador para importar estadias."),
    ).toBeInTheDocument();
  });

  it("409 mostra o conflito", async () => {
    stubApi(() => problem(409, {}));
    renderPage();
    await submit();
    expect(await screen.findByText("Conflito com outra importação. Tente novamente.")).toBeInTheDocument();
  });

  it("erro de rede mostra mensagem genérica", async () => {
    stubApi(() => Promise.reject(new Error("rede")));
    renderPage();
    await submit();
    expect(await screen.findByText(/Não foi possível importar/)).toBeInTheDocument();
  });

  it("recusa JSON inválido sem chamar a API", async () => {
    const fetchMock = stubApi(() => Response.json(RESULT));
    renderPage();
    await submit(jsonFile("{não é json"));
    expect(await screen.findByText("O ficheiro não é um JSON válido.")).toBeInTheDocument();
    expect(apiCalls(fetchMock).some(([url]) => url === "/api/stays")).toBe(false);
  });

  it("pede um ficheiro quando não há nenhum", async () => {
    const fetchMock = stubApi(() => Response.json(RESULT));
    renderPage();
    await submit(null);
    expect(await screen.findByText("Escolha um ficheiro JSON.")).toBeInTheDocument();
    expect(apiCalls(fetchMock).some(([url]) => url === "/api/stays")).toBe(false);
  });

  it("desativa o botão durante o pedido", async () => {
    stubApi(() => new Promise<Response>(() => undefined));
    renderPage();
    await submit();
    expect(await screen.findByRole("button", { name: "A importar…" })).toBeDisabled();
  });

  it("copia um código, copia todos e imprime", async () => {
    stubApi(() => Response.json(RESULT));
    const user = userEvent.setup();
    const writeText = vi.spyOn(navigator.clipboard, "writeText").mockResolvedValue();
    const print = vi.fn();
    vi.stubGlobal("print", print);
    renderPage();
    await submit();
    await screen.findByText("K7QM-3XPA");

    await user.click(screen.getByRole("button", { name: "Copiar código de Marta" }));
    expect(writeText).toHaveBeenCalledWith("K7QM-3XPA");
    expect(await screen.findByText("Código copiado.")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Copiar todos" }));
    expect(writeText).toHaveBeenLastCalledWith("MAR-1\tMarta\tK7QM-3XPA\nMAR-1\tRui\tAAAA-BBBB");
    expect(await screen.findByText("Todos os códigos copiado.")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: "Imprimir" }));
    expect(print).toHaveBeenCalled();
  });

  it("avisa quando a cópia falha", async () => {
    stubApi(() => Response.json(RESULT));
    const user = userEvent.setup();
    vi.spyOn(navigator.clipboard, "writeText").mockRejectedValue(new Error("negado"));
    renderPage();
    await submit();
    await user.click(await screen.findByRole("button", { name: "Copiar código de Rui" }));
    expect(await screen.findByText("Não foi possível copiar. Copie manualmente.")).toBeInTheDocument();
  });
});
