import { render, screen, waitFor, within } from "@testing-library/react";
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
      "B-30De cargaBateria 90 %Reservar agoraReservar para mais tarde",
      "B-17ElétricaBateria 25 %Reservar agoraReservar para mais tarde",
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
  describe("destino", () => {
    const ROUTE = {
      origin: HUB,
      destination: "praia-da-ribeira",
      known: true,
      consumptionPp: 14.1,
      requiredBatteryPercentage: 30,
    };
    const UNKNOWN = {
      origin: HUB,
      destination: "sao-bras",
      known: false,
      consumptionPp: null,
      requiredBatteryPercentage: null,
    };

    function withDestination(route: object, eligible: object[] = [B30]) {
      return answering((url) => {
        if (url.includes("/percurso")) {
          return Response.json(route);
        }
        return Response.json(url.includes("destino=") ? eligible : [B30, B17]);
      });
    }

    it("oferece Sem destino por omissão e os outros hubs, sem o hub atual", async () => {
      answering(() => Response.json([B30]));
      renderSearch();
      await screen.findByText("B-30");

      const select = screen.getByLabelText("Destino");
      expect(select).toHaveValue("");
      expect(
        within(select)
          .getAllByRole("option")
          .map((option) => option.textContent),
      ).toEqual(["Sem destino", "Praia da Ribeira", "São Brás"]);
    });

    it("oferece como destino os hubs e, a seguir, os pontos de interesse da rede com «(sem hub)»", async () => {
      answering((url) =>
        url === "/api/locations"
          ? Response.json([
              { code: HUB, name: "Hotel Alvina Mar", kind: "HUB" },
              { code: "miradouro", name: "Miradouro", kind: "POINT_OF_INTEREST" },
              { code: "porto-velho", name: "Porto Velho", kind: "HUB" },
            ])
          : Response.json([B30]),
      );
      renderSearch();

      const select = screen.getByLabelText("Destino");
      await within(select).findByRole("option", { name: "Miradouro (sem hub)" });
      expect(
        within(select)
          .getAllByRole("option")
          .map((option) => option.textContent),
      ).toEqual(["Sem destino", "Porto Velho", "Miradouro (sem hub)"]);
    });

    it("se a rede não carregar, oferece só os hubs conhecidos e nenhum ponto de interesse", async () => {
      answering((url) =>
        url === "/api/locations"
          ? new Response(JSON.stringify({ status: 500 }), { status: 500 })
          : Response.json([B30]),
      );
      renderSearch();
      await screen.findByText("B-30");

      const options = within(screen.getByLabelText("Destino"))
        .getAllByRole("option")
        .map((option) => option.textContent);
      expect(options).toEqual(["Sem destino", "Praia da Ribeira", "São Brás"]);
    });

    it("sem destino não pede o percurso nem envia destino", async () => {
      const fetchMock = answering(() => Response.json([B30]));
      renderSearch();
      await screen.findByText("B-30");

      expect(fetchMock).not.toHaveBeenCalledWith(expect.stringContaining("/percurso"), expect.anything());
      expect(fetchMock).not.toHaveBeenCalledWith(expect.stringContaining("destino"), expect.anything());
    });

    it("ao escolher um destino pede o percurso e as bicicletas com o código do destino", async () => {
      const fetchMock = withDestination(ROUTE);
      renderSearch();
      await screen.findByText("B-17");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      await screen.findByText("Até Praia da Ribeira gasta 14,1 pp; precisa de pelo menos 30 % de carga.");
      expect(fetchMock).toHaveBeenCalledWith(
        `/api/hubs/${HUB}/percurso?destino=praia-da-ribeira`,
        expect.anything(),
      );
      expect(fetchMock).toHaveBeenCalledWith(
        `/api/hubs/${HUB}/vehicles?destino=praia-da-ribeira`,
        expect.anything(),
      );
    });

    it("mostra o aviso do percurso anunciado como estado, com o consumo e a carga mínima", async () => {
      withDestination(ROUTE);
      renderSearch();
      await screen.findByText("B-17");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      const notice = await screen.findByText(
        "Até Praia da Ribeira gasta 14,1 pp; precisa de pelo menos 30 % de carga.",
      );
      expect(notice).toHaveAttribute("role", "status");
      expect(screen.queryByText(/praia-da-ribeira/)).not.toBeInTheDocument();
    });

    it("mostra só as bicicletas que a API devolve para o destino", async () => {
      withDestination(ROUTE, [B30]);
      renderSearch();
      await screen.findByText("B-17");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      await screen.findByText(/Até Praia da Ribeira/);
      await waitFor(() => expect(screen.queryByText("B-17")).not.toBeInTheDocument());
      expect(screen.getByText("B-30")).toBeInTheDocument();
    });

    it("sem percurso conhecido avisa e mostra a lista vazia sem a mensagem genérica", async () => {
      withDestination(UNKNOWN, []);
      renderSearch();
      await screen.findByText("B-17");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "São Brás");

      const notice = await screen.findByText("Não há percurso conhecido até este destino.");
      expect(notice).toHaveAttribute("role", "status");
      expect(screen.queryByText("B-17")).not.toBeInTheDocument();
      expect(screen.queryByText("Não há bicicletas disponíveis neste hub.")).not.toBeInTheDocument();
    });

    it("com percurso conhecido e nenhuma bicicleta com carga explica porque a lista está vazia", async () => {
      withDestination(ROUTE, []);
      renderSearch();
      await screen.findByText("B-17");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      expect(await screen.findByText(/Até Praia da Ribeira/)).toBeInTheDocument();
      expect(
        screen.getByText("Nenhuma bicicleta tem carga suficiente para este destino."),
      ).toBeInTheDocument();
      expect(screen.queryByText("Não há bicicletas disponíveis neste hub.")).not.toBeInTheDocument();
    });

    it("voltar a Sem destino remove o aviso e volta a pedir sem destino", async () => {
      const fetchMock = withDestination(ROUTE);
      renderSearch();
      await screen.findByText("B-17");
      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");
      await screen.findByText(/Até Praia da Ribeira/);

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Sem destino");

      expect(await screen.findByText("B-17")).toBeInTheDocument();
      expect(screen.queryByText(/Até Praia da Ribeira/)).not.toBeInTheDocument();
      expect(fetchMock).toHaveBeenLastCalledWith(`/api/hubs/${HUB}/vehicles`, expect.anything());
    });

    it("combina o tipo e o destino no mesmo pedido", async () => {
      const fetchMock = withDestination(ROUTE);
      renderSearch();
      await screen.findByText("B-17");
      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");
      await screen.findByText(/Até Praia da Ribeira/);

      await userEvent.selectOptions(screen.getByLabelText("Tipo de bicicleta"), "CARGO");

      await waitFor(() => {
        const urls = fetchMock.mock.calls.map(([url]) => String(url));
        const last = urls.filter((url) => url.includes("/vehicles")).at(-1) ?? "";
        const params = new URLSearchParams(last.split("?")[1]);
        expect(params.get("type")).toBe("CARGO");
        expect(params.get("destino")).toBe("praia-da-ribeira");
      });
    });

    it("mostra o erro em português quando o percurso falha", async () => {
      answering((url) =>
        url.includes("/percurso")
          ? new Response(JSON.stringify({ status: 500 }), { status: 500 })
          : Response.json([B30]),
      );
      renderSearch();
      await screen.findByText("B-30");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Não foi possível carregar as bicicletas. Tente novamente dentro de momentos.",
      );
    });

    it("mostra o erro em português quando a pesquisa com destino falha", async () => {
      answering((url) =>
        url.includes("destino=") && !url.includes("/percurso")
          ? new Response(JSON.stringify({ status: 500 }), { status: 500 })
          : url.includes("/percurso")
            ? Response.json(ROUTE)
            : Response.json([B30]),
      );
      renderSearch();
      await screen.findByText("B-30");

      await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Não foi possível carregar as bicicletas. Tente novamente dentro de momentos.",
      );
    });

    describe("ponto de interesse sem hub (US-E7-02, BR4)", () => {
      const MIRADOURO = "miradouro-costa-norte";
      const ROUND_TRIP = {
        origin: HUB,
        destination: MIRADOURO,
        known: true,
        consumptionPp: 43.2,
        requiredBatteryPercentage: 59,
      };
      const B59 = { id: "v59", code: "B-59", type: "E_BIKE", batteryPercentage: 59 };

      function withNetwork(route: object, eligible: object[]) {
        return answering((url) => {
          if (url === "/api/locations") {
            return Response.json([
              { code: HUB, name: "Hotel Alvina Mar", kind: "HUB" },
              { code: "praia-da-ribeira", name: "Praia da Ribeira", kind: "HUB" },
              { code: MIRADOURO, name: "Miradouro da Costa Norte", kind: "POINT_OF_INTEREST" },
            ]);
          }
          if (url.includes("/percurso")) {
            return Response.json(route);
          }
          return Response.json(url.includes("destino=") ? eligible : [B30, B17]);
        });
      }

      async function chooseMiradouro() {
        renderSearch();
        await screen.findByText("B-17");
        const select = screen.getByLabelText("Destino");
        await within(select).findByRole("option", { name: "Miradouro da Costa Norte (sem hub)" });
        await userEvent.selectOptions(select, "Miradouro da Costa Norte (sem hub)");
      }

      it("pede o percurso e as bicicletas com o código do ponto de interesse", async () => {
        const fetchMock = withNetwork(ROUND_TRIP, [B59]);

        await chooseMiradouro();

        await screen.findByText(/Até Miradouro da Costa Norte e volta/);
        expect(fetchMock).toHaveBeenCalledWith(
          `/api/hubs/${HUB}/percurso?destino=${MIRADOURO}`,
          expect.anything(),
        );
        expect(fetchMock).toHaveBeenCalledWith(
          `/api/hubs/${HUB}/vehicles?destino=${MIRADOURO}`,
          expect.anything(),
        );
      });

      it("diz que a carga é de ida e volta, com o consumo e a carga mínima, anunciado como estado", async () => {
        withNetwork(ROUND_TRIP, [B59]);

        await chooseMiradouro();

        const notice = await screen.findByText(
          "Até Miradouro da Costa Norte e volta gasta 43,2 pp; precisa de pelo menos 59 % de carga. O destino não tem hub, por isso a carga inclui o regresso.",
        );
        expect(notice).toHaveAttribute("role", "status");
        expect(screen.getByText("B-59")).toBeInTheDocument();
        expect(screen.queryByText("B-17")).not.toBeInTheDocument();
      });

      it("sem bicicleta com carga para ir e voltar explica porque a lista está vazia", async () => {
        withNetwork(ROUND_TRIP, []);

        await chooseMiradouro();

        expect(await screen.findByText(/Até Miradouro da Costa Norte e volta/)).toBeInTheDocument();
        expect(
          screen.getByText("Nenhuma bicicleta tem carga suficiente para este destino."),
        ).toBeInTheDocument();
      });

      it("um hub como destino continua a contar só a ida", async () => {
        withNetwork(ROUTE, [B30]);
        renderSearch();
        await screen.findByText("B-17");

        await userEvent.selectOptions(screen.getByLabelText("Destino"), "Praia da Ribeira");

        expect(
          await screen.findByText("Até Praia da Ribeira gasta 14,1 pp; precisa de pelo menos 30 % de carga."),
        ).toBeInTheDocument();
        expect(screen.queryByText(/e volta/)).not.toBeInTheDocument();
      });
    });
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
    expect(await screen.findByRole("button", { name: "Reservar agora a B-30" })).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Reservar agora a B-17" }));

    const [path, state] = (screen.getByTestId("loc").textContent ?? "").split("|");
    expect(path).toBe(`/hubs/${HUB}/bicicletas/v17/reservar`);
    expect(JSON.parse(state)).toEqual({ vehicle: B17, hubName: "Hotel Alvina Mar" });
  });
});
