import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { type Location, listLocations } from "../api/locations";
import { getTrip, type Trip, type TripReturn } from "../api/trips";
import { clearSession } from "../auth/session";
import { ReturnForm, TripSummary } from "./TripReturnPanel";
import "./TripPage.css";

export const TRIP_REFRESH_MS = 2000;

const REFRESH_FAILED = "Não foi possível atualizar a viagem. A tentar de novo…";

type TripState =
  | { kind: "loading" }
  | { kind: "ready"; trip: Trip; refreshFailed: boolean }
  | { kind: "missing" }
  | { kind: "failed" };

const timeFormat = new Intl.DateTimeFormat("pt-PT", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/Lisbon",
});

const percentFormat = new Intl.NumberFormat("pt-PT", { maximumFractionDigits: 1 });

function formatPercent(value: number): string {
  return `${percentFormat.format(value)} %`;
}

const SECONDS_PER_MINUTE = 60;
const SECONDS_PER_HOUR = 3600;
const MS_PER_SECOND = 1000;

export function formatElapsed(totalSeconds: number): string {
  const seconds = Math.max(0, Math.floor(totalSeconds));
  const hours = Math.floor(seconds / SECONDS_PER_HOUR);
  const minutes = Math.floor((seconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE);
  const rest = seconds % SECONDS_PER_MINUTE;
  const two = (value: number) => String(value).padStart(2, "0");
  return hours > 0 ? `${hours}:${two(minutes)}:${two(rest)}` : `${two(minutes)}:${two(rest)}`;
}

function ElapsedClock({ startedAt }: { startedAt: string }) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), MS_PER_SECOND);
    return () => clearInterval(timer);
  }, []);
  return (
    <time className="trip-clock" dateTime={startedAt}>
      {formatElapsed((now - Date.parse(startedAt)) / MS_PER_SECOND)}
    </time>
  );
}

function useTrip(tripId: string): [TripState, (tripReturn: TripReturn) => void] {
  const navigate = useNavigate();
  const [state, setState] = useState<TripState>({ kind: "loading" });
  const stopRef = useRef<() => void>(() => undefined);

  useEffect(() => {
    let active = true;
    function refresh() {
      getTrip(tripId)
        .then((trip) => {
          if (!active) {
            return;
          }
          if (trip.tripReturn) {
            clearInterval(timer);
          }
          setState({ kind: "ready", trip, refreshFailed: false });
        })
        .catch((error: unknown) => {
          if (!active) {
            return;
          }
          if (error instanceof ApiError && error.status === 401) {
            clearInterval(timer);
            clearSession();
            void navigate("/login", { replace: true });
            return;
          }
          if (error instanceof ApiError && error.status === 404) {
            clearInterval(timer);
            setState({ kind: "missing" });
            return;
          }
          setState((current) =>
            current.kind === "ready" ? { ...current, refreshFailed: true } : { kind: "failed" },
          );
        });
    }

    const timer = setInterval(refresh, TRIP_REFRESH_MS);
    refresh();
    function stop() {
      active = false;
      clearInterval(timer);
    }
    stopRef.current = stop;
    return stop;
  }, [tripId, navigate]);

  function returned(tripReturn: TripReturn) {
    stopRef.current();
    setState((current) =>
      current.kind === "ready"
        ? { kind: "ready", trip: { ...current.trip, tripReturn }, refreshFailed: false }
        : current,
    );
  }

  return [state, returned];
}

interface LocationsState {
  locations: Location[];
  failed: boolean;
  retry: () => void;
}

function useLocations(): LocationsState {
  const [locations, setLocations] = useState<Location[]>([]);
  const [failed, setFailed] = useState(false);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    listLocations()
      .then((loaded) => {
        if (active) {
          setLocations(loaded);
          setFailed(false);
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
      });
    return () => {
      active = false;
    };
  }, [attempt]);

  return { locations, failed, retry: () => setAttempt((current) => current + 1) };
}

function LocationsFailed({ onRetry }: { onRetry: () => void }) {
  return (
    <div role="alert" className="form-error">
      <p>Não foi possível carregar os hubs para a devolução.</p>
      <button type="button" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  );
}

function ReturnWarning({ trip, nameOf }: { trip: Trip; nameOf: (code: string) => string }) {
  if (trip.returnWarning === null) {
    return null;
  }
  const required = trip.returnRequiredPercentage;
  const hub = nameOf(trip.originHubCode);
  const battery = formatPercent(trip.returnWarning.batteryPercentage);
  return (
    <div className="trip-warning">
      <h2>Atenção: a carga já não chega para regressar.</h2>
      <p>
        {required === null
          ? `A bateria está a ${battery} e o regresso ao hub de origem (${hub}) precisa de mais carga. Volte agora.`
          : `A bateria está a ${battery} e o regresso ao hub de origem (${hub}) precisa de ${formatPercent(required)} (inclui a margem de segurança). Volte agora.`}
      </p>
    </div>
  );
}

export function TripPage() {
  const { tripId = "" } = useParams();
  const [state, returned] = useTrip(tripId);
  const { locations, failed: locationsFailed, retry: retryLocations } = useLocations();
  const [justReturned, setJustReturned] = useState(false);
  const endedTitle = useRef<HTMLHeadingElement>(null);
  const ended = state.kind === "ready" && Boolean(state.trip.tripReturn);
  useEffect(() => {
    if (ended && justReturned) {
      endedTitle.current?.focus();
    }
  }, [ended, justReturned]);
  const nameOf = (code: string) => locations.find((location) => location.code === code)?.name ?? code;
  const headingRef = useRef<HTMLHeadingElement>(null);
  const ready = state.kind === "ready";

  useEffect(() => {
    if (ready) {
      headingRef.current?.focus();
    }
  }, [ready]);

  if (state.kind === "loading") {
    return <p role="status">A carregar a viagem…</p>;
  }
  if (state.kind === "missing") {
    return (
      <p role="alert" className="form-error">
        Não encontrámos esta viagem.
      </p>
    );
  }
  if (state.kind === "failed") {
    return <p role="status">{REFRESH_FAILED}</p>;
  }
  const { trip, refreshFailed } = state;
  const tripReturn = trip.tripReturn ?? null;
  if (tripReturn !== null) {
    return (
      <div className="trip-page">
        <h1 className="page-title" tabIndex={-1} ref={endedTitle}>
          Viagem terminada
        </h1>
        <p className="lead" role="status">
          A viagem terminou às {timeFormat.format(new Date(tripReturn.endedAt))}. Obrigado por usar a MarAzul.
        </p>
        <dl className="trip-facts">
          <div>
            <dt>Bicicleta</dt>
            <dd>{trip.vehicleCode}</dd>
          </div>
          <div>
            <dt>Partida</dt>
            <dd>
              {nameOf(trip.originHubCode)}, às {timeFormat.format(new Date(tripReturn.startedAt))}
            </dd>
          </div>
          <div>
            <dt>Devolução</dt>
            <dd>
              {tripReturn.hubCode === null ? "Encerrada pelo operador" : nameOf(tripReturn.hubCode)}, às{" "}
              {timeFormat.format(new Date(tripReturn.endedAt))}
            </dd>
          </div>
        </dl>
        <TripSummary
          tripReturn={tripReturn}
          hubName={tripReturn.hubCode === null ? null : nameOf(tripReturn.hubCode)}
        />
        <div className="trip-exit">
          <Link to="/" className="button">
            Voltar ao início
          </Link>
          <Link to="/historico" className="button button-secondary">
            Ver o histórico
          </Link>
        </div>
      </div>
    );
  }
  const hubs = locations.filter((location) => location.acceptsReturns);
  return (
    <div className="trip-page">
      <p className="eyebrow">Em curso</p>
      <h1 className="page-title" tabIndex={-1} ref={headingRef}>
        Viagem em curso
      </h1>
      <dl className="trip-facts">
        <div>
          <dt>Tempo decorrido</dt>
          <dd>
            <ElapsedClock startedAt={trip.startedAt} />
          </dd>
        </div>
        <div>
          <dt>Bicicleta</dt>
          <dd>{trip.vehicleCode}</dd>
        </div>
        <div>
          <dt>Partida</dt>
          <dd>{nameOf(trip.originHubCode)}</dd>
        </div>
        <div>
          <dt>Destino</dt>
          <dd>{trip.destinationCode === null ? "Sem destino indicado" : nameOf(trip.destinationCode)}</dd>
        </div>
        <div>
          <dt>Início</dt>
          <dd>{timeFormat.format(new Date(trip.startedAt))}</dd>
        </div>
      </dl>
      <div role="alert">
        <ReturnWarning trip={trip} nameOf={nameOf} />
      </div>
      <p role="status">{refreshFailed ? REFRESH_FAILED : ""}</p>
      {locationsFailed && <LocationsFailed onRetry={retryLocations} />}
      <ReturnForm
        tripId={trip.id}
        hubs={hubs}
        onReturned={(tripReturn) => {
          setJustReturned(true);
          returned(tripReturn);
        }}
      />
    </div>
  );
}
