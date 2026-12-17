import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { readSession, saveSession } from "../auth/session";
import { MARTA_BOOKING, OPEN_WINDOW_BOOKING } from "../test/bookingFixtures";
import { apiCalls } from "../test/mockApi";
import {
  json,
  LOCATIONS,
  MIRADOURO,
  problemReply,
  SAO_BRAS,
  stubRoutes,
  TRIP_TO_MIRADOURO,
} from "../test/tripFixtures";

const RESERVATION = MARTA_BOOKING.id;
const BOOKING_ROUTE = `GET /api/bookings/${RESERVATION}`;

function renderUnlock() {
  render(
    <MemoryRouter initialEntries={[`/reservas/${RESERVATION}/desbloquear`]}>
      <App />
    </MemoryRouter>,
  );
}

function stubUnlock(unlockReply = json(TRIP_TO_MIRADOURO, 201)) {
  return stubRoutes({
    [BOOKING_ROUTE]: [json({ ...OPEN_WINDOW_BOOKING, id: RESERVATION })],
    "GET /api/locations": [json(LOCATIONS)],
    "POST /api/trips": [unlockReply],
    [`GET /api/trips/${TRIP_TO_MIRADOURO.id}`]: [json(TRIP_TO_MIRADOURO)],
  });
}

async function chooseAndUnlock(destination = MIRADOURO.code) {
  await userEvent.selectOptions(await screen.findByLabelText("Para onde vai?"), destination);
  await userEvent.click(screen.getByRole("button", { name: "Desbloquear bicicleta" }));
}

beforeEach(() => {
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => vi.unstubAllGlobals());

describe("UnlockPage: disponibilidade da ação", () => {
  async function open(booking: object) {
    stubRoutes({ [BOOKING_ROUTE]: [json(booking)], "GET /api/locations": [json(LOCATIONS)] });
    renderUnlock();
  }

  it.each([
    [{ ...OPEN_WINDOW_BOOKING, id: RESERVATION, status: "CANCELLED" }, /já não pode ser desbloqueada/],
    [{ ...OPEN_WINDOW_BOOKING, id: RESERVATION, status: "COMPLETED" }, /já não pode ser desbloqueada/],
    [{ ...OPEN_WINDOW_BOOKING, id: RESERVATION, status: "CONVERTED" }, /viagem desta reserva já começou/],
  ])("não oferece desbloquear quando a reserva não o permite (%#)", async (booking, message) => {
    await open(booking);

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(screen.queryByRole("button", { name: "Desbloquear bicicleta" })).not.toBeInTheDocument();
  });

  it("sem as condições atuais não apresenta o prazo original como garantia", async () => {
    stubUnlock();
    renderUnlock();

    expect(await screen.findByLabelText("Para onde vai?")).toBeInTheDocument();
    expect(screen.queryByText(/levante a bicicleta até/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/15 minutos/)).not.toBeInTheDocument();
  });
});

describe("UnlockPage: janela do contrato em vigor", () => {
  const STARTED = { ...MARTA_BOOKING, startsAt: "2026-11-20T09:00:00Z", expiresAt: "2026-11-20T09:15:00Z" };

  afterEach(() => vi.useRealTimers());

  function stubAt(iso: string, minutes: number | null, booking: object = STARTED) {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date(iso) });
    return stubRoutes({
      [BOOKING_ROUTE]: [json(booking)],
      "GET /api/bookings/terms": [
        minutes === null
          ? problemReply(500)
          : json({ depositCents: 2500, pickupWindowMinutes: minutes, maxDurationMinutes: 240 }),
      ],
      "GET /api/locations": [json(LOCATIONS)],
      "POST /api/trips": [json(TRIP_TO_MIRADOURO, 201)],
      [`GET /api/trips/${TRIP_TO_MIRADOURO.id}`]: [json(TRIP_TO_MIRADOURO)],
    });
  }

  it("contrato alargado para 20 minutos: ao minuto 16 a janela está aberta e o desbloqueio é enviado", async () => {
    const fetchMock = stubAt("2026-11-20T09:16:00Z", 20);
    renderUnlock();

    expect(await screen.findByText(/levante a bicicleta até 09:20/)).toBeInTheDocument();
    expect(screen.getByText("04:00")).toBeInTheDocument();
    await chooseAndUnlock();

    expect(apiCalls(fetchMock).some(([, init]) => init.method === "POST")).toBe(true);
  });

  it("contrato reduzido para 10 minutos: o relógio indica fim, mas a tentativa continua disponível", async () => {
    const fetchMock = stubAt("2026-11-20T09:12:00Z", 10);
    renderUnlock();

    expect(await screen.findByText(/o prazo de levantamento terminou às 09:10/)).toBeInTheDocument();
    await chooseAndUnlock();

    expect(apiCalls(fetchMock).some(([, init]) => init.method === "POST")).toBe(true);
  });

  it("relógio do browser antes do início: avisa mas permite tentar", async () => {
    const fetchMock = stubAt("2026-11-20T08:50:00Z", 15);
    renderUnlock();

    expect(await screen.findByText(/o levantamento só abre a 20\/11 às 09:00/)).toBeInTheDocument();
    await chooseAndUnlock();

    expect(apiCalls(fetchMock).some(([, init]) => init.method === "POST")).toBe(true);
  });

  it("o limite exato ainda conta como aberto e um segundo depois como terminado", async () => {
    stubAt("2026-11-20T09:15:00Z", 15);
    renderUnlock();
    expect(await screen.findByText("00:00")).toBeInTheDocument();
    expect(screen.queryByText(/o prazo de levantamento terminou/)).not.toBeInTheDocument();
    vi.unstubAllGlobals();

    stubAt("2026-11-20T09:15:01Z", 15);
    renderUnlock();
    expect(await screen.findAllByText(/o prazo de levantamento terminou às 09:15/)).not.toHaveLength(0);
  });

  it("sem condições atuais mantém a tentativa e não mostra hora limite", async () => {
    stubAt("2026-11-20T09:30:00Z", null);
    renderUnlock();

    expect(await screen.findByLabelText("Para onde vai?")).toBeInTheDocument();
    expect(screen.queryByText(/levante a bicicleta até/i)).not.toBeInTheDocument();
    expect(screen.queryByText(/terminou às/)).not.toBeInTheDocument();
  });

  it("BR6 do servidor mostra o detalhe e, se a reserva deixou de estar ativa, retira a ação", async () => {
    vi.useFakeTimers({ toFake: ["Date"], now: new Date("2026-11-20T09:05:00Z") });
    const fetchMock = stubRoutes({
      [BOOKING_ROUTE]: [json(STARTED), json({ ...STARTED, status: "EXPIRED" })],
      "GET /api/bookings/terms": [
        json({ depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 }),
      ],
      "GET /api/locations": [json(LOCATIONS)],
      "POST /api/trips": [problemReply(422, { rule: "BR6", detail: "A janela de levantamento terminou." })],
    });
    renderUnlock();

    await chooseAndUnlock();

    expect(await screen.findByText("Esta reserva já não pode ser desbloqueada.")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Desbloquear bicicleta" })).not.toBeInTheDocument();
    expect(screen.queryByText(/levante a bicicleta até/)).not.toBeInTheDocument();
    expect(screen.queryByText(/faltam/)).not.toBeInTheDocument();
    expect(apiCalls(fetchMock).filter(([url]) => url === `/api/bookings/${RESERVATION}`)).toHaveLength(2);
  });
});

describe("UnlockPage", () => {
  it("lista os destinos sem o hub da reserva e marca os pontos sem hub", async () => {
    stubUnlock();
    renderUnlock();

    const select = await screen.findByLabelText("Para onde vai?");
    const options = within(select)
      .getAllByRole("option")
      .map((option) => option.textContent);

    expect(options).toEqual(["Escolha um destino", SAO_BRAS.name, `${MIRADOURO.name} (sem hub)`]);
  });

  it("torna o destino obrigatório e não envia o pedido sem destino", async () => {
    const fetchMock = stubUnlock();
    renderUnlock();

    expect(await screen.findByLabelText("Para onde vai?")).toBeRequired();
    await userEvent.click(screen.getByRole("button", { name: "Desbloquear bicicleta" }));

    expect(apiCalls(fetchMock).some(([, init]) => init.method === "POST")).toBe(false);
  });

  it("envia a reserva e o destino, sem o hóspede, e navega para a viagem", async () => {
    const fetchMock = stubUnlock();
    renderUnlock();

    await chooseAndUnlock();

    const [, init] = apiCalls(fetchMock).find(([, call]) => call.method === "POST") as [string, RequestInit];
    expect(JSON.parse(init.body as string)).toEqual({
      reservationId: RESERVATION,
      destinationCode: MIRADOURO.code,
    });
    expect(await screen.findByRole("heading", { level: 1, name: "Viagem em curso" })).toBeInTheDocument();
  });

  it.each([
    [400, {}, "Escolha um destino da lista."],
    [422, { rule: "BR6" }, "O prazo de levantamento desta reserva terminou. Faça uma nova reserva."],
    [
      422,
      { rule: "BR5" },
      "O regresso previsto passa a hora-limite. Escolha um destino mais perto ou volte noutro dia.",
    ],
    [403, {}, "Esta reserva pertence a outro hóspede."],
    [404, {}, "Não encontrámos esta reserva, ou ela já foi desbloqueada."],
    [500, {}, "Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos."],
  ])("mostra a mensagem certa para a resposta %i", async (status, body, message) => {
    stubUnlock(problemReply(status, body));
    renderUnlock();

    await chooseAndUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
  });

  it("mostra o texto do servidor quando recusa o desbloqueio antes de a janela abrir", async () => {
    const detail = "A janela de levantamento abre a 01/12 às 15:02. Tente novamente a essa hora.";
    stubUnlock(problemReply(422, { rule: "BR6", detail }));
    renderUnlock();

    await chooseAndUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(detail);
  });

  it("mostra a hora do regresso e a hora-limite enviadas pelo servidor quando recusa com a BR5", async () => {
    const detail = "O regresso previsto às 18:01 passa a hora-limite das 18:00.";
    stubUnlock(problemReply(422, { rule: "BR5", detail }));
    renderUnlock();

    await chooseAndUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(detail);
  });

  it("mostra uma mensagem genérica quando não há ligação ao desbloquear", async () => {
    stubUnlock(() => Promise.reject(new TypeError("Failed to fetch")));
    renderUnlock();

    await chooseAndUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível desbloquear a bicicleta.");
  });

  it("desativa o botão enquanto o pedido está a decorrer", async () => {
    stubUnlock(() => new Promise<Response>(() => {}));
    renderUnlock();

    await chooseAndUnlock();

    expect(screen.getByRole("button", { name: "A desbloquear…" })).toBeDisabled();
  });

  it("mostra o estado de carregamento dos destinos", () => {
    stubRoutes({
      [BOOKING_ROUTE]: [() => new Promise<Response>(() => {})],
      "GET /api/locations": [json(LOCATIONS)],
    });
    renderUnlock();

    expect(screen.getByRole("status")).toHaveTextContent("A carregar os destinos…");
  });

  it("avisa quando os destinos não carregam", async () => {
    stubRoutes({ [BOOKING_ROUTE]: [problemReply(500)], "GET /api/locations": [json(LOCATIONS)] });
    renderUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar os destinos. Tente novamente dentro de momentos.",
    );
  });

  it("mostra a mensagem da reserva inexistente quando a reserva não é encontrada", async () => {
    stubRoutes({ [BOOKING_ROUTE]: [problemReply(404)], "GET /api/locations": [json(LOCATIONS)] });
    renderUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não encontrámos esta reserva, ou ela já foi desbloqueada.",
    );
    expect(screen.queryByLabelText("Para onde vai?")).not.toBeInTheDocument();
  });

  it("limpa a sessão e vai para o login quando a sessão expirou ao carregar a reserva", async () => {
    stubRoutes({ [BOOKING_ROUTE]: [problemReply(401)], "GET /api/locations": [json(LOCATIONS)] });
    renderUnlock();

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
    await waitFor(() => expect(readSession()).toBeNull());
  });

  it("mantém a mensagem de tentar de novo quando os destinos não carregam por falha de rede", async () => {
    stubRoutes({
      [BOOKING_ROUTE]: [() => Promise.reject(new TypeError("Failed to fetch"))],
      "GET /api/locations": [json(LOCATIONS)],
    });
    renderUnlock();

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível carregar os destinos. Tente novamente dentro de momentos.",
    );
  });

  it("não pede a identificação do hóspede", async () => {
    stubUnlock();
    renderUnlock();

    await screen.findByLabelText("Para onde vai?");

    expect(screen.queryByLabelText(/identificação do hóspede/i)).not.toBeInTheDocument();
  });
});
