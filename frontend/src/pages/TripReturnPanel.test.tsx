import { act, fireEvent, render, screen, within } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { App } from "../App";
import { saveSession } from "../auth/session";
import {
  ALVINA,
  json,
  problemReply,
  RETURN_AFTER_TEN_HOURS,
  RETURN_AT_ALVINA,
  RETURN_LOCATIONS,
  SAO_BRAS,
  stubRoutes,
  TRIP_TO_MIRADOURO,
} from "../test/tripFixtures";
import { formatDuration } from "./TripReturnPanel";
import { TRIP_REFRESH_MS } from "./TripPage";

const TRIP_ROUTE = `GET /api/trips/${TRIP_TO_MIRADOURO.id}`;
const RETURN_ROUTE = `POST /api/trips/${TRIP_TO_MIRADOURO.id}/return`;

function filledAlerts(): HTMLElement[] {
  return screen.queryAllByRole("alert").filter((element) => element.textContent !== "");
}

function renderTrip() {
  return render(
    <MemoryRouter initialEntries={[`/viagens/${TRIP_TO_MIRADOURO.id}`]}>
      <App />
    </MemoryRouter>,
  );
}

async function tick(ms = 0) {
  await act(async () => {
    await vi.advanceTimersByTimeAsync(ms);
  });
}

async function giveBackAt(hubCode: string) {
  fireEvent.change(screen.getByLabelText("Em que hub vai deixar a bicicleta?"), {
    target: { value: hubCode },
  });
  fireEvent.click(screen.getByRole("button", { name: "Devolver a bicicleta" }));
  await tick();
}

function returnBodies(fetchMock: ReturnType<typeof stubRoutes>) {
  return fetchMock.mock.calls
    .filter(([url, init]) => url === "/api/trips/t1/return" && init?.method === "POST")
    .map(([, init]) => JSON.parse(init?.body as string) as { hubCode: string });
}

beforeEach(() => {
  vi.useFakeTimers();
  sessionStorage.clear();
  saveSession({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
});
afterEach(() => {
  vi.useRealTimers();
  vi.unstubAllGlobals();
});

describe("formatação da duração", () => {
  it("escreve a duração em minutos e segundos", () => {
    expect(formatDuration(1800)).toBe("30 min 00 s");
    expect(formatDuration(1801)).toBe("30 min 01 s");
  });
});

describe("Devolver a bicicleta", () => {
  it("lista só os hubs, com as docas livres", async () => {
    stubRoutes({ [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)], "GET /api/locations": [json(RETURN_LOCATIONS)] });
    renderTrip();
    await tick();

    const select = screen.getByLabelText("Em que hub vai deixar a bicicleta?");
    const options = within(select)
      .getAllByRole("option")
      .map((option) => option.textContent);
    expect(options).toEqual([
      "Escolha um hub",
      "Hotel Alvina Mar (6 docas livres)",
      "Praia da Ribeira (0 docas livres)",
      "São Brás (4 docas livres)",
    ]);
    expect(screen.getByRole("heading", { level: 2, name: "Devolver a bicicleta" })).toBeInTheDocument();
  });

  it("termina a viagem, mostra o encargo e deixa de consultar", async () => {
    const fetchMock = stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [json(RETURN_AT_ALVINA)],
    });
    renderTrip();
    await tick();

    await giveBackAt(ALVINA.code);

    expect(screen.getByRole("heading", { level: 1, name: "Viagem terminada" })).toHaveFocus();
    expect(screen.getByRole("status")).toHaveTextContent("A viagem terminou às 15:47.");
    expect(
      screen.getByText("Devolveu a bicicleta em Hotel Alvina Mar ao fim de 30 min 00 s."),
    ).toBeInTheDocument();
    const charge = screen.getByRole("heading", { level: 2, name: "Encargo da viagem" })
      .parentElement as HTMLElement;
    expect(charge).toHaveTextContent("Desbloqueio1,00 €");
    expect(charge).toHaveTextContent("Tempo (30 minutos iniciados)1,50 €");
    expect(charge).toHaveTextContent("Sobretaxa0,00 €");
    expect(charge).toHaveTextContent("Total2,50 €");
    expect(charge).toHaveTextContent("Caução pré-autorizada25,00 €");
    expect(charge).toHaveTextContent("Capturado da caução2,50 €");
    expect(charge).toHaveTextContent("Caução libertada22,50 €");
    expect(charge).not.toHaveTextContent("Cobrado à parte");
    expect(charge).not.toHaveTextContent("Pendente");
    expect(returnBodies(fetchMock)).toEqual([{ hubCode: ALVINA.code }]);
    const before = fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1").length;

    await tick(TRIP_REFRESH_MS * 3);

    expect(fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1")).toHaveLength(before);
  });

  it("propõe o hub alternativo e devolve lá com um clique", async () => {
    const fetchMock = stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [
        problemReply(422, {
          rule: "BR12",
          detail: "O hub Praia da Ribeira não tem docas livres. O hub São Brás, a 650 m, tem docas livres.",
          alternativeHubCode: SAO_BRAS.code,
          alternativeHubName: SAO_BRAS.name,
          alternativeHubDistanceMeters: 650,
        }),
        json({ ...RETURN_AT_ALVINA, hubCode: SAO_BRAS.code }),
      ],
    });
    renderTrip();
    await tick();

    await giveBackAt("praia-da-ribeira");

    const alert = filledAlerts()[0];
    expect(alert).toHaveTextContent(
      "O hub Praia da Ribeira não tem docas livres. O hub São Brás, a 650 m, tem docas livres.",
    );
    expect(alert.closest("[aria-live]")).toBeNull();
    fireEvent.click(within(alert).getByRole("button", { name: "Devolver em São Brás (a 650 m)" }));
    await tick();

    expect(returnBodies(fetchMock)).toEqual([{ hubCode: "praia-da-ribeira" }, { hubCode: SAO_BRAS.code }]);
    expect(screen.getByText("Devolveu a bicicleta em São Brás ao fim de 30 min 00 s.")).toBeInTheDocument();
  });

  it("sem hub alternativo indica o contacto do operador", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [
        problemReply(422, {
          rule: "BR12",
          detail: "O hub Praia da Ribeira não tem docas livres. Não há outro hub com docas livres perto.",
          operatorContact: "operacoes@marazul.test",
        }),
      ],
    });
    renderTrip();
    await tick();

    await giveBackAt("praia-da-ribeira");

    const alert = filledAlerts()[0];
    expect(alert).toHaveTextContent("Não há outro hub com docas livres perto.");
    expect(within(alert).getByRole("link", { name: "operacoes@marazul.test" })).toHaveAttribute(
      "href",
      "mailto:operacoes@marazul.test",
    );
    expect(within(alert).queryByRole("button")).not.toBeInTheDocument();
    expect(screen.getByRole("heading", { level: 1, name: "Viagem em curso" })).toBeInTheDocument();
  });

  it("explica quando a viagem já tinha sido terminada", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [
        problemReply(409, { rule: "TRIP_ALREADY_RETURNED", detail: "Esta viagem já foi devolvida." }),
      ],
    });
    renderTrip();
    await tick();

    await giveBackAt(ALVINA.code);

    expect(filledAlerts()[0]).toHaveTextContent(
      "Esta viagem já foi terminada. Atualize a página para ver o encargo.",
    );
  });

  it("mostra o erro do servidor e um erro de rede", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [
        problemReply(400, { detail: "Não existe nenhum local com o código x." }),
        () => Promise.reject(new TypeError("Failed to fetch")),
      ],
    });
    renderTrip();
    await tick();

    await giveBackAt(ALVINA.code);
    expect(filledAlerts()[0]).toHaveTextContent("Não existe nenhum local com o código x.");

    await giveBackAt(ALVINA.code);
    expect(filledAlerts()[0]).toHaveTextContent(
      "Não foi possível devolver a bicicleta. Verifique a ligação e tente de novo.",
    );
  });

  it("uma viagem já terminada mostra o encargo sem o formulário", async () => {
    const fetchMock = stubRoutes({
      [TRIP_ROUTE]: [json({ ...TRIP_TO_MIRADOURO, tripReturn: { ...RETURN_AT_ALVINA, chargedMinutes: 1 } })],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    expect(screen.getByRole("heading", { level: 1, name: "Viagem terminada" })).not.toHaveFocus();
    expect(screen.getByText("Tempo (1 minuto iniciado)")).toBeInTheDocument();
    expect(screen.queryByLabelText("Em que hub vai deixar a bicicleta?")).not.toBeInTheDocument();

    await tick(TRIP_REFRESH_MS * 2);

    expect(fetchMock.mock.calls.filter(([url]) => url === "/api/trips/t1")).toHaveLength(1);
  });

  it("se os hubs não carregarem mostra um só alerta e tenta de novo", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [problemReply(500, { detail: "erro" }), json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    const alerts = filledAlerts();
    expect(alerts).toHaveLength(1);
    expect(alerts[0]).toHaveTextContent("Não foi possível carregar os hubs para a devolução.");

    fireEvent.click(within(alerts[0]).getByRole("button", { name: "Tentar de novo" }));
    await tick();

    expect(filledAlerts()).toHaveLength(0);
    expect(screen.getByRole("option", { name: "Hotel Alvina Mar (6 docas livres)" })).toBeInTheDocument();
  });

  it("uma viagem de 10 horas mostra a sobretaxa no limite e os 31,00 € cobrados à parte", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json({ ...TRIP_TO_MIRADOURO, tripReturn: RETURN_AFTER_TEN_HOURS })],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    const charge = screen.getByRole("heading", { level: 2, name: "Encargo da viagem" })
      .parentElement as HTMLElement;
    expect(charge).toHaveTextContent("Sobretaxa (355 minutos além da duração máxima)25,00 €");
    expect(charge).toHaveTextContent("Total56,00 €");
    expect(charge).toHaveTextContent("Capturado da caução25,00 €");
    expect(charge).toHaveTextContent("Caução libertada0,00 €");
    expect(charge).toHaveTextContent("Cobrado à parte31,00 €");
    expect(charge).not.toHaveTextContent("foi recusada");
  });

  it("uma viagem com fecho forçado diz que foi encerrada pelo operador e mostra o encargo até ao fecho", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [
        json({ ...TRIP_TO_MIRADOURO, tripReturn: { ...RETURN_AFTER_TEN_HOURS, hubCode: null } }),
      ],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    const charge = screen.getByRole("heading", { level: 2, name: "Encargo da viagem" })
      .parentElement as HTMLElement;
    expect(charge).toHaveTextContent("A viagem foi encerrada pelo operador ao fim de");
    expect(charge).not.toHaveTextContent("Devolveu a bicicleta");
    expect(charge).toHaveTextContent("Total56,00 €");
  });

  it("uma cobrança à parte recusada fica pendente e a devolução continua registada", async () => {
    const pending = {
      ...RETURN_AFTER_TEN_HOURS,
      settlement: {
        depositCents: 2500,
        capturedCents: 2500,
        releasedCents: 0,
        extraCents: 3100,
        status: "PENDING" as const,
        retrying: false,
      },
    };
    stubRoutes({
      [TRIP_ROUTE]: [json(TRIP_TO_MIRADOURO)],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
      [RETURN_ROUTE]: [json(pending)],
    });
    renderTrip();
    await tick();

    await giveBackAt(ALVINA.code);

    expect(screen.getByRole("heading", { level: 1, name: "Viagem terminada" })).toBeInTheDocument();
    const charge = screen.getByRole("heading", { level: 2, name: "Encargo da viagem" })
      .parentElement as HTMLElement;
    expect(charge).toHaveTextContent("Pendente31,00 €");
    expect(charge).not.toHaveTextContent("Cobrado à parte");
    expect(
      screen.getByText(
        "A cobrança à parte de 31,00 € foi recusada. A devolução ficou registada e o valor fica pendente no seu histórico de encargos.",
      ),
    ).toBeInTheDocument();
  });

  it("enquanto a caução não está liquidada avisa que está a ser processada", async () => {
    stubRoutes({
      [TRIP_ROUTE]: [json({ ...TRIP_TO_MIRADOURO, tripReturn: { ...RETURN_AT_ALVINA, settlement: null } })],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    expect(
      screen.getByText(
        "A liquidação da caução ainda não está disponível. Volte a abrir esta página dentro de momentos; se a mensagem continuar, contacte o operador.",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByText("Caução pré-autorizada")).not.toBeInTheDocument();
  });

  it("uma liquidação que falhou diz que está a ser tentada de novo ou que se deve contactar o operador", async () => {
    const failed = (retrying: boolean) => ({
      ...RETURN_AFTER_TEN_HOURS,
      settlement: {
        depositCents: 2500,
        capturedCents: 2500,
        releasedCents: 0,
        extraCents: 3100,
        status: "FAILED" as const,
        retrying,
      },
    });
    stubRoutes({
      [TRIP_ROUTE]: [json({ ...TRIP_TO_MIRADOURO, tripReturn: failed(true) })],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    const view = renderTrip();
    await tick();

    expect(
      screen.getByText(
        "A liquidação da caução está a ser tentada de novo automaticamente. A devolução já ficou registada; a caução de 25,00 € ainda não foi capturada nem libertada.",
      ),
    ).toBeInTheDocument();
    expect(screen.queryByText("Capturado da caução")).not.toBeInTheDocument();
    view.unmount();

    stubRoutes({
      [TRIP_ROUTE]: [json({ ...TRIP_TO_MIRADOURO, tripReturn: failed(false) })],
      "GET /api/locations": [json(RETURN_LOCATIONS)],
    });
    renderTrip();
    await tick();

    expect(
      screen.getByText(
        "Não foi possível liquidar a caução automaticamente. A devolução ficou registada; contacte o operador.",
      ),
    ).toBeInTheDocument();
  });
});
