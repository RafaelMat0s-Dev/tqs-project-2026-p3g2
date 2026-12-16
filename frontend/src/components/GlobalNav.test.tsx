import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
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

  it("com sessão de hóspede mostra o nome e Sair limpa a sessão", async () => {
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    fakeApi({});
    renderAt("/");
    const banner = screen.getByRole("banner");

    expect(within(banner).getByText("Olá, Marta")).toBeInTheDocument();
    expect(within(banner).getByRole("link", { name: "O meu histórico" })).toHaveAttribute(
      "href",
      "/historico",
    );
    expect(within(banner).getByRole("link", { name: "O meu histórico" })).toHaveAttribute(
      "href",
      "/historico",
    );
    await userEvent.click(within(banner).getByRole("button", { name: "Sair" }));

    expect(within(banner).getByRole("link", { name: "Entrar" })).toBeInTheDocument();
    expect(within(banner).queryByText("Olá, Marta")).not.toBeInTheDocument();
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

describe("GlobalNav com a sessão do hóspede", () => {
  it("mostra As minhas reservas quando o hóspede entrou", () => {
    sessionStorage.clear();
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    fakeApi({});
    renderAt("/");

    expect(
      within(screen.getByRole("banner")).getByRole("link", { name: "As minhas reservas" }),
    ).toHaveAttribute("href", "/reservas");
    sessionStorage.clear();
  });

  it("não mostra As minhas reservas sem sessão de hóspede", () => {
    sessionStorage.clear();
    fakeApi({});
    renderAt("/");

    expect(screen.queryByRole("link", { name: "As minhas reservas" })).not.toBeInTheDocument();
  });
});
