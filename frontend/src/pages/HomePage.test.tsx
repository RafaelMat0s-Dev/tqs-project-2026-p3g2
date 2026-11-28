import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { isStaffAccount } from "../api/staff";
import { fakeApi, renderAt } from "../test/fakeApi";

describe("HomePage", () => {
  it("o hóspede escolhe o hub e vê as bicicletas desse hub", async () => {
    fakeApi({ "GET /api/hubs/sao-bras/vehicles": () => Response.json([]) });
    renderAt("/");

    await userEvent.selectOptions(screen.getByLabelText("Onde está?"), "São Brás");
    await userEvent.click(screen.getByRole("button", { name: "Ver bicicletas" }));

    expect(
      await screen.findByRole("heading", { level: 1, name: "Bicicletas disponíveis" }),
    ).toBeInTheDocument();
    expect(screen.getByText("São Brás")).toBeInTheDocument();
  });

  it("a equipa tem a entrada de staff na página inicial e no cabeçalho", async () => {
    fakeApi({});
    renderAt("/");

    expect(screen.getByRole("link", { name: "Entrar como staff" })).toHaveAttribute("href", "/entrar");
    expect(await screen.findByRole("link", { name: "Entrar (staff)" })).toHaveAttribute("href", "/entrar");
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
