import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { callTo, fakeApi, problem } from "../test/fakeApi";
import { FleetManagementPage } from "./FleetManagementPage";

function vehicle(code: string, status: string, type = "E_BIKE", hub = "hotel-alvina-mar") {
  return {
    id: code,
    code,
    type,
    baseHubCode: hub,
    status,
    batteryPercentage: 80,
    lastReadingAt: null,
  };
}

const FLEET = [
  vehicle("B-33", "DISABLED", "E_BIKE", "praia-da-ribeira"),
  vehicle("B-17", "AVAILABLE", "CARGO", "sao-bras"),
  vehicle("B-05", "AVAILABLE"),
];

function rule(status: number, ruleId: string, detail: string): Response {
  return new Response(JSON.stringify({ status, rule: ruleId, detail }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

function api(extra: Record<string, () => Response | Promise<Response>> = {}, fleet: unknown[] = FLEET) {
  return fakeApi({ "GET /api/vehicles": () => Response.json(fleet), ...extra });
}

function renderPage() {
  return render(
    <MemoryRouter>
      <FleetManagementPage />
    </MemoryRouter>,
  );
}

async function expectMessage(text: string) {
  await waitFor(() => expect(screen.getByRole("status")).toHaveTextContent(text));
}

async function table() {
  return screen.findByRole("table", { name: "Bicicletas da frota (gestão)" });
}

async function codes() {
  return within(await table())
    .getAllByRole("row")
    .slice(1)
    .map((row) => within(row).getByRole("rowheader").textContent);
}

function rowOf(code: string) {
  return screen.getByRole("row", { name: new RegExp(code) });
}

describe("FleetManagementPage: lista", () => {
  it("mostra o título e a ligação para o painel", async () => {
    api();
    renderPage();

    expect(await screen.findByRole("heading", { level: 1, name: "Gestão da frota" })).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Voltar ao painel" })).toHaveAttribute("href", "/painel");
  });

  it("lista as bicicletas ordenadas por código com tipo, hub e estado", async () => {
    api();
    renderPage();

    expect(await codes()).toEqual(["B-05", "B-17", "B-33"]);
    expect(
      within(rowOf("B-33"))
        .getAllByRole("cell")
        .slice(0, 3)
        .map((cell) => cell.textContent),
    ).toEqual(["Elétrica", "Praia da Ribeira", "Inativa"]);
    expect(within(rowOf("B-17")).getAllByRole("cell")[0]).toHaveTextContent("De carga");
  });

  it("cada linha tem sempre Ativar, Desativar e Abater com o código no nome", async () => {
    api();
    renderPage();
    await table();

    for (const code of ["B-05", "B-17", "B-33"]) {
      for (const action of ["Ativar", "Desativar", "Abater"]) {
        expect(screen.getByRole("button", { name: `${action} ${code}` })).toBeEnabled();
      }
    }
  });

  it("mostra que está a carregar", async () => {
    fakeApi({ "GET /api/vehicles": () => new Promise<Response>(() => undefined) });
    renderPage();

    expect(await screen.findByText("A carregar a frota…")).toBeInTheDocument();
  });

  it("mostra o erro de carga e volta a pedir a lista com Tentar de novo", async () => {
    const user = userEvent.setup();
    let calls = 0;
    api({ "GET /api/vehicles": () => (++calls === 1 ? problem(500) : Response.json(FLEET)) });
    renderPage();

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar a frota.");
    await user.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await codes()).toHaveLength(3);
  });

  it("diz quando não há bicicletas registadas", async () => {
    api({}, []);
    renderPage();

    expect(await screen.findByText("Ainda não há bicicletas registadas na frota.")).toBeInTheDocument();
  });

  it("um 403 ao carregar mostra Sem acesso", async () => {
    api({ "GET /api/vehicles": () => problem(403) });
    renderPage();

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
  });
});

describe("FleetManagementPage: ativar, desativar e abater", () => {
  it.each([
    ["Ativar", "activate", "AVAILABLE", "Disponível", "B-33 ativada."],
    ["Desativar", "deactivate", "DISABLED", "Inativa", "B-33 desativada."],
  ])("%s chama o PATCH %s e atualiza a linha", async (label, action, status, name, message) => {
    const user = userEvent.setup();
    const fetchMock = api({
      [`PATCH /api/vehicles/B-33/${action}`]: () => Response.json(vehicle("B-33", status)),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: `${label} B-33` }));

    await expectMessage(message);
    expect(callTo(fetchMock, "PATCH", `/api/vehicles/B-33/${action}`)).toBeDefined();
    expect(within(rowOf("B-33")).getByText(name)).toBeInTheDocument();
  });

  it("Abater pede confirmação e Cancelar não chama a API", async () => {
    const user = userEvent.setup();
    const fetchMock = api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    expect(screen.getByText("Abater B-33? Esta ação não pode ser desfeita.")).toBeInTheDocument();
    await user.click(screen.getByRole("button", { name: "Cancelar" }));

    expect(screen.queryByText("Abater B-33? Esta ação não pode ser desfeita.")).not.toBeInTheDocument();
    expect(callTo(fetchMock, "PATCH", "/api/vehicles/B-33/retire")).toBeUndefined();
  });

  it("Confirmar abate chama o PATCH retire e a linha passa a Abatida", async () => {
    const user = userEvent.setup();
    api({ "PATCH /api/vehicles/B-33/retire": () => Response.json(vehicle("B-33", "RETIRED")) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    await user.click(screen.getByRole("button", { name: "Confirmar abate" }));

    await expectMessage("B-33 abatida.");
    expect(within(rowOf("B-33")).getByText("Abatida")).toBeInTheDocument();
  });

  it("um 422 mostra o detail da regra, não muda a lista e reativa os botões", async () => {
    const user = userEvent.setup();
    const detail = "Transição inválida: Abatida → Disponível";
    api({ "PATCH /api/vehicles/B-33/activate": () => rule(422, "VEHICLE_LIFECYCLE", detail) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    await expectMessage(detail);
    expect(within(rowOf("B-33")).getByText("Inativa")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Ativar B-33" })).toBeEnabled();
    expect(screen.getByRole("button", { name: "Abater B-33" })).toBeEnabled();
  });

  it("um 404 diz que a bicicleta já não existe e volta a pedir a lista", async () => {
    const user = userEvent.setup();
    let lists = 0;
    api({
      "GET /api/vehicles": () => Response.json(++lists === 1 ? FLEET : FLEET.slice(1)),
      "PATCH /api/vehicles/B-33/activate": () => problem(404),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    await expectMessage("Esta bicicleta já não existe.");
    await waitFor(() => expect(lists).toBe(2));
    await waitFor(() =>
      expect(screen.queryByRole("button", { name: "Ativar B-33" })).not.toBeInTheDocument(),
    );
  });

  it("um 403 numa ação mostra Sem acesso", async () => {
    const user = userEvent.setup();
    api({ "PATCH /api/vehicles/B-33/activate": () => problem(403) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    expect(await screen.findByText("Sem acesso")).toBeInTheDocument();
  });

  it.each([
    ["erro 500", () => problem(500)],
    ["erro de rede", () => Promise.reject(new TypeError("Failed to fetch"))],
  ])("um %s mostra a mensagem genérica", async (_name, handler) => {
    const user = userEvent.setup();
    api({ "PATCH /api/vehicles/B-33/activate": handler });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    await expectMessage("Não foi possível concluir a operação.");
  });

  it("desativa os botões da linha enquanto o pedido corre", async () => {
    const user = userEvent.setup();
    let release: (response: Response) => void = () => undefined;
    api({
      "PATCH /api/vehicles/B-33/activate": () =>
        new Promise<Response>((resolve) => {
          release = resolve;
        }),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    for (const action of ["Ativar", "Desativar", "Abater"]) {
      expect(screen.getByRole("button", { name: `${action} B-33` })).toBeDisabled();
    }
    expect(screen.getByRole("button", { name: "Ativar B-05" })).toBeDisabled();

    release(Response.json(vehicle("B-33", "AVAILABLE")));
    await waitFor(() => expect(screen.getByRole("button", { name: "Ativar B-33" })).toBeEnabled());
  });
});

describe("FleetManagementPage: registar bicicleta", () => {
  async function fill(user: ReturnType<typeof userEvent.setup>, code: string) {
    await user.type(screen.getByLabelText("Código"), code);
    await user.selectOptions(screen.getByLabelText("Tipo"), "CARGO");
    await user.selectOptions(screen.getByLabelText("Hub"), "sao-bras");
    await user.click(screen.getByRole("button", { name: "Registar bicicleta" }));
  }

  it("oferece os tipos e os hubs da rede", async () => {
    api();
    renderPage();
    await table();

    const options = (label: string) =>
      within(screen.getByLabelText(label))
        .getAllByRole("option")
        .map((option) => option.textContent);
    expect(options("Tipo")).toEqual(expect.arrayContaining(["Elétrica", "De carga"]));
    expect(options("Hub")).toEqual(
      expect.arrayContaining(["Hotel Alvina Mar", "Praia da Ribeira", "São Brás"]),
    );
  });

  it.each(["B-1", "b-12", "B12", "B-1234", "X-12", ""])(
    "o código «%s» é recusado sem chamar a API",
    async (code) => {
      const user = userEvent.setup();
      const fetchMock = api();
      renderPage();
      await table();

      if (code !== "") {
        await user.type(screen.getByLabelText("Código"), code);
      }
      await user.click(screen.getByRole("button", { name: "Registar bicicleta" }));

      expect(screen.getByText("Use o formato B-12 ou B-123.")).toBeInTheDocument();
      expect(callTo(fetchMock, "POST", "/api/vehicles")).toBeUndefined();
    },
  );

  it.each(["B-12", "B-123"])("aceita o código %s e envia tipo e hub", async (code) => {
    const user = userEvent.setup();
    const fetchMock = api({
      "POST /api/vehicles": () =>
        Response.json(vehicle(code, "DISABLED", "CARGO", "sao-bras"), { status: 201 }),
    });
    renderPage();
    await table();

    await fill(user, code);

    await waitFor(() => expect(screen.getByRole("status")).not.toBeEmptyDOMElement());
    const init = callTo(fetchMock, "POST", "/api/vehicles");
    expect(JSON.parse(init?.body as string)).toEqual({ code, type: "CARGO", baseHubCode: "sao-bras" });
  });

  it("depois de registar mostra a mensagem, a linha Inativa e limpa o formulário", async () => {
    const user = userEvent.setup();
    api({
      "POST /api/vehicles": () => Response.json(vehicle("B-61", "DISABLED"), { status: 201 }),
    });
    renderPage();
    await table();

    await user.type(screen.getByLabelText("Código"), "B-61");
    await user.click(screen.getByRole("button", { name: "Registar bicicleta" }));

    await expectMessage("B-61 registada. Está Inativa; ative-a para a pôr em serviço.");
    expect(within(rowOf("B-61")).getByText("Inativa")).toBeInTheDocument();
    expect(screen.getByLabelText("Código")).toHaveValue("");
  });

  it("um 409 mostra o detail do código repetido", async () => {
    const user = userEvent.setup();
    const detail = "Já existe um veículo com o código B-61.";
    api({ "POST /api/vehicles": () => rule(409, "VEHICLE_CODE", detail) });
    renderPage();
    await table();

    await user.type(screen.getByLabelText("Código"), "B-61");
    await user.click(screen.getByRole("button", { name: "Registar bicicleta" }));

    await expectMessage(detail);
  });
});

describe("FleetManagementPage: a mensagem entra na vista", () => {
  const original = Element.prototype.scrollIntoView;
  let scroll: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    scroll = vi.fn();
    Element.prototype.scrollIntoView = scroll as unknown as typeof original;
  });

  afterEach(() => {
    Element.prototype.scrollIntoView = original;
  });

  it("um 422 ao ativar leva o elemento da mensagem para a vista", async () => {
    const user = userEvent.setup();
    const detail = "Transição inválida: Abatida → Disponível";
    api({ "PATCH /api/vehicles/B-33/activate": () => rule(422, "VEHICLE_LIFECYCLE", detail) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    const alert = await screen.findByText(detail);
    await waitFor(() => expect(scroll).toHaveBeenCalledWith({ block: "nearest" }));
    expect(scroll.mock.contexts).toContain(alert);
  });

  it("uma ativação com sucesso leva a mensagem para a vista", async () => {
    const user = userEvent.setup();
    api({ "PATCH /api/vehicles/B-33/activate": () => Response.json(vehicle("B-33", "AVAILABLE")) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    const status = await screen.findByText("B-33 ativada.");
    await waitFor(() => expect(scroll).toHaveBeenCalledWith({ block: "nearest" }));
    expect(scroll.mock.contexts).toContain(status);
  });

  it("um 404 ao ativar leva a mensagem para a vista depois de a lista voltar", async () => {
    const user = userEvent.setup();
    let lists = 0;
    api({
      "GET /api/vehicles": () => Response.json(++lists === 1 ? FLEET : FLEET.slice(1)),
      "PATCH /api/vehicles/B-33/activate": () => problem(404),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    await waitFor(() => expect(lists).toBe(2));
    await table();
    const alert = await screen.findByText("Esta bicicleta já não existe.");
    await waitFor(() => expect(scroll.mock.contexts).toContain(alert));
    expect(scroll).toHaveBeenCalledWith({ block: "nearest" });
  });

  it("ao carregar a página sem mensagem não faz scroll", async () => {
    api();
    renderPage();
    await table();

    expect(scroll).not.toHaveBeenCalled();
  });
});

describe("FleetManagementPage: achados da revisão", () => {
  const original = Element.prototype.scrollIntoView;
  let scroll: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    scroll = vi.fn();
    Element.prototype.scrollIntoView = scroll as unknown as typeof original;
  });

  afterEach(() => {
    Element.prototype.scrollIntoView = original;
  });

  it("Abater abre um alertdialog «Abater B-33?» que entra na vista com o foco em Cancelar", async () => {
    const user = userEvent.setup();
    api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));

    const dialog = await screen.findByRole("alertdialog", { name: /Abater B-33\?/ });
    await waitFor(() => expect(scroll.mock.contexts).toContain(dialog));
    expect(scroll).toHaveBeenCalledWith({ block: "nearest" });
    await waitFor(() => expect(within(dialog).getByRole("button", { name: "Cancelar" })).toHaveFocus());
  });

  it("Cancelar fecha o alertdialog", async () => {
    const user = userEvent.setup();
    api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    await user.click(await screen.findByRole("button", { name: "Cancelar" }));

    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
  });

  it("o texto da confirmação não usa a classe form-error", async () => {
    const user = userEvent.setup();
    api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));

    expect(screen.getByText("Abater B-33? Esta ação não pode ser desfeita.")).not.toHaveClass("form-error");
  });

  it("um 404 seguido de falha ao recarregar mostra o erro de carga com Tentar de novo", async () => {
    const user = userEvent.setup();
    let lists = 0;
    api({
      "GET /api/vehicles": () => (++lists === 1 ? Response.json(FLEET) : problem(500)),
      "PATCH /api/vehicles/B-33/activate": () => problem(404),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    expect(await screen.findByText("Não foi possível carregar a frota.")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Tentar de novo" })).toBeInTheDocument();
  });

  it("enquanto um pedido corre, Ativar, Desativar e Abater de todas as linhas ficam desativados", async () => {
    const user = userEvent.setup();
    let release: (response: Response) => void = () => undefined;
    api({
      "PATCH /api/vehicles/B-33/activate": () =>
        new Promise<Response>((resolve) => {
          release = resolve;
        }),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));

    for (const code of ["B-05", "B-17", "B-33"]) {
      for (const action of ["Ativar", "Desativar", "Abater"]) {
        expect(screen.getByRole("button", { name: `${action} ${code}` })).toBeDisabled();
      }
    }

    release(Response.json(vehicle("B-33", "AVAILABLE")));
    await waitFor(() => expect(screen.getByRole("button", { name: "Ativar B-05" })).toBeEnabled());
    expect(screen.getByRole("button", { name: "Abater B-17" })).toBeEnabled();
  });
});

describe("FleetManagementPage: revisão do Rafael", () => {
  it("a mensagem fica numa região role=status sempre montada, vazia no início, e só muda o texto", async () => {
    const user = userEvent.setup();
    api({
      "PATCH /api/vehicles/B-33/activate": () => Response.json(vehicle("B-33", "AVAILABLE")),
      "PATCH /api/vehicles/B-17/deactivate": () =>
        rule(422, "VEHICLE_LIFECYCLE", "Transição inválida: X → Y"),
    });
    renderPage();
    await table();

    const region = screen.getByRole("status");
    expect(region).toBeEmptyDOMElement();

    await user.click(screen.getByRole("button", { name: "Ativar B-33" }));
    await expectMessage("B-33 ativada.");
    expect(screen.getByRole("status")).toBe(region);

    await user.click(screen.getByRole("button", { name: "Desativar B-17" }));
    await expectMessage("Transição inválida: X → Y");
    expect(screen.getByRole("status")).toBe(region);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("o diálogo do abate não é modal: sem aria-modal", async () => {
    const user = userEvent.setup();
    api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));

    expect(await screen.findByRole("alertdialog")).not.toHaveAttribute("aria-modal");
  });

  it("Escape no diálogo equivale a Cancelar: fecha, não chama a API e devolve o foco a «Abater B-33»", async () => {
    const user = userEvent.setup();
    const fetchMock = api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    await screen.findByRole("alertdialog");
    await user.keyboard("{Escape}");

    expect(screen.queryByRole("alertdialog")).not.toBeInTheDocument();
    expect(callTo(fetchMock, "PATCH", "/api/vehicles/B-33/retire")).toBeUndefined();
    await waitFor(() => expect(screen.getByRole("button", { name: "Abater B-33" })).toHaveFocus());
  });

  it("Cancelar devolve o foco ao botão «Abater X» dessa bicicleta", async () => {
    const user = userEvent.setup();
    api();
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-17" }));
    await user.click(await screen.findByRole("button", { name: "Cancelar" }));

    await waitFor(() => expect(screen.getByRole("button", { name: "Abater B-17" })).toHaveFocus());
  });

  it("depois de abater com sucesso o foco vai para a mensagem", async () => {
    const user = userEvent.setup();
    api({ "PATCH /api/vehicles/B-33/retire": () => Response.json(vehicle("B-33", "RETIRED")) });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    await user.click(await screen.findByRole("button", { name: "Confirmar abate" }));

    await expectMessage("B-33 abatida.");
    await waitFor(() => expect(screen.getByRole("status")).toHaveFocus());
  });

  it("se o abate falhar, o foco volta ao botão «Abater X» e a mensagem mostra o erro", async () => {
    const user = userEvent.setup();
    api({
      "PATCH /api/vehicles/B-33/retire": () =>
        rule(422, "VEHICLE_LIFECYCLE", "Transição inválida: Em uso → Abatida"),
    });
    renderPage();
    await table();

    await user.click(screen.getByRole("button", { name: "Abater B-33" }));
    await user.click(await screen.findByRole("button", { name: "Confirmar abate" }));

    await expectMessage("Transição inválida: Em uso → Abatida");
    await waitFor(() => expect(screen.getByRole("button", { name: "Abater B-33" })).toHaveFocus());
  });
});
