import { act, fireEvent, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { callTo, fakeApi, problem, renderAt } from "../test/fakeApi";
import { HUB, MARTA_BOOKING, signInAsMarta } from "../test/bookingFixtures";
import { todayInLisbon } from "../time/lisbon";

const RESERVE_PATH = `/hubs/${HUB}/bicicletas/v17/reservar-mais-tarde`;
const ERROR_FALLBACK = "Não foi possível reservar. Tente novamente dentro de momentos.";

function conflict(status: number, rule: string, detail?: string) {
  return new Response(JSON.stringify({ status, rule, detail }), {
    status,
    headers: { "Content-Type": "application/problem+json" },
  });
}

async function submitFor(day: string, time: string) {
  fireEvent.change(await screen.findByLabelText("Dia"), { target: { value: day } });
  fireEvent.change(screen.getByLabelText("Hora"), { target: { value: time } });
  await userEvent.click(screen.getByRole("button", { name: "Confirmar reserva" }));
}

beforeEach(signInAsMarta);
afterEach(() => {
  vi.unstubAllGlobals();
  sessionStorage.clear();
});

describe("ScheduleReservePage", () => {
  it("mostra o hub, os campos Dia e Hora e o pagamento simulado", async () => {
    fakeApi({});
    renderAt(RESERVE_PATH);

    expect(
      await screen.findByRole("heading", { level: 1, name: "Reservar para mais tarde" }),
    ).toBeInTheDocument();
    expect(screen.getByText("Hotel Alvina Mar")).toBeInTheDocument();
    expect(screen.getByLabelText("Dia")).toHaveAttribute("type", "date");
    expect(screen.getByLabelText("Hora")).toHaveAttribute("type", "time");
    expect(screen.getByText("Pagamento da caução simulado (cartão de demonstração)")).toBeInTheDocument();
  });

  it("o dia mínimo é hoje em Lisboa", async () => {
    fakeApi({});
    renderAt(RESERVE_PATH);

    expect(await screen.findByLabelText("Dia")).toHaveAttribute("min", todayInLisbon(new Date()));
  });

  it("envia o início em UTC e mostra a confirmação com o intervalo e a caução", async () => {
    const fetchMock = fakeApi({ "POST /api/bookings": () => Response.json(MARTA_BOOKING, { status: 201 }) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    expect(await screen.findByText("Reserva confirmada.")).toBeInTheDocument();
    expect(
      screen.getByText("A bicicleta B-17 fica reservada das 10:00 às 14:00 de 05/12."),
    ).toBeInTheDocument();
    expect(screen.getByText("Caução de 25,00 € pré-autorizada.")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: "Ver as minhas reservas" })).toHaveAttribute("href", "/reservas");
    const body = JSON.parse(callTo(fetchMock, "POST", "/api/bookings")?.body as string);
    expect(body).toEqual({
      vehicleId: "v17",
      startsAt: "2999-12-05T10:00:00.000Z",
      paymentMethod: "tok_visa",
    });
  });

  it("converte a hora de verão de Lisboa para UTC", async () => {
    const fetchMock = fakeApi({ "POST /api/bookings": () => Response.json(MARTA_BOOKING, { status: 201 }) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-07-15", "10:00");

    await screen.findByText("Reserva confirmada.");
    const body = JSON.parse(callTo(fetchMock, "POST", "/api/bookings")?.body as string);
    expect(body.startsAt).toBe("2999-07-15T09:00:00.000Z");
  });

  it("mostra A reservar… e desativa o botão enquanto espera", async () => {
    let release: (response: Response) => void = () => undefined;
    fakeApi({ "POST /api/bookings": () => new Promise<Response>((resolve) => (release = resolve)) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    expect(await screen.findByRole("button", { name: "A reservar…" })).toBeDisabled();
    await act(async () => release(Response.json(MARTA_BOOKING, { status: 201 })));
    expect(await screen.findByText("Reserva confirmada.")).toBeInTheDocument();
  });

  it("a confirmação recebe o foco", async () => {
    fakeApi({ "POST /api/bookings": () => Response.json(MARTA_BOOKING, { status: 201 }) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    expect(await screen.findByRole("heading", { name: "Reserva confirmada." })).toHaveFocus();
  });

  it("sem dia ou hora não envia o pedido e pede um dia e uma hora no futuro", async () => {
    const fetchMock = fakeApi({});
    renderAt(RESERVE_PATH);

    await userEvent.click(await screen.findByRole("button", { name: "Confirmar reserva" }));

    expect(await screen.findByRole("alert")).toHaveTextContent("Escolha um dia e uma hora no futuro.");
    expect(callTo(fetchMock, "POST", "/api/bookings")).toBeUndefined();
  });

  it.each([
    [
      409,
      "BR7",
      undefined,
      "Esta bicicleta já está reservada nesse período. Escolha outra hora ou outra bicicleta.",
    ],
    [422, "BR8", undefined, "Já tem uma reserva ativa. Cancele-a antes de fazer outra."],
    [422, "BR9", undefined, "A pré-autorização da caução foi recusada."],
    [422, "BR1", undefined, "Esta bicicleta deixou de estar disponível para reserva."],
    [422, "BR13", "O código da estadia já não é válido.", "O código da estadia já não é válido."],
    [422, "BR14", "A reserva ultrapassa a estadia.", "A reserva ultrapassa a estadia."],
  ])("o erro %i %s é traduzido", async (status, rule, detail, message) => {
    fakeApi({ "POST /api/bookings": () => conflict(status, rule, detail) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    const alert = await screen.findByRole("alert");
    expect(alert).toHaveTextContent(message);
    expect(alert).toHaveFocus();
    expect(screen.getByRole("button", { name: "Confirmar reserva" })).toBeEnabled();
  });

  it("o erro 400 pede um dia e uma hora no futuro", async () => {
    fakeApi({ "POST /api/bookings": () => problem(400) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    expect(await screen.findByRole("alert")).toHaveTextContent("Escolha um dia e uma hora no futuro.");
  });

  it.each([[401], [403], [500]])("o erro %i mostra a mensagem genérica", async (status) => {
    fakeApi({ "POST /api/bookings": () => problem(status) });
    renderAt(RESERVE_PATH);

    await submitFor("2999-12-05", "10:00");

    expect(await screen.findByRole("alert")).toHaveTextContent(ERROR_FALLBACK);
  });

  it("sem sessão de hóspede reencaminha para a entrada", async () => {
    sessionStorage.clear();
    fakeApi({});
    renderAt(RESERVE_PATH);

    expect(await screen.findByRole("heading", { name: "Entrar" })).toBeInTheDocument();
  });
});
