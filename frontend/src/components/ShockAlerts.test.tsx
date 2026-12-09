import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, describe, expect, it, vi } from "vitest";
import type { StaffAccount } from "../api/staff";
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

function renderAs(_account: StaffAccount) {
  return render(
    <StaffSessionProvider>
      <ShockAlerts />
    </StaffSessionProvider>,
  );
}

describe("ShockAlerts", () => {
  it("mostra a bicicleta, o hub e o tempo decorrido do alerta", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]) }, RUI);
    renderAs(RUI);

    const banner = await screen.findByRole("alert");
    expect(banner).toHaveTextContent(/Choque · B-17 · São Brás · há \d+ s/);
  });

  it("o operador confirma: chama o PATCH e o alerta sai da lista sem esperar o poll seguinte", async () => {
    const fetchMock = fakeApi(
      {
        [LIST]: () => Response.json([alert()]),
        [ACK]: () => Response.json({ ...alert(), acknowledgedBy: "Rui" }),
      },
      RUI,
    );
    renderAs(RUI);

    await userEvent.click(await screen.findByRole("button", { name: "Confirmar" }));

    await vi.waitFor(() => expect(screen.queryByRole("alert")).not.toBeInTheDocument());
    expect(
      fetchMock.mock.calls.some(([url, init]) => url === "/api/alerts/a1/ack" && init?.method === "PATCH"),
    ).toBe(true);
  });

  it("o técnico vê o alerta mas não tem o botão Confirmar", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]) }, NIDIA);
    renderAs(NIDIA);

    expect(await screen.findByRole("alert")).toHaveTextContent("B-17");
    expect(screen.queryByRole("button", { name: "Confirmar" })).not.toBeInTheDocument();
  });

  it("sem alertas não mostra nada", async () => {
    const fetchMock = fakeApi({ [LIST]: () => Response.json([]) }, RUI);
    const { container } = renderAs(RUI);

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
    renderAs(RUI);

    expect(await screen.findByText("Não foi possível obter os alertas.")).toBeInTheDocument();
    fail = false;
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByText(/Choque · B-17/)).toBeInTheDocument();
  });

  it("um 403 não mostra nada", async () => {
    const fetchMock = fakeApi({ [LIST]: () => problem(403) }, RUI);
    const { container } = renderAs(RUI);

    await vi.waitFor(() => expect(fetchMock.mock.calls.some(([url]) => url === "/api/alerts")).toBe(true));
    expect(screen.queryByText("Não foi possível obter os alertas.")).not.toBeInTheDocument();
    expect(container).toBeEmptyDOMElement();
  });

  it("faz um pedido imediato, repete de 3 em 3 segundos e para ao desmontar", async () => {
    vi.useFakeTimers();
    const fetchMock = fakeApi({ [LIST]: () => Response.json([]) }, RUI);
    const listCalls = () => fetchMock.mock.calls.filter(([url]) => url === "/api/alerts").length;
    const { unmount } = renderAs(RUI);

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

  it("erro ao confirmar (409) avisa e mantém a lista atualizada", async () => {
    fakeApi({ [LIST]: () => Response.json([alert()]), [ACK]: () => problem(409) }, RUI);
    renderAs(RUI);

    await userEvent.click(await screen.findByRole("button", { name: "Confirmar" }));

    expect(await screen.findByText("Não foi possível confirmar o alerta.")).toBeInTheDocument();
  });
});
