import type { Alert } from "../src/api/alerts.ts";
import type { Booking, BookingTerms } from "../src/api/bookings.ts";
import type { Contract, ContractHistoryEntry } from "../src/api/contract.ts";
import type { FleetVehicle } from "../src/api/fleet.ts";
import type { MyStay } from "../src/api/guests.ts";
import type { BusinessMetrics, TechnicalMetrics } from "../src/api/metrics.ts";
import type { Location } from "../src/api/locations.ts";
import type { HubRoute } from "../src/api/route.ts";
import type { StaffAccount, StaffRole } from "../src/api/staff.ts";
import type { Technician, Ticket } from "../src/api/tickets.ts";
import type { Trip, TripInProgress } from "../src/api/trips.ts";
import type { AvailableVehicle } from "../src/api/vehicles.ts";
import type { GuestSession } from "../src/auth/session.ts";

export const CONTAS: Record<StaffRole, StaffAccount> = {
  ADMINISTRATOR: {
    id: "a1",
    email: "ana@marazul.test",
    displayName: "Ana Teixeira",
    role: "ADMINISTRATOR",
    active: true,
  },
  COORDINATOR: {
    id: "r1",
    email: "rui@marazul.test",
    displayName: "Rui Sampaio",
    role: "COORDINATOR",
    active: true,
  },
  TECHNICIAN: {
    id: "t1",
    email: "tiago@marazul.test",
    displayName: "Tiago Marques",
    role: "TECHNICIAN",
    active: true,
  },
  CLIENT_MANAGER: {
    id: "h1",
    email: "helena@marazul.test",
    displayName: "Helena Quaresma",
    role: "CLIENT_MANAGER",
    active: true,
  },
};

const DUAS_HORAS_MS = 2 * 60 * 60 * 1000;

export function sessaoDoHospede(agora: Date): GuestSession {
  return {
    token: "lighthouse-token",
    guestId: "g1",
    name: "Marta Ferreira",
    expiresAt: new Date(agora.getTime() + DUAS_HORAS_MS).toISOString(),
  };
}

function bicicleta(
  code: string,
  status: FleetVehicle["status"],
  battery: number | null,
  hub: string,
): FleetVehicle {
  return {
    id: code,
    code,
    type: "E_BIKE",
    baseHubCode: hub,
    status,
    batteryPercentage: battery,
    lastReadingAt: battery === null ? null : "2026-11-20T14:31:07Z",
  };
}

const FROTA: FleetVehicle[] = [
  bicicleta("B-03", "AVAILABLE", 80, "hotel-alvina-mar"),
  bicicleta("B-05", "AVAILABLE", 24, "hotel-alvina-mar"),
  bicicleta("B-06", "AVAILABLE", 25, "praia-da-ribeira"),
  bicicleta("B-09", "RESERVED", 70, "praia-da-ribeira"),
  bicicleta("B-11", "IN_USE", 50, "sao-bras"),
  bicicleta("B-17", "MAINTENANCE", 60, "sao-bras"),
  bicicleta("B-33", "DISABLED", null, "sao-bras"),
];

function hub(code: string, name: string, latitude: number, longitude: number): Location {
  return { code, name, kind: "HUB", latitude, longitude, docks: 20, freeDocks: 18, acceptsReturns: true };
}

const LOCAIS: Location[] = [
  hub("hotel-alvina-mar", "Hotel Alvina Mar", 37.0894, -8.2475),
  hub("praia-da-ribeira", "Praia da Ribeira", 37.0861, -8.2562),
  hub("sao-bras", "São Brás", 37.105, -8.23),
  {
    code: "miradouro-costa-norte",
    name: "Miradouro da Costa Norte",
    kind: "POINT_OF_INTEREST",
    latitude: 37.13,
    longitude: -8.29,
    docks: 0,
    freeDocks: 0,
    acceptsReturns: false,
  },
];

const CONTRATO: Contract = {
  version: 1,
  effectiveFrom: "1970-01-01T00:00:00Z",
  unlockFeeCents: 100,
  perMinuteCents: 5,
  depositCents: 2500,
  surchargePerMinuteCents: 10,
  surchargeToleranceMinutes: 5,
  surchargeCapCents: 2500,
  slaCriticalHours: 4,
  slaNormalHours: 24,
  slaPlannedHours: 72,
  minimumBatteryPercentage: 25,
  pickupWindowMinutes: 15,
  maxDurationMinutes: 240,
  minimumAge: 16,
  adultAge: 18,
  returnDeadline: "18:00",
  roundTripSpeedKmh: 15,
};

const HISTORICO_CONTRATO: ContractHistoryEntry[] = [
  {
    version: 1,
    effectiveFrom: "1970-01-01T00:00:00Z",
    publishedAt: "1970-01-01T00:00:00Z",
    author: null,
    changes: [],
    contract: CONTRATO,
  },
];

const METRICAS: TechnicalMetrics = {
  requests: 1200,
  latencyP95Millis: 180,
  serverErrorPercent: 2.5,
  telemetryDelayP95Seconds: 4,
  serverErrorsAboveLimit: true,
  telemetryDelayAboveLimit: false,
};

const INDICADORES: BusinessMetrics = {
  from: "2026-11-01",
  to: "2026-11-30",
  days: 30,
  uses: 1230,
  usesPerDay: 41,
  ticketsClosed: 19,
  ticketsOnTime: 18,
  ticketsOnTimePercent: 94.7,
};

const BICICLETAS_DO_HUB: AvailableVehicle[] = [
  { id: "B-30", code: "B-30", type: "CARGO", batteryPercentage: 90 },
  { id: "B-03", code: "B-03", type: "E_BIKE", batteryPercentage: 80 },
];

const PERCURSO: HubRoute = {
  origin: "sao-bras",
  destination: "hotel-alvina-mar",
  known: true,
  consumptionPp: 12,
  requiredBatteryPercentage: 40,
};

const CONDICOES: BookingTerms = { depositCents: 2500, pickupWindowMinutes: 15, maxDurationMinutes: 240 };

const RESERVA: Booking = {
  id: "r-1",
  vehicleId: "B-03",
  vehicleCode: "B-03",
  hubId: "sao-bras",
  status: "RESERVED",
  startsAt: "2999-12-05T10:00:00Z",
  expiresAt: "2999-12-05T10:15:00Z",
  endsAt: "2999-12-05T14:00:00Z",
  depositCents: 2500,
  cancelledAt: null,
};

// Como na demonstração do manual: o aviso só existe para destinos sem hub.
const VIAGEM: Trip = {
  id: "t-1",
  reservationId: "r-1",
  vehicleId: "B-03",
  vehicleCode: "B-03",
  startedAt: "2026-11-20T10:05:00Z",
  originHubCode: "hotel-alvina-mar",
  destinationCode: "miradouro-costa-norte",
  returnRequiredPercentage: 24.3,
  returnWarning: { issuedAt: "2026-11-20T11:40:00Z", batteryPercentage: 24 },
};

// Viagem já terminada com um encargo por regularizar: o /historico mostra o aviso e a etiqueta «Encargo pendente».
const VIAGEM_TERMINADA_COM_PENDENTE: Trip = {
  id: "t-0",
  reservationId: "r-0",
  vehicleId: "B-04",
  vehicleCode: "B-04",
  startedAt: "2026-11-19T10:00:00Z",
  originHubCode: "sao-bras",
  destinationCode: "hotel-alvina-mar",
  returnRequiredPercentage: null,
  returnWarning: null,
  tripReturn: {
    tripId: "t-0",
    hubCode: "hotel-alvina-mar",
    startedAt: "2026-11-19T10:00:00Z",
    endedAt: "2026-11-19T11:05:00Z",
    durationSeconds: 3900,
    contractVersion: 1,
    chargedMinutes: 65,
    unlockFeeCents: 100,
    timeCents: 325,
    surchargeMinutes: 20,
    surchargeCents: 200,
    chargeCents: 625,
  },
  status: "FINISHED",
  durationSeconds: 3900,
  chargedMinutes: 65,
  unlockFeeCents: 100,
  timeCents: 325,
  surchargeMinutes: 20,
  surchargeCents: 200,
  chargeCents: 625,
  pendingCents: 625,
};

const SESSAO_DO_HOSPEDE: Omit<GuestSession, "token"> = {
  guestId: "g1",
  name: "Marta Ferreira",
  expiresAt: "2999-01-01T00:00:00Z",
};

const ESTADIA: MyStay = {
  me: { id: "g1", adult: true },
  occupants: [
    {
      id: "g2",
      name: "Leonor Ferreira",
      minor: true,
      canBeAuthorized: true,
      tooYoung: false,
      authorized: false,
    },
  ],
};

const BILHETES: Ticket[] = [
  {
    id: "t-1",
    vehicleCode: "B-17",
    severity: "CRITICAL",
    description: "Travão traseiro sem resposta",
    openedAt: "2026-11-20T09:00:00Z",
    deadline: "2026-11-20T13:00:00Z",
    state: "OPEN",
    overdue: false,
    assignee: { id: "t2", name: "Nídia Tavares" },
  },
  {
    id: "t-2",
    vehicleCode: "B-05",
    severity: "NORMAL",
    description: "Pedal solto",
    openedAt: "2026-11-20T10:00:00Z",
    deadline: "2026-11-21T10:00:00Z",
    state: "OPEN",
    overdue: false,
    assignee: null,
  },
];

const TECNICOS: Technician[] = [
  { id: "t3", name: "Bruno Reis" },
  { id: "t2", name: "Nídia Tavares" },
];

const MEUS_BILHETES: Ticket[] = [
  {
    id: "t-1",
    vehicleCode: "B-17",
    severity: "CRITICAL",
    description: "Travão traseiro sem resposta",
    openedAt: "2026-11-20T09:00:00Z",
    deadline: "2026-11-20T13:00:00Z",
    state: "OPEN",
    overdue: true,
    assignee: { id: "t2", name: "Nídia Tavares" },
  },
  {
    id: "t-3",
    vehicleCode: "B-09",
    severity: "NORMAL",
    description: "Campainha partida",
    openedAt: "2026-11-20T11:00:00Z",
    deadline: "2999-11-21T11:00:00Z",
    state: "OPEN",
    overdue: false,
    assignee: { id: "t2", name: "Nídia Tavares" },
  },
];

const VIAGENS_EM_CURSO: TripInProgress[] = [
  {
    id: "t-1",
    vehicleCode: "B-17",
    originHubCode: "sao-bras",
    destinationCode: null,
    startedAt: "2026-11-20T08:00:00Z",
    elapsedSeconds: 36_000,
  },
];

const ALERTAS: Alert[] = [
  {
    id: "al-1",
    vehicleCode: "B-17",
    hubId: "sao-bras",
    severity: "CRITICAL",
    detectedAt: "2026-11-20T14:31:07Z",
    acknowledgedBy: null,
    acknowledgedAt: null,
  },
];

const RESPOSTAS_GET: Record<string, unknown> = {
  "/actuator/health": { status: "UP" },
  "/api/locations": LOCAIS,
  "/api/vehicles": FROTA,
  "/api/vehicles/low-battery-threshold": { minimumBatteryPercentage: 25 },
  "/api/contract": CONTRATO,
  "/api/contract/versions": HISTORICO_CONTRATO,
  "/api/metrics/technical": METRICAS,
  "/api/metrics/business": INDICADORES,
  "/api/auth/staff": Object.values(CONTAS),
  "/api/hubs/sao-bras/vehicles": BICICLETAS_DO_HUB,
  "/api/hubs/sao-bras/percurso": PERCURSO,
  "/api/bookings/terms": CONDICOES,
  "/api/bookings/mine": [RESERVA],
  "/api/bookings/r-1": RESERVA,
  "/api/guests/me/stay": ESTADIA,
  "/api/trips": [VIAGEM, VIAGEM_TERMINADA_COM_PENDENTE],
  "/api/trips/t-1": VIAGEM,
  "/api/trips/in-progress": VIAGENS_EM_CURSO,
  "/api/charges": { charges: [], pendingCents: 0 },
  "/api/auth/guest/session": SESSAO_DO_HOSPEDE,
  "/api/tickets": BILHETES,
  "/api/tickets/mine": MEUS_BILHETES,
  "/api/tickets/technicians": TECNICOS,
  "/api/alerts": ALERTAS,
};

/** Resposta simulada para a API; `null` quer dizer que o pedido não está simulado. */
export function respostaSimulada(
  metodo: string,
  caminho: string,
  papel: StaffRole | null,
): { estado: number; corpo: unknown } | null {
  const pathname = caminho.split("?")[0];
  if (metodo !== "GET") {
    return null;
  }
  if (pathname === "/api/auth/session") {
    return papel === null ? { estado: 401, corpo: { status: 401 } } : { estado: 200, corpo: CONTAS[papel] };
  }
  const corpo = RESPOSTAS_GET[pathname];
  return corpo === undefined ? null : { estado: 200, corpo };
}
