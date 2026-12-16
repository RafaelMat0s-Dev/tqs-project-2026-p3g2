import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { MyStaySection } from "./MyStaySection";

const occ = (id: string, name: string, extra: object = {}) => ({
  id,
  name,
  minor: true,
  canBeAuthorized: true,
  tooYoung: false,
  authorized: false,
  ...extra,
});

function stay(adult: boolean, occupants: object[]) {
  return Response.json({ me: { id: "me", adult }, occupants });
}

beforeEach(() => sessionStorage.clear());

describe("MyStaySection", () => {
  it("não mostra nada se o hóspede não é adulto", async () => {
    const fetchMock = stubApi(() => stay(false, [occ("m1", "Duarte")]));
    const { container } = render(<MyStaySection />);
    await vi.waitFor(() => expect(fetchMock).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });

  it("não mostra nada se o pedido falha", async () => {
    const fetchMock = stubApi(() => new Response(null, { status: 401 }));
    const { container } = render(<MyStaySection />);
    await vi.waitFor(() => expect(fetchMock).toHaveBeenCalled());
    expect(container).toBeEmptyDOMElement();
  });

  it("mostra que não há menores", async () => {
    stubApi(() => stay(true, [occ("a", "Marta", { minor: false })]));
    render(<MyStaySection />);
    expect(await screen.findByText("Não há menores na sua estadia.")).toBeInTheDocument();
  });

  it("com menores, o título fica abaixo do cartão Hóspedes e explica para que serve", async () => {
    stubApi(() => stay(true, [occ("m1", "Duarte")]));
    render(<MyStaySection />);

    expect(await screen.findByRole("heading", { level: 4, name: "A minha estadia" })).toBeInTheDocument();
    expect(screen.getByText("Autorize os menores da estadia a reservar.")).toBeInTheDocument();
  });

  it("mostra o texto para menores de 16 sem interruptor", async () => {
    stubApi(() => stay(true, [occ("m1", "Rita", { canBeAuthorized: false, tooYoung: true })]));
    render(<MyStaySection />);
    expect(await screen.findByText("Ainda não pode reservar (menos de 16 anos)")).toBeInTheDocument();
    expect(screen.queryByRole("switch")).not.toBeInTheDocument();
  });

  it("autoriza e revoga com o interruptor", async () => {
    const fetchMock = stubApi(
      () => stay(true, [occ("m1", "Duarte")]),
      () => Response.json(occ("m1", "Duarte", { authorized: true })),
      () => new Response(null, { status: 204 }),
    );
    render(<MyStaySection />);

    const toggle = await screen.findByRole("switch", { name: "Duarte" });
    expect(toggle).toHaveAttribute("aria-checked", "false");
    expect(toggle).toHaveTextContent("Sem autorização");

    await userEvent.click(toggle);
    expect(await screen.findByText("Autorizado a reservar")).toBeInTheDocument();
    expect(screen.getByRole("switch")).toHaveAttribute("aria-checked", "true");
    expect(apiCalls(fetchMock)[1][1].method).toBe("POST");

    await userEvent.click(screen.getByRole("switch"));
    expect(await screen.findByText("Sem autorização")).toBeInTheDocument();
    expect(apiCalls(fetchMock)[2][1].method).toBe("DELETE");
  });

  it("mostra a mensagem da BR14", async () => {
    stubApi(
      () => stay(true, [occ("m1", "Duarte")]),
      () => Response.json({ rule: "BR14" }, { status: 422 }),
    );
    render(<MyStaySection />);
    await userEvent.click(await screen.findByRole("switch"));
    expect(await screen.findByText("Só um adulto desta estadia pode autorizar.")).toBeInTheDocument();
    expect(screen.getByRole("switch")).toHaveAttribute("aria-checked", "false");
  });

  it("mostra uma mensagem genérica noutros erros", async () => {
    stubApi(
      () => stay(true, [occ("m1", "Duarte")]),
      () => Promise.reject(new Error("rede")),
    );
    render(<MyStaySection />);
    await userEvent.click(await screen.findByRole("switch"));
    expect(await screen.findByText(/Não foi possível alterar a autorização/)).toBeInTheDocument();
  });
});
