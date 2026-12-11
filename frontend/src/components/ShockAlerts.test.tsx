import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import { StaffSessionProvider } from "../session/StaffSession";
import { fakeApi, NIDIA, problem, RUI } from "../test/fakeApi";
import { ShockAlerts } from "./ShockAlerts";

afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

const LIST = "GET /api/alerts";
const ACK = "PATCH /api/alerts/a1/ack";

function alert(id = "a1", secondsAgo = 12) {
  return {
    id,
    vehicleCode: "B-17",
    hubId: "sao-bras",
    severity: "CRITICAL",
    detectedAt: new Date(Date.now() - secondsAgo * 1000).toISOString(),
    acknowledgedBy: null,
    acknowledgedAt: null,
  };
}

function renderAs() {
  return render(
    <StaffSessionProvider>
      <ShockAlerts />
    </StaffSessionProvider>,
  );
}

describe("ShockAlerts", () => {
  it("mostra a bicicleta, o hub e o tempo decorrido do alerta", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]) }, RUI);
    renderAs();

    const banner = await screen.findByRole("alert");
    expect(banner).toHaveTextContent("Choque · B-17 · São Brás");
    expect(screen.getByText(/há \d+ s/)).toBeInTheDocument();
  });

  it("o tempo e o botão ficam fora da região role=alert, para não serem lidos de novo a cada poll", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]) }, RUI);
    renderAs();

    const banner = await screen.findByRole("alert");
    expect(banner).toHaveTextContent(/^Choque · B-17 · São Brás$/);
    expect(banner).not.toHaveTextContent("há");
    expect(banner).not.toContainElement(screen.getByRole("button", { name: /Confirmar/ }));
    expect(banner).not.toContainElement(screen.getByText(/^há /));
  });

  it.each([
    [0, "há 0 s"],
    [59, "há 59 s"],
    [60, "há 1 min"],
    [119, "há 1 min"],
    [59 * 60 + 59, "há 59 min"],
    [60 * 60, "há 1 h"],
    [5 * 3600 + 59, "há 5 h"],
  ])("um choque de há %i s mostra «%s»", async (secondsAgo, text) => {
    fakeApi({ [LIST]: () => Response.json([alert("a1", secondsAgo)]) }, RUI);
    renderAs();

    await screen.findByRole("alert");
    expect(screen.getByText(/^há /)).toHaveTextContent(new RegExp(`^${text}$`));
  });

  it("cada botão diz a que alerta se refere", async () => {
    fakeApi({ [LIST]: () => Response.json([alert("a1"), { ...alert("a2"), vehicleCode: "B-33" }]) }, RUI);
    renderAs();

    expect(await screen.findByRole("button", { name: "Confirmar alerta da B-17" })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Confirmar alerta da B-33" })).toBeInTheDocument();
  });

  it("desativa o botão enquanto o pedido de confirmação decorre e não envia um segundo PATCH", async () => {
    let finish: (response: Response) => void = () => undefined;
    const fetchMock = fakeApi(
      {
        [LIST]: () => Response.json([alert()]),
        [ACK]: () => new Promise<Response>((resolve) => (finish = resolve)),
      },
      RUI,
    );
    renderAs();
    const acks = () => fetchMock.mock.calls.filter(([url]) => url === "/api/alerts/a1/ack").length;

    const button = await screen.findByRole("button", { name: "Confirmar alerta da B-17" });
    await userEvent.click(button);
    expect(button).toBeDisabled();
    await userEvent.click(button);
    expect(acks()).toBe(1);

    finish(Response.json({ ...alert(), acknowledgedBy: "Rui" }));
    await vi.waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
  });

  it("se a confirmação falhar, o botão volta a ficar ativo", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]), [ACK]: () => problem(500) }, RUI);
    renderAs();

    const button = await screen.findByRole("button", { name: "Confirmar alerta da B-17" });
    await userEvent.click(button);

    expect(await screen.findByText("Não foi possível confirmar o alerta.")).toBeInTheDocument();
    await vi.waitFor(() => expect(button).toBeEnabled());
  });

  it("o operador confirma: chama o PATCH e o alerta sai da lista sem esperar o poll seguinte", async () => {
    const fetchMock = fakeApi(
      {
        [LIST]: () => Response.json([alert()]),
        [ACK]: () => Response.json({ ...alert(), acknowledgedBy: "Rui" }),
      },
      RUI,
    );
    renderAs();

    await userEvent.click(await screen.findByRole("button", { name: "Confirmar alerta da B-17" }));

    await vi.waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
    expect(
      fetchMock.mock.calls.some(([url, init]) => url === "/api/alerts/a1/ack" && init?.method === "PATCH"),
    ).toBe(true);
  });

  it("o técnico vê o alerta mas não tem o botão Confirmar", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]) }, NIDIA);
    renderAs();

    expect(await screen.findByRole("alert")).toHaveTextContent("B-17");
    expect(screen.queryByRole("button", { name: /Confirmar/ })).not.toBeInTheDocument();
  });

  it("sem alertas não mostra nada", async () => {
    const fetchMock = fakeApi({ [LIST]: () => Response.json([]) }, RUI);
    const { container } = renderAs();

    await vi.waitFor(() => expect(fetchMock.mock.calls.some(([url]) => url === "/api/alerts")).toBe(true));
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
    expect(container).toBeEmptyDOMElement();
  });

  it("erro de rede avisa e «Tentar de novo» volta a pedir os alertas", async () => {
    let fail = true;
    fakeApi(
      {
        [LIST]: () => {
          if (fail) {
            throw new TypeError("network");
          }
          return Response.json([alert()]);
        },
      },
      RUI,
    );
    renderAs();

    expect(await screen.findByText("Não foi possível obter os alertas.")).toBeInTheDocument();
    fail = false;
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByText(/Choque · B-17/)).toBeInTheDocument();
  });

  it.each([401, 403])(
    "GET /api/alerts com %i avisa que a sessão expirou ou falta permissão",
    async (status) => {
      fakeApi({ [LIST]: () => problem(status) }, RUI);
      renderAs();

      expect(await screen.findByRole("status")).toHaveTextContent(
        "Sessão expirada ou sem permissão para ver os alertas.",
      );
      expect(screen.queryByText("Não foi possível obter os alertas.")).not.toBeInTheDocument();
    },
  );

  it("um 404 ao listar não mostra nada", async () => {
    const fetchMock = fakeApi({ [LIST]: () => problem(404) }, RUI);
    const { container } = renderAs();

    await vi.waitFor(() => expect(fetchMock.mock.calls.some(([url]) => url === "/api/alerts")).toBe(true));
    expect(screen.queryByRole("status")).not.toBeInTheDocument();
    expect(container).toBeEmptyDOMElement();
  });

  it("um 500 ao listar avisa num bloco de estado com «Tentar de novo»", async () => {
    fakeApi({ [LIST]: () => problem(500) }, RUI);
    renderAs();

    expect(await screen.findByRole("status")).toHaveTextContent("Não foi possível obter os alertas.");
    expect(screen.getByRole("button", { name: "Tentar de novo" })).toBeInTheDocument();
  });

  it("faz um pedido imediato, repete de 3 em 3 segundos e para ao desmontar", async () => {
    vi.useFakeTimers();
    const fetchMock = fakeApi({ [LIST]: () => Response.json([]) }, RUI);
    const listCalls = () => fetchMock.mock.calls.filter(([url]) => url === "/api/alerts").length;
    const { unmount } = renderAs();

    await act(() => vi.advanceTimersByTimeAsync(0));
    expect(listCalls()).toBe(1);
    await act(() => vi.advanceTimersByTimeAsync(2900));
    expect(listCalls()).toBe(1);
    await act(() => vi.advanceTimersByTimeAsync(100));
    expect(listCalls()).toBe(2);
    await act(() => vi.advanceTimersByTimeAsync(3000));
    expect(listCalls()).toBe(3);

    unmount();
    await act(() => vi.advanceTimersByTimeAsync(9000));
    expect(listCalls()).toBe(3);
  });

  it.each([
    ["409", () => problem(409), "Este alerta já foi confirmado."],
    ["403", () => problem(403), "Não tem permissão para confirmar alertas."],
    ["500", () => problem(500), "Não foi possível confirmar o alerta."],
    [
      "erro de rede",
      () => {
        throw new TypeError("network");
      },
      "Não foi possível confirmar o alerta.",
    ],
  ])("confirmar com %s mostra a mensagem certa e volta a pedir a lista", async (_name, ack, text) => {
    const fetchMock = fakeApi({ [LIST]: () => Response.json([alert()]), [ACK]: ack }, RUI);
    renderAs();
    const listCalls = () => fetchMock.mock.calls.filter(([url]) => url === "/api/alerts").length;

    const confirmButton = await screen.findByRole("button", { name: "Confirmar alerta da B-17" });
    const before = listCalls();
    await userEvent.click(confirmButton);

    expect(await screen.findByRole("status")).toHaveTextContent(text);
    await vi.waitFor(() => expect(listCalls()).toBeGreaterThan(before));
  });

  describe("com muitos alertas", () => {
    // B-01 é o mais antigo (mais segundos atrás); a ordem da API é de propósito misturada.
    function many(n: number) {
      return Array.from({ length: n }, (_, i) => ({
        ...alert(`a${i + 1}`, (n - i) * 10),
        vehicleCode: `B-${String(i + 1).padStart(2, "0")}`,
      })).reverse();
    }
    const blocks = () => screen.queryAllByText(/^Choque · B-/);

    it.each([
      [1, "1 alerta de choque por confirmar"],
      [3, "3 alertas de choque por confirmar"],
      [39, "39 alertas de choque por confirmar"],
    ])("com %i alerta(s) diz o total: «%s»", async (n, text) => {
      fakeApi({ [LIST]: () => Response.json(many(n)) }, RUI);
      renderAs();

      expect(await screen.findByText(text)).toBeInTheDocument();
    });

    it.each([1, 3])("com %i alerta(s) mostra todos e não tem o botão «Ver todos»", async (n) => {
      fakeApi({ [LIST]: () => Response.json(many(n)) }, RUI);
      renderAs();

      await screen.findByText(/alerta/);
      expect(blocks()).toHaveLength(n);
      expect(screen.queryByRole("button", { name: /Ver todos|Mostrar menos/ })).not.toBeInTheDocument();
    });

    it("com 4 alertas mostra só os 3 mais recentes, do mais recente para o mais antigo", async () => {
      fakeApi({ [LIST]: () => Response.json(many(4)) }, RUI);
      renderAs();

      await screen.findByText("4 alertas de choque por confirmar");
      expect(blocks().map((block) => block.textContent)).toEqual([
        "Choque · B-04 · São Brás",
        "Choque · B-03 · São Brás",
        "Choque · B-02 · São Brás",
      ]);
      expect(screen.queryByText(/B-01/)).not.toBeInTheDocument();
    });

    it("«Ver todos os alertas (N)» expande e «Mostrar menos» recolhe, com aria-expanded e aria-controls", async () => {
      fakeApi({ [LIST]: () => Response.json(many(5)) }, RUI);
      renderAs();

      const toggle = await screen.findByRole("button", { name: "Ver todos os alertas (5)" });
      expect(toggle).toHaveAttribute("aria-expanded", "false");
      const listId = toggle.getAttribute("aria-controls");
      expect(listId).toBeTruthy();
      expect(document.getElementById(listId ?? "")).toContainElement(blocks()[0]);

      await userEvent.click(toggle);
      const less = screen.getByRole("button", { name: "Mostrar menos" });
      expect(less).toHaveAttribute("aria-expanded", "true");
      expect(blocks()).toHaveLength(5);
      expect(blocks().at(-1)).toHaveTextContent("B-01");

      await userEvent.click(less);
      expect(screen.getByRole("button", { name: "Ver todos os alertas (5)" })).toHaveAttribute(
        "aria-expanded",
        "false",
      );
      expect(blocks()).toHaveLength(3);
    });

    it("só o alerta mais recente tem role=alert, mesmo expandido", async () => {
      fakeApi({ [LIST]: () => Response.json(many(5)) }, RUI);
      renderAs();

      await userEvent.click(await screen.findByRole("button", { name: /Ver todos/ }));

      const live = screen.getAllByRole("alert");
      expect(live).toHaveLength(1);
      expect(live[0]).toHaveTextContent("Choque · B-05 · São Brás");
    });

    it("confirmar um alerta visível deixa entrar o seguinte e atualiza o total", async () => {
      fakeApi(
        {
          [LIST]: () => Response.json(many(4)),
          "PATCH /api/alerts/a4/ack": () => Response.json({ ...alert("a4"), acknowledgedBy: "Rui" }),
        },
        RUI,
      );
      renderAs();

      await userEvent.click(await screen.findByRole("button", { name: "Confirmar alerta da B-04" }));

      expect(await screen.findByText("3 alertas de choque por confirmar")).toBeInTheDocument();
      expect(screen.getByText(/B-01/)).toBeInTheDocument();
      expect(screen.queryByRole("button", { name: /Ver todos/ })).not.toBeInTheDocument();
    });
  });
});
