import { useCallback, useEffect, useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import { type BookingTerms, createBooking, getBookingTerms } from "../api/bookings";
import { type AvailableVehicle, searchHubVehicles, typeLabel } from "../api/vehicles";
import { clearSession } from "../auth/session";
import { hubName as findHubName, useHubs } from "../data/hubs";
import { rememberDestination } from "../session/pendingDestination";
import "./ReservePage.css";

interface ReserveState {
  vehicle: AvailableVehicle;
  hubName: string;
  destination?: string;
}

const RULE_MESSAGES: Record<string, string> = {
  BR1: "Esta bicicleta já não está disponível para reservar (BR1).",
  BR7: "Outra pessoa acabou de reservar esta bicicleta (BR7).",
  BR8: "Já tem uma reserva ou viagem ativa (BR8).",
  BR9: "O cartão recusou a pré-autorização da caução (BR9).",
};

function bookingError(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.rule !== undefined && RULE_MESSAGES[error.rule] !== undefined) {
      return RULE_MESSAGES[error.rule];
    }
    if (error.rule !== undefined && error.problem.detail !== undefined) {
      return error.problem.detail;
    }
  }
  return "Não foi possível reservar. Tente novamente.";
}

function useRedirectIfUnauthorized() {
  const navigate = useNavigate();
  return useCallback(
    (failure: unknown): boolean => {
      if (!(failure instanceof ApiError && failure.status === 401)) return false;
      clearSession();
      void navigate("/login", { replace: true });
      return true;
    },
    [navigate],
  );
}

type VehicleLoad =
  | { kind: "loading" }
  | { kind: "found"; vehicle: AvailableVehicle }
  | { kind: "missing" }
  | { kind: "failed" };

export function ReservePage() {
  const { hubId = "", vehicleId = "" } = useParams();
  const state = useLocation().state as ReserveState | null;
  if (state === null || state === undefined) {
    return <DirectReserve hubId={hubId} vehicleId={vehicleId} />;
  }
  return (
    <ReserveForm
      hubId={hubId}
      vehicle={state.vehicle}
      hubName={state.hubName}
      destination={state.destination}
    />
  );
}

function DirectReserve({ hubId, vehicleId }: { hubId: string; vehicleId: string }) {
  const hubs = useHubs();
  const redirectIfUnauthorized = useRedirectIfUnauthorized();
  const [load, setLoad] = useState<VehicleLoad>({ kind: "loading" });
  // A região de estado começa vazia e só recebe o texto depois de montada: há leitores de ecrã
  // que não anunciam uma região viva inserida já com conteúdo.
  const [announce, setAnnounce] = useState(false);

  useEffect(() => {
    const timer = setTimeout(() => setAnnounce(true), 0);
    return () => clearTimeout(timer);
  }, []);

  useEffect(() => {
    let active = true;
    searchHubVehicles(hubId)
      .then((vehicles) => {
        if (!active) return;
        const vehicle = vehicles.find((candidate) => candidate.id === vehicleId);
        setLoad(vehicle ? { kind: "found", vehicle } : { kind: "missing" });
      })
      .catch((failure) => {
        if (!active) return;
        if (!redirectIfUnauthorized(failure)) setLoad({ kind: "failed" });
      });
    return () => {
      active = false;
    };
  }, [hubId, vehicleId, redirectIfUnauthorized]);

  if (load.kind === "found") {
    return <ReserveForm hubId={hubId} vehicle={load.vehicle} hubName={findHubName(hubId, hubs)} />;
  }
  if (load.kind === "loading") {
    return (
      <>
        <h1>Reservar bicicleta</h1>
        <p role="status" className="loading">
          {announce ? "A carregar a bicicleta…" : ""}
        </p>
      </>
    );
  }
  return (
    <>
      <h1>Reservar bicicleta</h1>
      <p role="alert" className="reserve-error">
        {load.kind === "missing"
          ? "Esta bicicleta já não está disponível para reservar."
          : "Não foi possível carregar a bicicleta. Tente novamente dentro de momentos."}
      </p>
      <Link to={`/hubs/${encodeURIComponent(hubId)}/bicicletas`} className="button button-small">
        Ver bicicletas disponíveis
      </Link>
    </>
  );
}

function ReserveForm({
  hubId,
  vehicle,
  hubName,
  destination,
}: {
  hubId: string;
  vehicle: AvailableVehicle;
  hubName: string;
  destination?: string;
}) {
  const navigate = useNavigate();
  const hubs = useHubs();
  const [terms, setTerms] = useState<BookingTerms | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const redirectIfUnauthorized = useRedirectIfUnauthorized();

  useEffect(() => {
    let active = true;
    getBookingTerms()
      .then((loaded) => active && setTerms(loaded))
      .catch((failure) => {
        if (!active) return;
        if (!redirectIfUnauthorized(failure)) setError("Não foi possível carregar as condições da reserva.");
      });
    return () => {
      active = false;
    };
  }, [redirectIfUnauthorized]);

  async function confirm() {
    if (submitting) return;
    setSubmitting(true);
    setError(null);
    try {
      const booking = await createBooking(vehicle.id);
      if (destination) rememberDestination(booking.id, destination);
      void navigate(`/reservas/${encodeURIComponent(booking.id)}`);
    } catch (failure) {
      if (redirectIfUnauthorized(failure)) return;
      setError(bookingError(failure));
      setSubmitting(false);
    }
  }

  return (
    <>
      <h1>Reservar a {vehicle.code}</h1>
      <div className="reserve-form" aria-busy={submitting}>
        {terms !== null && (
          <>
            <dl className="reserve-summary">
              <div>
                <dt>Bicicleta</dt>
                <dd>
                  {vehicle.code} · {typeLabel(vehicle.type)} · bateria {vehicle.batteryPercentage} %
                </dd>
              </div>
              <div>
                <dt>Hub de levantamento</dt>
                <dd>{hubName}</dd>
              </div>
              {destination && (
                <div>
                  <dt>Destino</dt>
                  <dd>{findHubName(destination, hubs)}</dd>
                </div>
              )}
              <div>
                <dt>Prazo de levantamento</dt>
                <dd>{terms.pickupWindowMinutes} minutos a partir do início da reserva</dd>
              </div>
            </dl>
            <p>
              A caução de {formatCents(terms.depositCents)} é pré-autorizada e libertada se não levantar a
              bicicleta em {terms.pickupWindowMinutes} minutos.
            </p>
            <div className="reserve-actions">
              <button type="button" disabled={submitting} onClick={() => void confirm()}>
                Confirmar reserva
              </button>
              <button
                type="button"
                className="reserve-back"
                disabled={submitting}
                onClick={() => void navigate(`/hubs/${hubId}/bicicletas`)}
              >
                Voltar
              </button>
            </div>
          </>
        )}
        {error !== null && (
          <p role="alert" className="reserve-error">
            {error}
          </p>
        )}
      </div>
    </>
  );
}
