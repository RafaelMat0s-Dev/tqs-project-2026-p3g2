import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it } from "vitest";
import { saveSession } from "../auth/session";
import { fakeApi, renderAt, SOFIA } from "../test/fakeApi";

describe("GlobalNav", () => {
  it("o Entrar tem a forma dos outros botões da barra", () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar" })).toHaveClass(
      "button",
      "button-small",
      "button-quiet",
    );
  });

  it("sem sessão, o Entrar do hóspede leva ao login com código", async () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar" })).toHaveAttribute("href", "/login");
    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/entrar");
  });

  it("com sessão de staff não mostra o Entrar do hóspede, só a Área reservada", async () => {
    fakeApi({}, SOFIA);
    renderAt("/");

    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/painel");
    expect(screen.queryByRole("link", { name: "Entrar" })).not.toBeInTheDocument();
  });

  it("o botão Menu mantém o aria-expanded coerente com a lista aberta", async () => {
    fakeApi({});
    renderAt("/");
    const menu = screen.getByRole("button", { name: "Menu" });
    const list = document.getElementById("globalnav-links");

    expect(menu).toHaveAttribute("aria-controls", "globalnav-links");
    expect(menu).toHaveAttribute("aria-expanded", "false");
    expect(list).not.toHaveClass("open");

    await userEvent.click(menu);

    const close = screen.getByRole("button", { name: "Fechar" });
    expect(close).toHaveAttribute("aria-expanded", "true");
    expect(list).toHaveClass("open");

    await userEvent.click(close);

    expect(screen.getByRole("button", { name: "Menu" })).toHaveAttribute("aria-expanded", "false");
    expect(list).not.toHaveClass("open");
  });

  it("a navegação Principal é percorrida por teclado e fecha o menu ao escolher uma secção", async () => {
    fakeApi({});
    renderAt("/");
    const nav = screen.getByRole("navigation", { name: "Principal" });
    await userEvent.click(screen.getByRole("button", { name: "Menu" }));

    const links = within(nav).getAllByRole("link");
    expect(links.map((link) => link.textContent)).toEqual([
      "Autonomia",
      "Como funciona",
      "Hubs",
      "Para hotéis",
    ]);
    links[0].focus();
    await userEvent.tab();
    expect(links[1]).toHaveFocus();
    await userEvent.keyboard("{Enter}");

    expect(screen.getByRole("button", { name: "Menu" })).toHaveAttribute("aria-expanded", "false");
  });

  it("sem sessão mostra Entrar e Área reservada que leva à entrada da equipa", async () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar" })).toHaveAttribute("href", "/login");
    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/entrar");
  });

  it("no painel, a barra local mostra a pessoa e o papel e Sair volta à página inicial", async () => {
    fakeApi({ "POST /api/auth/logout": () => new Response(null, { status: 204 }) }, SOFIA);
    renderAt("/painel");

    const side = await screen.findByRole("complementary", { name: "Área da equipa" });
    expect(within(side).getByText("Administradora")).toBeInTheDocument();
    await userEvent.click(within(side).getByRole("button", { name: "Sair" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeInTheDocument();
  });
});

function signInAsGuest(name = "Marta") {
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name, expiresAt: "2999-01-01T00:00:00Z" });
}

const banner = () => within(screen.getByRole("banner"));

describe("GlobalNav com a sessão do hóspede", () => {
  afterEach(() => sessionStorage.clear());

  it("o menu da conta começa fechado e mostra só o primeiro nome", () => {
    signInAsGuest("Maria Francisca");
    fakeApi({});
    renderAt("/");

    const account = screen.getByRole("button", { name: "Conta de Maria" });
    expect(account).toHaveAttribute("aria-expanded", "false");
    expect(account).toHaveAttribute("aria-controls", "globalnav-conta");
    expect(banner().queryByRole("link", { name: "As minhas reservas" })).not.toBeInTheDocument();
    expect(banner().queryByRole("button", { name: "Sair" })).not.toBeInTheDocument();
  });

  it("abrir o menu da conta mostra as reservas, o histórico e Sair", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");

    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));

    expect(screen.getByRole("button", { name: "Conta de Marta" })).toHaveAttribute("aria-expanded", "true");
    expect(banner().getByRole("link", { name: "As minhas reservas" })).toHaveAttribute("href", "/reservas");
    expect(banner().getByRole("link", { name: "O meu histórico" })).toHaveAttribute("href", "/historico");
    expect(banner().getByRole("button", { name: "Sair" })).toBeInTheDocument();
  });

  it("Esc fecha o menu da conta e devolve o foco ao botão", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");
    const account = screen.getByRole("button", { name: "Conta de Marta" });
    await userEvent.click(account);
    banner().getByRole("link", { name: "As minhas reservas" }).focus();

    await userEvent.keyboard("{Escape}");

    expect(account).toHaveAttribute("aria-expanded", "false");
    expect(account).toHaveFocus();
    expect(banner().queryByRole("link", { name: "As minhas reservas" })).not.toBeInTheDocument();
  });

  it("um clique fora fecha o menu da conta", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");
    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));

    await userEvent.click(screen.getByRole("heading", { level: 1 }));

    expect(screen.getByRole("button", { name: "Conta de Marta" })).toHaveAttribute("aria-expanded", "false");
  });

  it("escolher uma ligação fecha o menu da conta", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");
    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));

    await userEvent.click(banner().getByRole("link", { name: "O meu histórico" }));

    expect(await screen.findByRole("heading", { level: 1, name: "O meu histórico" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Conta de Marta" })).toHaveAttribute("aria-expanded", "false");
  });

  it("Esc fecha o Menu das secções e devolve o foco ao botão", async () => {
    fakeApi({});
    renderAt("/");
    const menu = screen.getByRole("button", { name: "Menu" });
    await userEvent.click(menu);
    within(screen.getByRole("navigation", { name: "Principal" }))
      .getByRole("link", { name: "Autonomia" })
      .focus();

    await userEvent.keyboard("{Escape}");

    expect(menu).toHaveAttribute("aria-expanded", "false");
    expect(menu).toHaveFocus();
  });

  it("abrir o menu da conta fecha o Menu das secções e vice-versa", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");
    const list = document.getElementById("globalnav-links");

    await userEvent.click(screen.getByRole("button", { name: "Menu" }));
    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));
    expect(list).not.toHaveClass("open");

    await userEvent.click(screen.getByRole("button", { name: "Menu" }));
    expect(list).toHaveClass("open");
    expect(screen.getByRole("button", { name: "Conta de Marta" })).toHaveAttribute("aria-expanded", "false");
  });

  it("Sair no menu da conta limpa a sessão e volta a mostrar o Entrar", async () => {
    signInAsGuest();
    fakeApi({});
    renderAt("/");
    await userEvent.click(screen.getByRole("button", { name: "Conta de Marta" }));

    await userEvent.click(banner().getByRole("button", { name: "Sair" }));

    expect(screen.getByRole("link", { name: "Entrar" })).toHaveAttribute("href", "/login");
    expect(screen.queryByRole("button", { name: "Conta de Marta" })).not.toBeInTheDocument();
  });

  it("não mostra o menu da conta sem sessão de hóspede", () => {
    sessionStorage.clear();
    fakeApi({});
    renderAt("/");

    expect(screen.queryByRole("button", { name: /^Conta de/ })).not.toBeInTheDocument();
  });
});
