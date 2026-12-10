import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { callTo, CONTRACT_V1, fakeApi, NIDIA, problem, renderAt, RUI } from "../test/fakeApi";

function vehicle(code: string, baseHubCode: string, status = "AVAILABLE", type = "E_BIKE") {
  return { id: code, code, type, baseHubCode, status, batteryPercentage: 80, lastReadingAt: null };
}

const FLEET = [
  vehicle("B-117", "praia-da-ribeira"),
  vehicle("B-17", "hotel-alvina-mar"),
  vehicle("B-04", "sao-bras", "IN_USE", "CARGO"),
  vehicle("B-09", "hotel-alvina-mar", "MAINTENANCE"),
  vehicle("B-12", "hotel-alvina-mar", "RETIRED"),
];

function withStatus(code: string, status: string) {
  return FLEET.map((v) => (v.code === code ? { ...v, status } : v));
}

function ticket(code: string, overrides: object = {}) {
  return {
    id: `t-${code}`,
    vehicleCode: code,
    severity: "NORMAL",
    description: "Travão traseiro não segura",
    openedAt: "2026-12-09T19:00:00Z",
    deadline: "2026-12-10T11:00:00Z",
    state: "OPEN",
    overdue: false,
    ...overrides,
  };
}

const TECHNICIANS = [
  { id: "u-bruno", name: "Bruno Matos" },
  { id: "u-nidia", name: "Nídia Tavares" },
];

function serve(
  tickets: object[] = [],
  extra: Record<string, (init: RequestInit) => Response | Promise<Response>> = {},
) {
  const fetchMock = fakeApi(
    {
      "GET /api/tickets": () => Response.json(tickets),
      "GET /api/vehicles": () => Response.json(FLEET),
      "GET /api/contract": () => Response.json(CONTRACT_V1),
      "GET /api/tickets/technicians": () => Response.json(TECHNICIANS),
      ...extra,
    },
    RUI,
  );
  renderAt("/painel/bilhetes");
  return fetchMock;
}

function picker() {
  return screen.getByRole("combobox", { name: "Bicicleta" });
}

async function ready() {
  await screen.findByRole("combobox", { name: "Bicicleta" });
}

async function openList() {
  await userEvent.click(picker());
  return screen.queryAllByRole("option").map((option) => option.textContent);
}

async function search(text: string) {
  await userEvent.type(picker(), text);
  return screen.queryAllByRole("option").map((option) => option.textContent);
}

async function choose(text: string, code: string) {
  await userEvent.type(picker(), text);
  await userEvent.click(screen.getByRole("option", { name: new RegExp(`^${code} ·`) }));
}

async function ticketCard() {
  return within(await screen.findByRole("list", { name: "Bilhetes abertos" })).getByRole("listitem");
}

async function fillRest(severity: RegExp, description: string) {
  await userEvent.click(screen.getByRole("radio", { name: severity }));
  await userEvent.type(screen.getByRole("textbox", { name: "Descrição da avaria" }), description);
  await userEvent.click(screen.getByRole("button", { name: "Abrir bilhete" }));
}

describe("TicketsPage", () => {
  it("mostra o título da página do coordenador", async () => {
    serve();

    expect(
      await screen.findByRole("heading", { level: 1, name: "Bilhetes de manutenção" }),
    ).toBeInTheDocument();
  });

  it("só o coordenador entra na página", async () => {
    fakeApi({}, NIDIA);
    renderAt("/painel/bilhetes");

    expect(await screen.findByRole("alert")).toHaveTextContent("O seu perfil não tem acesso a esta página.");
  });

  describe("lista de bilhetes abertos", () => {
    it("mostra os bilhetes pela ordem do prazo, com a bicicleta, a severidade e as horas de Lisboa", async () => {
      serve([
        ticket("B-04", {
          severity: "CRITICAL",
          deadline: "2026-12-09T12:00:00Z",
          openedAt: "2026-12-09T08:00:00Z",
        }),
        ticket("B-09"),
      ]);

      const list = await screen.findByRole("list", { name: "Bilhetes abertos" });
      const items = within(list).getAllByRole("listitem");
      expect(items).toHaveLength(2);
      expect(items[0]).toHaveTextContent("B-04");
      expect(items[0]).toHaveTextContent("Crítica");
      expect(items[0]).toHaveTextContent("Prazo: 09/12 às 12:00");
      expect(items[0]).toHaveTextContent("Aberto: 09/12 às 08:00");
      expect(items[1]).toHaveTextContent("B-09");
      expect(items[1]).toHaveTextContent("Normal");
      expect(items[1]).toHaveTextContent("Travão traseiro não segura");
      expect(screen.getByRole("heading", { name: "Bilhetes abertos (2), por prazo" })).toBeInTheDocument();
    });

    it("mostra o hub, o tipo e o estado da bicicleta de cada bilhete", async () => {
      serve([ticket("B-09")]);

      const item = await ticketCard();
      await waitFor(() => expect(item).toHaveTextContent("Hotel Alvina Mar · Elétrica · Em manutenção"));
      expect(item).not.toHaveTextContent("quando a viagem terminar");
    });

    it("avisa no bilhete que a bicicleta em uso só entra em manutenção quando a viagem terminar", async () => {
      serve([ticket("B-04")]);

      const item = await ticketCard();
      await waitFor(() => expect(item).toHaveTextContent("São Brás · De carga · Em uso"));
      expect(item).toHaveTextContent("Entra em manutenção quando a viagem terminar.");
    });

    it("marca com texto o bilhete fora do prazo e não marca os outros", async () => {
      serve([ticket("B-04", { overdue: true }), ticket("B-09")]);

      const items = within(await screen.findByRole("list", { name: "Bilhetes abertos" })).getAllByRole(
        "listitem",
      );
      expect(within(items[0]).getByText("Fora do prazo")).toBeInTheDocument();
      expect(within(items[1]).queryByText("Fora do prazo")).not.toBeInTheDocument();
    });

    it("diz quando não há bilhetes abertos", async () => {
      serve([]);

      expect(await screen.findByText("Não há bilhetes abertos.")).toBeInTheDocument();
    });

    it("avisa quando a lista não carrega", async () => {
      serve([], { "GET /api/tickets": () => problem(500) });

      expect(await screen.findByText("Não foi possível carregar os bilhetes.")).toHaveAttribute(
        "role",
        "alert",
      );
    });
  });

  it("quando as bicicletas não carregam, avisa e deixa tentar de novo", async () => {
    let attempts = 0;
    serve([], {
      "GET /api/vehicles": () => (++attempts === 1 ? problem(500) : Response.json(FLEET)),
    });

    expect(await screen.findByText("Não foi possível carregar as bicicletas e o contrato.")).toHaveAttribute(
      "role",
      "alert",
    );
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByRole("combobox", { name: "Bicicleta" })).toBeInTheDocument();
  });

  describe("escolha da bicicleta", () => {
    it("lista as bicicletas por código, sem as abatidas nem as que já estão em manutenção", async () => {
      serve();
      await ready();

      expect(await openList()).toEqual([
        "B-04 · São Brás · De carga · Em uso",
        "B-17 · Hotel Alvina Mar · Elétrica · Disponível",
        "B-117 · Praia da Ribeira · Elétrica · Disponível",
      ]);
    });

    it("não mostra as bicicletas que já têm um bilhete aberto", async () => {
      serve([ticket("B-04")]);
      await ticketCard();
      await ready();

      expect(await openList()).not.toContain("B-04 · São Brás · De carga · Em uso");
    });

    it("a pesquisa pelos números do código encurta a lista", async () => {
      serve();
      await ready();

      expect(await search("17")).toEqual([
        "B-17 · Hotel Alvina Mar · Elétrica · Disponível",
        "B-117 · Praia da Ribeira · Elétrica · Disponível",
      ]);
      expect(screen.getByText("2 bicicletas encontradas")).toBeInTheDocument();
    });

    it("a pesquisa pelo nome do hub ignora maiúsculas e acentos", async () => {
      serve();
      await ready();

      expect(await search("SAO BRAS")).toEqual(["B-04 · São Brás · De carga · Em uso"]);
    });

    it("pesquisar não escolhe a bicicleta: sem a escolher na lista, o bilhete não é aberto", async () => {
      const fetchMock = serve();
      await ready();

      await search("B-17");
      await fillRest(/Normal/, "Pneu furado");

      expect(await screen.findByText("Escolha uma bicicleta da lista.")).toBeInTheDocument();
      expect(picker()).toHaveAttribute("aria-invalid", "true");
      expect(picker()).toHaveFocus();
      expect(callTo(fetchMock, "POST", "/api/tickets")).toBeUndefined();
    });
  });

  describe("formulário", () => {
    it("mostra o prazo de cada severidade com as horas do contrato", async () => {
      serve();

      expect(
        await screen.findByRole("radio", { name: "Crítica — prazo de 4 h de operação" }),
      ).not.toBeChecked();
      expect(screen.getByRole("radio", { name: "Normal — prazo de 24 h de operação" })).not.toBeChecked();
      expect(screen.getByRole("radio", { name: "Planeada — prazo de 72 h de operação" })).not.toBeChecked();
    });

    it("conta os caracteres da descrição até 500", async () => {
      serve();
      const description = await screen.findByRole("textbox", { name: "Descrição da avaria" });

      await userEvent.type(description, "Pneu furado");

      expect(screen.getByText("11 de 500 caracteres")).toBeInTheDocument();
      expect(description).toHaveAttribute("maxLength", "500");
    });

    it("pede a severidade e a descrição antes de enviar", async () => {
      const fetchMock = serve();
      await ready();

      await choose("17", "B-17");
      await userEvent.click(screen.getByRole("button", { name: "Abrir bilhete" }));

      expect(await screen.findByText("Escolha a severidade.")).toBeInTheDocument();
      expect(screen.getByText("Descreva a avaria.")).toBeInTheDocument();
      expect(screen.getByRole("textbox", { name: "Descrição da avaria" })).toHaveAttribute(
        "aria-invalid",
        "true",
      );
      expect(screen.getByRole("radio", { name: /Crítica/ })).toHaveFocus();
      expect(callTo(fetchMock, "POST", "/api/tickets")).toBeUndefined();
    });

    it("abre o bilhete, confirma o prazo e atualiza a lista e as bicicletas", async () => {
      let opened = false;
      const fetchMock = serve([], {
        "POST /api/tickets": () => {
          opened = true;
          return Response.json(ticket("B-17", { severity: "CRITICAL", deadline: "2026-12-10T11:00:00Z" }), {
            status: 201,
          });
        },
        "GET /api/tickets": () => Response.json(opened ? [ticket("B-17", { severity: "CRITICAL" })] : []),
        "GET /api/vehicles": () => Response.json(opened ? withStatus("B-17", "MAINTENANCE") : FLEET),
      });
      await ready();

      await choose("17", "B-17");
      await fillRest(/Crítica/, "  Pneu furado  ");

      const done = await screen.findByText(/Bilhete aberto para a B-17/);
      expect(done).toHaveTextContent(
        "Bilhete aberto para a B-17. A bicicleta saiu de serviço. Prazo: 10/12 às 11:00.",
      );
      expect(done).toHaveAttribute("role", "status");
      await waitFor(() => expect(done).toHaveFocus());
      expect(JSON.parse(callTo(fetchMock, "POST", "/api/tickets")?.body as string)).toEqual({
        vehicleCode: "B-17",
        severity: "CRITICAL",
        description: "Pneu furado",
      });
      const list = await screen.findByRole("list", { name: "Bilhetes abertos" });
      expect(within(list).getAllByRole("listitem")).toHaveLength(1);
      expect(picker()).toHaveValue("");
      expect(screen.getByRole("textbox", { name: "Descrição da avaria" })).toHaveValue("");
      await waitFor(async () =>
        expect(await openList()).not.toContain("B-17 · Hotel Alvina Mar · Elétrica · Disponível"),
      );
    });

    it("a mensagem usa o estado atual da bicicleta, mesmo que tenha sido desbloqueada depois de a página abrir", async () => {
      let opened = false;
      serve([], {
        "POST /api/tickets": () => {
          opened = true;
          return Response.json(ticket("B-17", { deadline: "2026-12-10T11:00:00Z" }), { status: 201 });
        },
        "GET /api/vehicles": () => Response.json(opened ? withStatus("B-17", "IN_USE") : FLEET),
      });
      await ready();

      await choose("17", "B-17");
      await fillRest(/Normal/, "Luz fundida");

      expect(await screen.findByText(/Bilhete aberto para a B-17/)).toHaveTextContent(
        "Bilhete aberto para a B-17. A bicicleta entra em manutenção quando a viagem terminar. Prazo: 10/12 às 11:00.",
      );
    });

    it("se não conseguir confirmar o estado da bicicleta, confirma só o bilhete e o prazo", async () => {
      let opened = false;
      let fleetCalls = 0;
      serve([], {
        "POST /api/tickets": () => {
          opened = true;
          return Response.json(ticket("B-17", { deadline: "2026-12-10T11:00:00Z" }), { status: 201 });
        },
        "GET /api/vehicles": () => {
          fleetCalls++;
          return opened ? problem(500) : Response.json(FLEET);
        },
      });
      await ready();

      await choose("17", "B-17");
      await fillRest(/Normal/, "Luz fundida");

      await waitFor(() => expect(fleetCalls).toBe(3));
      expect(await screen.findByText(/Bilhete aberto para a B-17/)).toHaveTextContent(
        /^Bilhete aberto para a B-17\. Prazo: 10\/12 às 11:00\.$/,
      );
      expect(picker()).toBeInTheDocument();
    });

    it("se a bicicleta mudar de estado no mesmo instante, diz isso e atualiza a lista", async () => {
      let attempts = 0;
      const fetchMock = serve([], {
        "POST /api/tickets": () =>
          Response.json(
            { status: 409, rule: "VEHICLE_STATE_CHANGED" },
            { status: 409, headers: { "Content-Type": "application/problem+json" } },
          ),
        "GET /api/vehicles": () => {
          attempts++;
          return Response.json(FLEET);
        },
      });
      await ready();

      await choose("17", "B-17");
      await fillRest(/Normal/, "Pneu furado");

      expect(
        await screen.findByText(
          "A bicicleta mudou de estado entretanto. A lista foi atualizada; tente de novo.",
        ),
      ).toHaveAttribute("role", "alert");
      await waitFor(() => expect(attempts).toBeGreaterThan(1));
      expect(callTo(fetchMock, "POST", "/api/tickets")).toBeDefined();
    });

    it.each([
      [409, "Esta bicicleta já tem um bilhete aberto."],
      [422, "Esta bicicleta foi abatida e não pode receber bilhetes."],
      [404, "Bicicleta não encontrada."],
      [500, "Não foi possível abrir o bilhete. Tente novamente dentro de momentos."],
    ])("a resposta %i mostra «%s»", async (status, message) => {
      serve([], { "POST /api/tickets": () => problem(status) });
      await ready();

      await choose("17", "B-17");
      await fillRest(/Normal/, "Pneu furado");

      const alert = await screen.findByText(message);
      expect(alert).toHaveAttribute("role", "alert");
      await waitFor(() => expect(alert).toHaveFocus());
    });
  });

  describe("atribuição a um técnico", () => {
    const NIDIA_ASSIGNEE = { id: "u-nidia", name: "Nídia Tavares" };

    async function techSelect() {
      return screen.findByRole("combobox", { name: "Técnico" });
    }

    it("mostra o técnico atual com «Reatribuir» e sem seletor; sem técnico mostra o seletor", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE }), ticket("B-04")]);

      const cards = within(await screen.findByRole("list", { name: "Bilhetes abertos" })).getAllByRole(
        "listitem",
      );

      expect(within(cards[0]).getByText("Técnico: Nídia Tavares")).toBeInTheDocument();
      expect(within(cards[0]).getByRole("button", { name: "Reatribuir" })).toBeInTheDocument();
      expect(within(cards[0]).queryByRole("combobox", { name: "Técnico" })).not.toBeInTheDocument();
      expect(within(cards[1]).getByText("Técnico: Sem técnico")).toBeInTheDocument();
      expect(within(cards[1]).getByRole("combobox", { name: "Técnico" })).toHaveValue("");
      expect(within(cards[1]).getByRole("button", { name: "Atribuir" })).toBeInTheDocument();
    });

    it("«Reatribuir» abre o seletor no técnico atual e com foco", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })]);

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));

      const select = screen.getByRole("combobox", { name: "Técnico" });
      expect(select).toHaveValue("u-nidia");
      expect(select).toHaveFocus();
      expect(screen.getByRole("button", { name: "Atribuir" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Cancelar" })).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: "Reatribuir" })).not.toBeInTheDocument();
    });

    it("«Cancelar» fecha o seletor sem pedido e devolve o foco a «Reatribuir»", async () => {
      const fetchMock = serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })]);

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Cancelar" }));

      expect(screen.queryByRole("combobox", { name: "Técnico" })).not.toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Reatribuir" })).toHaveFocus();
      expect(callTo(fetchMock, "PUT", "/api/tickets/t-B-17/assignee")).toBeUndefined();
    });

    it("depois de atribuir fecha o seletor e mostra a mensagem com foco", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": () =>
          Response.json(ticket("B-17", { assignee: { id: "u-bruno", name: "Bruno Matos" } })),
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.selectOptions(screen.getByRole("combobox", { name: "Técnico" }), "u-bruno");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      const message = await screen.findByText("Bilhete da B-17 atribuído a Bruno Matos.");
      await waitFor(() => expect(message).toHaveFocus());
      expect(screen.queryByRole("combobox", { name: "Técnico" })).not.toBeInTheDocument();
      expect(screen.getByRole("button", { name: "Reatribuir" })).toBeInTheDocument();
    });

    it("reatribuir ao mesmo técnico envia o pedido e mostra o sucesso", async () => {
      const fetchMock = serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": () => Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE })),
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.")).toBeInTheDocument();
      expect(JSON.parse(String(callTo(fetchMock, "PUT", "/api/tickets/t-B-17/assignee")?.body))).toEqual({
        technicianId: "u-nidia",
      });
    });

    it("com 422 num bilhete atribuído o seletor continua aberto", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": () =>
          new Response(JSON.stringify({ status: 422, rule: "ASSIGNEE_NOT_TECHNICIAN" }), {
            status: 422,
            headers: { "Content-Type": "application/problem+json" },
          }),
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(
        await screen.findByText("Esta conta já não é de um técnico ativo. A lista foi atualizada."),
      ).toHaveAttribute("role", "alert");
      expect(await screen.findByRole("combobox", { name: "Técnico" })).toBeInTheDocument();
    });

    it("depois de um 422, «Cancelar» limpa o alerta", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": () =>
          new Response(JSON.stringify({ status: 422, rule: "ASSIGNEE_NOT_TECHNICIAN" }), {
            status: 422,
            headers: { "Content-Type": "application/problem+json" },
          }),
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));
      await screen.findByText("Esta conta já não é de um técnico ativo. A lista foi atualizada.");
      await userEvent.click(await screen.findByRole("button", { name: "Cancelar" }));

      expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    });

    it("depois de um sucesso, «Reatribuir» limpa a mensagem", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": () => Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE })),
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));
      await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.");
      await userEvent.click(screen.getByRole("button", { name: "Reatribuir" }));

      expect(screen.queryByText("Bilhete da B-17 atribuído a Nídia Tavares.")).not.toBeInTheDocument();
    });

    it("«Cancelar» fica desativado enquanto o pedido está a decorrer", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "PUT /api/tickets/t-B-17/assignee": async () => {
          await new Promise((resolve) => setTimeout(resolve, 100));
          return Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE }));
        },
      });

      await userEvent.click(await screen.findByRole("button", { name: "Reatribuir" }));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(screen.getByRole("button", { name: "Cancelar" })).toBeDisabled();
      await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.");
    });

    it("logo a seguir a atribuir mostra o técnico, sem «Sem técnico» enquanto a lista recarrega", async () => {
      let putDone = false;
      let getsAfterPut = 0;
      serve([], {
        "GET /api/tickets": async () => {
          if (!putDone) {
            return Response.json([ticket("B-17")]);
          }
          getsAfterPut += 1;
          await new Promise((resolve) => setTimeout(resolve, 150));
          return Response.json([ticket("B-17", { assignee: NIDIA_ASSIGNEE })]);
        },
        "PUT /api/tickets/t-B-17/assignee": () => {
          putDone = true;
          return Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE }));
        },
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));
      await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.");

      expect(getsAfterPut).toBeLessThanOrEqual(1);
      expect(screen.getByText("Técnico: Nídia Tavares")).toBeInTheDocument();
      expect(screen.queryByText("Técnico: Sem técnico")).not.toBeInTheDocument();
    });

    it("num bilhete atribuído a falha dos técnicos só aparece depois de «Reatribuir»", async () => {
      serve([ticket("B-17", { assignee: NIDIA_ASSIGNEE })], {
        "GET /api/tickets/technicians": () => problem(500),
      });

      const card = await ticketCard();
      expect(within(card).getByText("Técnico: Nídia Tavares")).toBeInTheDocument();
      expect(within(card).queryByText("Não foi possível carregar os técnicos.")).not.toBeInTheDocument();

      await userEvent.click(within(card).getByRole("button", { name: "Reatribuir" }));

      expect(await within(card).findByText("Não foi possível carregar os técnicos.")).toBeInTheDocument();
    });

    it("atribui o bilhete ao técnico escolhido", async () => {
      const fetchMock = serve([ticket("B-17")], {
        "PUT /api/tickets/t-B-17/assignee": () => Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE })),
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      const message = await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.");
      expect(message).toHaveAttribute("role", "status");
      await waitFor(() => expect(message).toHaveFocus());
      expect(JSON.parse(String(callTo(fetchMock, "PUT", "/api/tickets/t-B-17/assignee")?.body))).toEqual({
        technicianId: "u-nidia",
      });
    });

    it("não envia sem técnico e assinala o campo", async () => {
      const fetchMock = serve([ticket("B-17")]);

      const select = await techSelect();
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(select).toHaveAttribute("aria-invalid", "true");
      expect(select).toHaveAccessibleDescription("Escolha um técnico.");
      expect(select).toHaveFocus();
      expect(callTo(fetchMock, "PUT", "/api/tickets/t-B-17/assignee")).toBeUndefined();
    });

    it("com 422 avisa e recarrega técnicos e bilhetes", async () => {
      const fetchMock = serve([ticket("B-17")], {
        "PUT /api/tickets/t-B-17/assignee": () =>
          new Response(JSON.stringify({ status: 422, rule: "ASSIGNEE_NOT_TECHNICIAN" }), {
            status: 422,
            headers: { "Content-Type": "application/problem+json" },
          }),
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(
        await screen.findByText("Esta conta já não é de um técnico ativo. A lista foi atualizada."),
      ).toHaveAttribute("role", "alert");
      await waitFor(() => {
        const urls = fetchMock.mock.calls.map(([url]) => url);
        expect(urls.filter((url) => url === "/api/tickets/technicians")).toHaveLength(2);
        expect(urls.filter((url) => url === "/api/tickets")).toHaveLength(2);
      });
    });

    it("depois de um 422 que tira o técnico da lista, o seletor volta ao vazio e não reenvia o id", async () => {
      let putDone = false;
      const fetchMock = serve([ticket("B-17")], {
        "GET /api/tickets/technicians": () =>
          Response.json(putDone ? TECHNICIANS.filter((t) => t.id !== "u-nidia") : TECHNICIANS),
        "PUT /api/tickets/t-B-17/assignee": () => {
          putDone = true;
          return new Response(JSON.stringify({ status: 422, rule: "ASSIGNEE_NOT_TECHNICIAN" }), {
            status: 422,
            headers: { "Content-Type": "application/problem+json" },
          });
        },
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));
      await screen.findByText("Esta conta já não é de um técnico ativo. A lista foi atualizada.");

      await waitFor(() => expect(screen.getByRole("combobox", { name: "Técnico" })).toHaveValue(""));
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(await screen.findByText("Escolha um técnico.")).toBeInTheDocument();
      expect(
        fetchMock.mock.calls.filter(
          ([url, init]) => url === "/api/tickets/t-B-17/assignee" && init?.method === "PUT",
        ),
      ).toHaveLength(1);
    });

    it("com 404 mantém o aviso na página depois de a lista recarregar sem o bilhete", async () => {
      let putDone = false;
      serve([], {
        "GET /api/tickets": () => Response.json(putDone ? [] : [ticket("B-17")]),
        "PUT /api/tickets/t-B-17/assignee": () => {
          putDone = true;
          return problem(404);
        },
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      await screen.findByText("Não há bilhetes abertos.");
      const alert = screen.getByText("Este bilhete já não está aberto. A lista foi atualizada.");
      expect(alert).toHaveAttribute("role", "alert");
      await waitFor(() => expect(alert).toHaveFocus());
      expect(screen.queryByText("B-17")).not.toBeInTheDocument();
    });

    it("o aviso «Este bilhete já não está aberto…» desaparece depois de uma atribuição bem-sucedida", async () => {
      let state: "initial" | "gone" | "back" = "initial";
      serve([], {
        "GET /api/tickets": () =>
          Response.json(state === "gone" ? [ticket("B-09")] : [ticket("B-17"), ticket("B-09")]),
        "PUT /api/tickets/t-B-17/assignee": () => {
          state = "gone";
          return problem(404);
        },
        "PUT /api/tickets/t-B-09/assignee": () =>
          Response.json(ticket("B-09", { assignee: { id: "u-nidia", name: "Nídia Tavares" } })),
      });

      const selects = await screen.findAllByRole("combobox", { name: "Técnico" });
      await userEvent.selectOptions(selects[0], "u-nidia");
      await userEvent.click(screen.getAllByRole("button", { name: "Atribuir" })[0]);
      const alert = await screen.findByText("Este bilhete já não está aberto. A lista foi atualizada.");
      await waitFor(() => expect(alert).toHaveFocus());

      await userEvent.selectOptions(await screen.findByRole("combobox", { name: "Técnico" }), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      await screen.findByText("Bilhete da B-09 atribuído a Nídia Tavares.");
      expect(
        screen.queryByText("Este bilhete já não está aberto. A lista foi atualizada."),
      ).not.toBeInTheDocument();
    });

    it("mantém a mensagem de sucesso depois de a lista recarregar com o bilhete atribuído", async () => {
      let putDone = false;
      serve([], {
        "GET /api/tickets": () =>
          Response.json([ticket("B-17", putDone ? { assignee: NIDIA_ASSIGNEE } : {})]),
        "PUT /api/tickets/t-B-17/assignee": () => {
          putDone = true;
          return Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE }));
        },
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      await screen.findByText("Técnico: Nídia Tavares");
      expect(screen.getByText("Bilhete da B-17 atribuído a Nídia Tavares.")).toHaveAttribute(
        "role",
        "status",
      );
    });

    it("usa o nome do técnico escolhido se a resposta vier sem técnico", async () => {
      serve([ticket("B-17")], {
        "PUT /api/tickets/t-B-17/assignee": () => Response.json(ticket("B-17")),
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.")).toBeInTheDocument();
    });

    it("com outro erro mostra a mensagem genérica", async () => {
      serve([ticket("B-17")], { "PUT /api/tickets/t-B-17/assignee": () => problem(500) });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      await userEvent.click(screen.getByRole("button", { name: "Atribuir" }));

      expect(
        await screen.findByText("Não foi possível atribuir o bilhete. Tente novamente dentro de momentos."),
      ).toHaveAttribute("role", "alert");
    });

    it("se os técnicos falham mostra os bilhetes e permite tentar de novo", async () => {
      let calls = 0;
      const fetchMock = serve([ticket("B-17")], {
        "GET /api/tickets/technicians": () => {
          calls += 1;
          return calls === 1 ? problem(500) : Response.json(TECHNICIANS);
        },
      });

      const card = await ticketCard();
      expect(await within(card).findByText("Não foi possível carregar os técnicos.")).toBeInTheDocument();
      expect(within(card).queryByRole("combobox", { name: "Técnico" })).not.toBeInTheDocument();

      await userEvent.click(within(card).getByRole("button", { name: "Tentar de novo" }));

      expect(await techSelect()).toBeInTheDocument();
      expect(fetchMock.mock.calls.filter(([url]) => url === "/api/tickets/technicians")).toHaveLength(2);
    });

    it("sem técnicos ativos explica e não mostra o seletor", async () => {
      serve([ticket("B-17")], { "GET /api/tickets/technicians": () => Response.json([]) });

      expect(
        await screen.findByText("Não há técnicos ativos. Peça à administradora para criar a conta."),
      ).toBeInTheDocument();
      expect(screen.queryByRole("combobox", { name: "Técnico" })).not.toBeInTheDocument();
    });

    it("dois cliques rápidos em «Atribuir» enviam um só pedido", async () => {
      const fetchMock = serve([ticket("B-17")], {
        "PUT /api/tickets/t-B-17/assignee": async () => {
          await new Promise((resolve) => setTimeout(resolve, 100));
          return Response.json(ticket("B-17", { assignee: NIDIA_ASSIGNEE }));
        },
      });

      await userEvent.selectOptions(await techSelect(), "u-nidia");
      const button = screen.getByRole("button", { name: "Atribuir" });
      await userEvent.dblClick(button);

      await screen.findByText("Bilhete da B-17 atribuído a Nídia Tavares.");
      expect(
        fetchMock.mock.calls.filter(([, init]) => (init as RequestInit | undefined)?.method === "PUT"),
      ).toHaveLength(1);
    });
  });
});
