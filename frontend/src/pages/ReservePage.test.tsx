import { render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { readSession, saveSession } from "../auth/session";

const HUB = "hotel-alvina-mar";
const B17 = { id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 80 };
const TERMS = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };
const BOOKING = {
  id: "r1",
  vehicleId: "v17",
  vehicleCode: "B-17",
  status: "RESERVED",
  startsAt: "2026-11-20T09:00:00Z",
  expiresAt: "2026-11-20T09:15:00Z",
  endsAt: "2026-11-20T13:00:00Z",
  depositCents: 2500,
};

function renderReserve(withState = true) {
  render(
    <MemoryRouter
      initialEntries={[
        {
          pathname: `/hubs/${HUB}/bicicletas/v17/reservar`,
          state: withState ? { vehicle: B17, hubName: "Hotel Alvina Mar" } : undefined,
        },
      ]}
    >
      <App />
    </MemoryRouter>,
  );
}

function problem(status: number, body: object) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

function stubBookings(terms: object, post: () => Response | Promise<Response>) {
  const fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    if (url === "/api/auth/csrf") return Response.json({ headerName: "X-XSRF-TOKEN", token: "tok" });
    if (url === "/api/bookings/terms") return Response.json(terms);
    if (url === "/api/bookings" && init?.method === "POST") return post();
    if (url === "/api/bookings/r1") return Response.json(BOOKING);
    return Response.json([B17]);
  });
  vi.stubGlobal("fetch", fetchMock);
  return fetchMock;
}

const posts = (fetchMock: ReturnType<typeof stubBookings>) =>
  fetchMock.mock.calls.filter(([url, init]) => url === "/api/bookings" && init?.method === "POST");

async function confirm() {
  await userEvent.click(await screen.findByRole("button", { name: "Confirmar reserva" }));
}

beforeEach(() => {
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => vi.unstubAllGlobals());

describe("ReservePage", () => {
  it("mostra a bicicleta, o hub e as condições vindas do servidor", async () => {
    stubBookings(TERMS, () => Response.json(BOOKING, { status: 201 }));
    renderReserve();

    expect(await screen.findByRole("heading", { name: "Reservar a B-17" })).toBeInTheDocument();
    expect(screen.getByText(/Hotel Alvina Mar/)).toBeInTheDocument();
    expect(
      await screen.findByText(
        /^A caução de 25,00\s€ é pré-autorizada e libertada se não levantar a bicicleta em 15 minutos\.$/,
      ),
    ).toBeInTheDocument();
  });

  it("não fixa os valores: com outras condições mostra 40 € e 10 minutos", async () => {
    stubBookings({ ...TERMS, depositCents: 4000, pickupWindowMinutes: 10 }, () =>
      Response.json(BOOKING, { status: 201 }),
    );
    renderReserve();

    expect(
      await screen.findByText(
        /^A caução de 40,00\s€ é pré-autorizada e libertada se não levantar a bicicleta em 10 minutos\.$/,
      ),
    ).toBeInTheDocument();
    expect(screen.queryByText(/25,00/)).not.toBeInTheDocument();
  });

  it("confirmar faz POST com a bicicleta e navega para a página da reserva", async () => {
    const fetchMock = stubBookings(TERMS, () => Response.json(BOOKING, { status: 201 }));
    renderReserve();

    await confirm();

    expect(await screen.findByText("B-17 reservada")).toBeInTheDocument();
    const [, init] = posts(fetchMock)[0] as [string, RequestInit];
    expect(JSON.parse(init.body as string)).toEqual({ vehicleId: "v17" });
  });

  it("duplo clique faz um único POST e o botão fica desativado durante o pedido", async () => {
    let release: (response: Response) => void = () => {};
    const fetchMock = stubBookings(TERMS, () => new Promise<Response>((resolve) => (release = resolve)));
    renderReserve();
    const button = await screen.findByRole("button", { name: "Confirmar reserva" });

    await userEvent.dblClick(button);

    expect(button).toBeDisabled();
    expect(posts(fetchMock)).toHaveLength(1);
    release(Response.json(BOOKING, { status: 201 }));
    await screen.findByText("B-17 reservada");
    expect(posts(fetchMock)).toHaveLength(1);
  });

  it.each([
    [422, { rule: "BR1" }, "Esta bicicleta já não está disponível para reservar (BR1)."],
    [409, { rule: "BR7" }, "Outra pessoa acabou de reservar esta bicicleta (BR7)."],
    [422, { rule: "BR8" }, "Já tem uma reserva ou viagem ativa (BR8)."],
    [422, { rule: "BR9" }, "O cartão recusou a pré-autorização da caução (BR9)."],
    [
      422,
      { rule: "BR14", detail: "Precisa da autorização de um adulto (BR14)." },
      "Precisa da autorização de um adulto (BR14).",
    ],
    [500, {}, "Não foi possível reservar. Tente novamente."],
  ])("erro %i %j mostra a frase em português", async (status, body, message) => {
    stubBookings(TERMS, () => problem(status, body));
    renderReserve();

    await confirm();

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.getByRole("button", { name: "Confirmar reserva" })).toBeEnabled();
  });

  it("401 limpa a sessão e vai para o login", async () => {
    stubBookings(TERMS, () => problem(401, {}));
    renderReserve();

    await confirm();

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    await waitFor(() => expect(readSession()).toBeNull());
  });

  it("401 ao carregar as condições limpa a sessão e vai para o login", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn(async (url: string) => (url === "/api/bookings/terms" ? problem(401, {}) : Response.json([B17]))),
    );
    renderReserve();

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    await waitFor(() => expect(readSession()).toBeNull());
  });

  describe("aberta diretamente (sem estado do router)", () => {
    const B03 = { id: "B-03", code: "B-03", type: "E_BIKE", batteryPercentage: 80 };

    function stubDirect(vehicles: () => Response | Promise<Response>) {
      const fetchMock = vi.fn(async (url: string) => {
        if (url === "/api/auth/csrf") return Response.json({ headerName: "X-XSRF-TOKEN", token: "tok" });
        if (url === "/api/bookings/terms") return Response.json(TERMS);
        if (url === "/api/hubs/sao-bras/vehicles") return vehicles();
        return Response.json([]);
      });
      vi.stubGlobal("fetch", fetchMock);
      return fetchMock;
    }

    function renderDirect() {
      render(
        <MemoryRouter initialEntries={["/hubs/sao-bras/bicicletas/B-03/reservar"]}>
          <App />
        </MemoryRouter>,
      );
    }

    it("aberta diretamente, carrega a bicicleta pelo endereço e mostra o formulário", async () => {
      let release: (response: Response) => void = () => {};
      stubDirect(() => new Promise<Response>((resolve) => (release = resolve)));
      renderDirect();

      // A região de estado existe vazia e recebe o texto logo a seguir, para os leitores de ecrã a anunciarem.
      expect(screen.getByRole("status")).toBeEmptyDOMElement();
      expect(await screen.findByText("A carregar a bicicleta…")).toBe(screen.getByRole("status"));
      expect(screen.getByRole("heading", { level: 1, name: "Reservar bicicleta" })).toBeInTheDocument();
      release(Response.json([{ ...B03, id: "B-30", code: "B-30" }, B03]));
      expect(await screen.findByRole("heading", { name: "Reservar a B-03" })).toBeInTheDocument();
      expect(await screen.findByText("São Brás")).toBeInTheDocument();
      expect(await screen.findByRole("button", { name: "Confirmar reserva" })).toBeInTheDocument();
    });

    it("aberta diretamente, uma bicicleta que já não está disponível mostra a mensagem e o caminho de volta", async () => {
      stubDirect(() => Response.json([{ ...B03, id: "B-30", code: "B-30" }]));
      renderDirect();

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Esta bicicleta já não está disponível para reservar.",
      );
      expect(screen.getByRole("heading", { level: 1, name: "Reservar bicicleta" })).toBeInTheDocument();
      expect(screen.getByRole("link", { name: "Ver bicicletas disponíveis" })).toHaveAttribute(
        "href",
        "/hubs/sao-bras/bicicletas",
      );
    });

    it("aberta diretamente, uma falha ao carregar mostra a mensagem", async () => {
      stubDirect(() => problem(500, {}));
      renderDirect();

      expect(await screen.findByRole("alert")).toHaveTextContent(
        "Não foi possível carregar a bicicleta. Tente novamente dentro de momentos.",
      );
      expect(screen.getByRole("heading", { level: 1, name: "Reservar bicicleta" })).toBeInTheDocument();
      expect(screen.getByRole("link", { name: "Ver bicicletas disponíveis" })).toBeInTheDocument();
    });

    it("aberta diretamente, sem sessão vai para o login", async () => {
      stubDirect(() => problem(401, {}));
      renderDirect();

      expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
      await waitFor(() => expect(readSession()).toBeNull());
    });
  });

  it("vinda da pesquisa, não volta a pedir a bicicleta", async () => {
    const fetchMock = stubBookings(TERMS, () => Response.json(BOOKING, { status: 201 }));
    renderReserve();

    await screen.findByRole("button", { name: "Confirmar reserva" });

    expect(fetchMock.mock.calls.filter(([url]) => String(url).startsWith("/api/hubs/"))).toHaveLength(0);
  });

  it("Voltar regressa à lista do hub sem reservar", async () => {
    const fetchMock = stubBookings(TERMS, () => Response.json(BOOKING, { status: 201 }));
    renderReserve();

    await userEvent.click(await screen.findByRole("button", { name: "Voltar" }));

    expect(await screen.findByRole("heading", { name: "Bicicletas disponíveis" })).toBeInTheDocument();
    expect(posts(fetchMock)).toHaveLength(0);
  });
});
