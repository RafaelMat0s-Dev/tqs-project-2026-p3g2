import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it } from "vitest";
import { clearSession, saveSession } from "../auth/session";
import { fakeApi, problem, renderAt } from "../test/fakeApi";

const NETWORK = [
  { code: "hotel-alvina-mar", name: "Hotel Alvina Mar", kind: "HUB" },
  { code: "hotel-alvina-serra", name: "Hotel Alvina Serra", kind: "HUB" },
  { code: "miradouro-costa-norte", name: "Miradouro da Costa Norte", kind: "POINT_OF_INTEREST" },
];

const DEFAULT_NAMES = ["Hotel Alvina Mar", "Praia da Ribeira", "São Brás"];

function hubOptions(): (string | null)[] {
  return within(screen.getByLabelText("Onde está?"))
    .getAllByRole("option")
    .map((option) => option.textContent);
}

describe("hubs da rede", () => {
  afterEach(() => clearSession());

  it("mostra os hubs devolvidos pela API e deixa de fora os pontos de interesse", async () => {
    fakeApi({ "GET /api/locations": () => Response.json(NETWORK) });
    renderAt("/");

    expect(await screen.findByRole("option", { name: "Hotel Alvina Serra" })).toBeInTheDocument();
    expect(hubOptions()).toEqual(["Hotel Alvina Mar", "Hotel Alvina Serra"]);
  });

  it("procura as bicicletas no hub escolhido da lista da API", async () => {
    saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    const api = fakeApi({ "GET /api/locations": () => Response.json(NETWORK) });
    renderAt("/");
    await screen.findByRole("option", { name: "Hotel Alvina Serra" });

    await userEvent.selectOptions(screen.getByLabelText("Onde está?"), "hotel-alvina-serra");
    await userEvent.click(screen.getByRole("button", { name: "Ver bicicletas" }));

    expect(await screen.findByText("Hotel Alvina Serra", { selector: "strong" })).toBeInTheDocument();
    expect(api).toHaveBeenCalledWith("/api/locations", expect.anything());
  });

  it.each([
    ["sem sessão a API responde 401", () => problem(401)],
    ["a rede ainda não tem hubs", () => Response.json([])],
  ])("mantém a lista predefinida quando %s", async (_case, reply) => {
    const api = fakeApi({ "GET /api/locations": reply });
    renderAt("/");

    await expect.poll(() => api.mock.calls.some(([url]) => url === "/api/locations")).toBe(true);
    expect(hubOptions()).toEqual(DEFAULT_NAMES);
  });
});
