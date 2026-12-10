import { useEffect, useRef, useState } from "react";
import { useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { type Location, listLocations } from "../api/locations";
import { getTrip, type Trip } from "../api/trips";
import { clearSession } from "../auth/session";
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

function useTrip(tripId: string): TripState {
  const navigate = useNavigate();
  const [state, setState] = useState<TripState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    function refresh() {
      getTrip(tripId)
        .then((trip) => active && setState({ kind: "ready", trip, refreshFailed: false }))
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
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [tripId, navigate]);

  return state;
}

function useLocationNames(): (code: string) => string {
  const [locations, setLocations] = useState<Location[]>([]);

  useEffect(() => {
    let active = true;
    listLocations()
      .then((loaded) => active && setLocations(loaded))
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  return (code) => locations.find((location) => location.code === code)?.name ?? code;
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
  const state = useTrip(tripId);
  const nameOf = useLocationNames();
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
  return (
    <div className="trip-page">
      <h1 className="page-title" tabIndex={-1} ref={headingRef}>
        Boa viagem!
      </h1>
      <p className="lead">A sua viagem começou às {timeFormat.format(new Date(trip.startedAt))}.</p>
      {trip.destinationCode !== null && <p>Destino: {nameOf(trip.destinationCode)}</p>}
      <div role="alert">
        <ReturnWarning trip={trip} nameOf={nameOf} />
      </div>
      <p role="status">{refreshFailed ? REFRESH_FAILED : ""}</p>
    </div>
  );
}
