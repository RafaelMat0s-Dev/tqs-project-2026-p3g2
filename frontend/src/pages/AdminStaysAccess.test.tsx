import { screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { clearSession, saveSession } from "../auth/session";
import { fakeApi, HELENA, NIDIA, renderAt, RUI, SOFIA } from "../test/fakeApi";

beforeEach(() => sessionStorage.clear());
afterEach(() => {
  clearSession();
  vi.unstubAllGlobals();
});

describe("/admin/estadias: acesso por papel", () => {
  it("a administradora vê a importação", async () => {
    fakeApi({}, SOFIA);
    renderAt("/admin/estadias");

    expect(await screen.findByRole("heading", { level: 1, name: "Importar estadias" })).toBeInTheDocument();
  });

  it.each([
    ["coordenador", RUI],
    ["técnico", NIDIA],
    ["gestora de clientes", HELENA],
  ])("o/a %s vê «Sem acesso» e nenhum formulário de importação", async (_role, account) => {
    fakeApi({}, account);
    renderAt("/admin/estadias");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(screen.queryByLabelText("Ficheiro de estadias (JSON)")).not.toBeInTheDocument();
  });

  it("um hóspede autenticado é enviado para a entrada da equipa", async () => {
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    fakeApi({}, null);
    renderAt("/admin/estadias");

    expect(await screen.findByRole("heading", { level: 1, name: "Entrar" })).toBeInTheDocument();
    expect(screen.queryByLabelText("Ficheiro de estadias (JSON)")).not.toBeInTheDocument();
  });

  it("um utilizador anónimo é enviado para a entrada da equipa", async () => {
    fakeApi({}, null);
    renderAt("/admin/estadias");

    expect(await screen.findByRole("heading", { level: 1, name: "Entrar" })).toBeInTheDocument();
  });
});
