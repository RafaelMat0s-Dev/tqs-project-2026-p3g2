import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, useLocation } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { searchHubVehicles } from "../api/vehicles";
import { clearSession, saveSession } from "../auth/session";

const HUB = "hotel-alvina-mar";
const B17 = { id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 25 };
const B30 = { id: "v30", code: "B-30", type: "CARGO", batteryPercentage: 90 };

function renderSearch() {
  render(
    <MemoryRouter initialEntries={[`/hubs/${HUB}/bicicletas`]}>
      <App />
    </MemoryRouter>,
  );
}

function answering(handler: (url: string) => Response) {
  const fetchMock = vi.fn().mockImplementation(async (url: string) => handler(url));
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

beforeEach(() => {
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => vi.unstubAllGlobals());

describe("SearchPage", () => {
  it("mostra o nome do hub e não o código", async () => {
    answering(() => Response.json([B30]));
    renderSearch();

    expect(await screen.findByText("Hotel Alvina Mar")).toBeInTheDocument();
    expect(screen.queryByText(HUB)).not.toBeInTheDocument();
  });

  it("mostra as bicicletas do hub pela ordem da API, com o código, o tipo e a bateria", async () => {
    const fetchMock = answering(() => Response.json([B30, B17]));
    renderSearch();

    const items = within(await screen.findByRole("list", { name: "Bicicletas disponíveis" })).getAllByRole(
      "listitem",
    );
    expect(items.map((item) => item.textContent)).toEqual([
      "B-30De cargaBateria 90 %ReservarReservar para mais tarde",
      "B-17ElétricaBateria 25 %ReservarReservar para mais tarde",
    ]);
    expect(fetchMock).toHaveBeenCalledWith(`/api/hubs/${HUB}/vehicles`, expect.anything());
  });

  it("cada bicicleta tem a ligação Reservar para mais tarde para a sua página", async () => {
    answering(() => Response.json([B30, B17]));
    renderSearch();

    const links = await screen.findAllByRole("link", { name: "Reservar para mais tarde" });
    expect(links.map((link) => link.getAttribute("href"))).toEqual([
      `/hubs/${HUB}/bicicletas/v30/reservar-mais-tarde`,
      `/hubs/${HUB}/bicicletas/v17/reservar-mais-tarde`,
    ]);
  });

  it("filtra pelo tipo escolhido e volta a mostrar todos", async () => {
    const fetchMock = answering((url) => Response.json(url.endsWith("?type=CARGO") ? [B30] : [B30, B17]));
    renderSearch();
    await screen.findByText("B-17");

    await userEvent.selectOptions(screen.getByLabelText("Tipo de bicicleta"), "CARGO");

    expect(await screen.findByText("B-30")).toBeInTheDocument();
    expect(screen.queryByText("B-17")).not.toBeInTheDocument();
    expect(fetchMock).toHaveBeenLastCalledWith(`/api/hubs/${HUB}/vehicles?type=CARGO`, expect.anything());

    await userEvent.selectOptions(screen.getByLabelText("Tipo de bicicleta"), "Todos os tipos");

    expect(await screen.findByText("B-17")).toBeInTheDocument();
    expect(fetchMock).toHaveBeenLastCalledWith(`/api/hubs/${HUB}/vehicles`, expect.anything());
  });

  it("oferece no filtro só os tipos que existem no hub, sem repetições", async () => {
    answering(() => Response.json([B30, B17, { ...B17, id: "v18", code: "B-18" }]));
    renderSearch();
    await screen.findByText("B-18");

    const options = within(screen.getByLabelText("Tipo de bicicleta")).getAllByRole("option");
    expect(options.map((option) => option.textContent)).toEqual(["Todos os tipos", "De carga", "Elétrica"]);
  });

  it("diz quando não há bicicletas disponíveis no hub", async () => {
    answering(() => Response.json([]));
    renderSearch();

    expect(await screen.findByRole("status")).toHaveTextContent("Não há bicicletas disponíveis neste hub.");
  });

  it("envia o token da sessão do hóspede no pedido", async () => {
    const fetchMock = answering(() => Response.json([B17]));
    renderSearch();
    await screen.findByText("B-17");

    const headers = fetchMock.mock.calls[0][1].headers as Headers;
    expect(headers.get("Authorization")).toBe("Bearer t1");
  });

  it("sem sessão leva à página de entrada em vez de pesquisar", async () => {
    clearSession();
    const fetchMock = answering(() => Response.json([B17]));
    renderSearch();

    expect(await screen.findByRole("heading", { level: 1, name: "Entrar" })).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalledWith(expect.stringContaining("/vehicles"), expect.anything());
  });

  it("mostra um erro quando a pesquisa falha", async () => {
    answering(() => new Response(JSON.stringify({ status: 500 }), { status: 500 }));
    renderSearch();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar as bicicletas. Tente novamente dentro de momentos.",
    );
  });

  it("codifica o hub e o tipo no endereço do pedido", async () => {
    const fetchMock = answering(() => Response.json([]));

    await searchHubVehicles("são brás", "E BIKE");

    expect(fetchMock).toHaveBeenCalledWith(
      "/api/hubs/s%C3%A3o%20br%C3%A1s/vehicles?type=E+BIKE",
      expect.anything(),
    );
  });
});

describe("SearchPage: reservar (SCRUM-28)", () => {
  function LocationProbe() {
    const location = useLocation();
    return <output data-testid="loc">{`${location.pathname}|${JSON.stringify(location.state)}`}</output>;
  }

  it("mostra um botão Reservar por bicicleta e navega para a confirmação com a bicicleta no estado", async () => {
    answering(() => Response.json([B30, B17]));
    render(
      <MemoryRouter initialEntries={[`/hubs/${HUB}/bicicletas`]}>
        <App />
        <LocationProbe />
      </MemoryRouter>,
    );
    expect(await screen.findByRole("button", { name: "Reservar a B-30" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Reservar a B-17" }));

    const [path, state] = (screen.getByTestId("loc").textContent ?? "").split("|");
    expect(path).toBe(`/hubs/${HUB}/bicicletas/v17/reservar`);
    expect(JSON.parse(state)).toEqual({ vehicle: B17, hubName: "Hotel Alvina Mar" });
  });
});
