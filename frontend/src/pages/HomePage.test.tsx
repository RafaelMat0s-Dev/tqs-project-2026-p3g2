import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes, useParams } from "react-router";
import { describe, expect, it } from "vitest";
import { isStaffAccount } from "../api/staff";
import { fakeApi, renderAt } from "../test/fakeApi";
import { HomePage } from "./HomePage";

function ChosenHub() {
  const { hubId } = useParams();
  return <p>Hub escolhido: {hubId}</p>;
}

describe("HomePage", () => {
  it("o hóspede escolhe o hub e segue para as bicicletas desse hub", async () => {
    fakeApi({});
    render(
      <MemoryRouter initialEntries={["/"]}>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/hubs/:hubId/bicicletas" element={<ChosenHub />} />
        </Routes>
      </MemoryRouter>,
    );

    await userEvent.selectOptions(screen.getByLabelText("Onde está?"), "São Brás");
    await userEvent.click(screen.getByRole("button", { name: "Ver bicicletas" }));

    expect(await screen.findByText("Hub escolhido: sao-bras")).toBeInTheDocument();
  });

  it("a equipa tem a entrada de staff na página inicial e no cabeçalho", async () => {
    fakeApi({});
    sessionStorage.setItem(
      "marazul.session",
      JSON.stringify({
        token: "guest-token",
        guestId: "guest-id",
        name: "Marta",
        expiresAt: "2999-01-01T00:00:00Z",
      }),
    );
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
