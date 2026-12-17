import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { isStaffAccount } from "../api/staff";
import { saveSession } from "../auth/session";
import { fakeApi, problem, renderAt, SOFIA } from "../test/fakeApi";

describe("LandingPage", () => {
  it("apresenta o serviço e as secções do negócio", () => {
    fakeApi({});
    renderAt("/");

    expect(
      screen.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeInTheDocument();
    expect(
      within(screen.getByRole("main"))
        .getAllByRole("heading", { level: 2 })
        .map((heading) => heading.textContent),
    ).toEqual([
      "Só vê as bicicletas que lá chegam. E que voltam.",
      "Da receção ao regresso, em quatro passos.",
      "Escolha onde está.",
      "Paga o que usou. Linha a linha.",
      "Uma operação que se vê.",
      "Entre na sua área.",
    ]);
    expect(
      within(screen.getByRole("list", { name: "O MarAzul em números" })).getAllByRole("listitem"),
    ).toHaveLength(3);
  });

  it("enquanto verifica o serviço diz Serviço a verificar e depois Serviço operacional", async () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("status")).toHaveTextContent("Serviço a verificar");
    expect(await screen.findByText("Serviço operacional")).toHaveAttribute("role", "status");
  });

  it("com a API a falhar o estado do serviço diz Serviço indisponível", async () => {
    fakeApi({ "GET /actuator/health": () => problem(503) });
    renderAt("/");

    expect(await screen.findByText("Serviço indisponível")).toHaveAttribute("role", "status");
  });

  it("com a API a responder DOWN o estado do serviço diz Serviço indisponível", async () => {
    fakeApi({ "GET /actuator/health": () => Response.json({ status: "DOWN" }) });
    renderAt("/");

    expect(await screen.findByText("Serviço indisponível")).toBeInTheDocument();
  });

  it("o hóspede escolhe o hub e vê as bicicletas desse hub", async () => {
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    fakeApi({ "GET /api/hubs/sao-bras/vehicles": () => Response.json([]) });
    renderAt("/");

    await userEvent.selectOptions(screen.getByLabelText("Onde está?"), "São Brás");
    await userEvent.click(screen.getByRole("button", { name: "Ver bicicletas" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Bicicletas disponíveis" }),
    ).toBeInTheDocument();
    expect(screen.getByText("São Brás", { selector: "strong" })).toBeInTheDocument();
  });

  it.each([
    ["Hotel Alvina Mar", "/hubs/hotel-alvina-mar/bicicletas"],
    ["Praia da Ribeira", "/hubs/praia-da-ribeira/bicicletas"],
    ["São Brás", "/hubs/sao-bras/bicicletas"],
  ])("o cartão do hub %s abre a pesquisa desse hub", (name, href) => {
    fakeApi({});
    renderAt("/");

    const hubs = screen.getByRole("list", { name: "Hubs do Grupo Costa Alvina" });
    expect(within(hubs).getByRole("link", { name })).toHaveAttribute("href", href);
  });

  it("sem sessão, a área reservada leva à entrada da equipa", async () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar na área da equipa" })).toHaveAttribute("href", "/entrar");
    expect(await screen.findByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/entrar");
  });

  it("com sessão de staff, a área reservada abre o painel", async () => {
    fakeApi({}, SOFIA);
    renderAt("/");

    expect(await screen.findByRole("link", { name: "Abrir o painel" })).toHaveAttribute("href", "/painel");
    expect(screen.getByRole("link", { name: "Área reservada" })).toHaveAttribute("href", "/painel");
  });

  it("o menu abre e fecha as ligações das secções", async () => {
    fakeApi({});
    renderAt("/");
    const menu = screen.getByRole("button", { name: "Menu" });

    expect(menu).toHaveAttribute("aria-expanded", "false");
    await userEvent.click(menu);
    expect(screen.getByRole("button", { name: "Fechar" })).toHaveAttribute("aria-expanded", "true");

    const nav = screen.getByRole("navigation", { name: "Principal" });
    await userEvent.click(within(nav).getByRole("link", { name: "Hubs" }));
    expect(screen.getByRole("button", { name: "Menu" })).toHaveAttribute("aria-expanded", "false");
  });

  it("a hiperligação de uma secção leva a essa secção da página inicial", () => {
    fakeApi({});
    renderAt("/#hubs");

    const nav = screen.getByRole("navigation", { name: "Principal" });
    expect(within(nav).getByRole("link", { name: "Como funciona" })).toHaveAttribute(
      "href",
      "/#como-funciona",
    );
    expect(
      screen.getByRole("heading", { level: 2, name: "Escolha onde está." }).closest("section"),
    ).toHaveAttribute("id", "hubs");
  });

  it.each([
    [null],
    [[]],
    [{ id: "x", email: "a@b", displayName: "A", role: "GUEST" }],
    [{ email: "a@b", displayName: "A", role: "ADMINISTRATOR" }],
  ])("não trata como sessão de staff uma resposta inválida (%j)", (value) => {
    expect(isStaffAccount(value)).toBe(false);
  });
});
