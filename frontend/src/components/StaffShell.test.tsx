import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { pagesFor, rolesOf } from "../session/staffPages";
import { fakeApi, HELENA, NIDIA, renderAt, RUI, SOFIA } from "../test/fakeApi";

async function sidebar() {
  return within(await screen.findByRole("navigation", { name: "Navegação da equipa" }));
}

describe("StaffShell", () => {
  it.each([
    [SOFIA, ["Contas de staff", "Importar estadias", "Regras de uso"], ["Frota", "Os meus bilhetes"]],
    [RUI, ["Frota", "Viagens em curso", "Bilhetes de manutenção"], ["Contas de staff", "Regras de uso"]],
    [NIDIA, ["Frota", "Os meus bilhetes"], ["Viagens em curso", "Contrato"]],
    [HELENA, ["Contrato", "Regras de uso", "Indicadores"], ["Frota", "Contas de staff"]],
  ])("a navegação de %s só tem as páginas permitidas ao papel", async (account, present, absent) => {
    fakeApi({}, account);
    renderAt("/painel");

    const nav = await sidebar();
    for (const label of present) {
      expect(nav.getByRole("link", { name: label })).toBeInTheDocument();
    }
    for (const label of absent) {
      expect(nav.queryByRole("link", { name: label })).not.toBeInTheDocument();
    }
  });

  it("marca a página ativa", async () => {
    fakeApi({}, RUI);
    renderAt("/painel/viagens");

    expect((await sidebar()).getByRole("link", { name: "Viagens em curso" })).toHaveAttribute(
      "aria-current",
      "page",
    );
  });

  it("o menu móvel abre, fecha com Escape e devolve o foco ao botão", async () => {
    fakeApi({}, SOFIA);
    renderAt("/painel");

    await sidebar();
    const toggle = screen.getByRole("button", { name: "Menu" });
    await userEvent.click(toggle);
    expect(screen.getByRole("button", { name: "Fechar menu" })).toHaveAttribute("aria-expanded", "true");
    await userEvent.keyboard("{Escape}");

    expect(screen.getByRole("button", { name: "Menu" })).toHaveAttribute("aria-expanded", "false");
    expect(screen.getByRole("button", { name: "Menu" })).toHaveFocus();
  });

  it("um papel sem acesso a uma página vê Sem acesso dentro da área da equipa", async () => {
    fakeApi({}, NIDIA);
    renderAt("/painel/contas");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(screen.getByRole("complementary", { name: "Área da equipa" })).toBeInTheDocument();
  });

  it("deriva as rotas dos mesmos papéis que o menu", () => {
    expect(rolesOf("/painel/contas")).toEqual(["ADMINISTRATOR"]);
    expect(rolesOf("/desconhecida")).toBeUndefined();
    expect(pagesFor("CLIENT_MANAGER").map((page) => page.path)).not.toContain("/painel/frota");
  });
});
