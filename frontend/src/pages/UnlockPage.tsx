import { type FormEvent, useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { type Booking, getBooking } from "../api/bookings";
import { ApiError } from "../api/client";
import { type Location, listLocations } from "../api/locations";
import { unlockReservation } from "../api/trips";
import { clearSession } from "../auth/session";
import { forgetDestination, recallDestination } from "../session/pendingDestination";
import { formatDayMonth, formatTime } from "../time/lisbon";
import { estimatePickup, usePickupMinutes } from "../time/pickupWindow";
import { formatRemaining, useNow } from "../time/useNow";
import "./UnlockPage.css";

type DestinationsState =
  | { kind: "loading" }
  | { kind: "ready"; booking: Booking; destinations: Location[] }
  | { kind: "failed"; message: string };

type UnlockState = { kind: "idle" } | { kind: "loading" } | { kind: "failed"; message: string };

const NO_HUB_SUFFIX = " (sem hub)";
const RESERVATION_NOT_FOUND = "Não encontrámos esta reserva, ou ela já foi desbloqueada.";
const DESTINATIONS_UNAVAILABLE = "Não foi possível carregar os destinos. Tente novamente dentro de momentos.";

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 422 && error.rule === "BR6") {
      return error.problem.detail ?? "O prazo de levantamento desta reserva terminou. Faça uma nova reserva.";
    }
    if (error.status === 422 && error.rule === "BR5") {
      return (
        error.problem.detail ??
        "O regresso previsto passa a hora-limite. Escolha um destino mais perto ou volte noutro dia."
      );
    }
    if (error.status === 403) {
      return "Esta reserva pertence a outro hóspede.";
    }
    if (error.status === 404) {
      return RESERVATION_NOT_FOUND;
    }
    if (error.status === 400) {
      return "Escolha um destino da lista.";
    }
  }
  return "Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos.";
}

function optionLabel(location: Location): string {
  return location.kind === "POINT_OF_INTEREST" ? `${location.name}${NO_HUB_SUFFIX}` : location.name;
}

function unavailableReason(booking: Booking): string | null {
  if (booking.status === "CONVERTED") {
    return "A viagem desta reserva já começou.";
  }
  if (booking.status !== "RESERVED") {
    return "Esta reserva já não pode ser desbloqueada.";
  }
  return null;
}

function estimateNotice(booking: Booking, minutes: number | null, now: number): string | null {
  const { phase, closesAt } = estimatePickup(booking, minutes, now);
  if (phase === "notOpen") {
    return `Pelas condições atuais, o levantamento só abre a ${formatDayMonth(booking.startsAt)} às ${formatTime(booking.startsAt)}. Pode tentar desbloquear: o sistema confirma.`;
  }
  if (phase === "closed" && closesAt !== null) {
    return `Pelas condições atuais, o prazo de levantamento terminou às ${formatTime(new Date(closesAt).toISOString())}. Pode tentar desbloquear: o sistema confirma.`;
  }
  return null;
}

function useDestinations(reservationId: string): DestinationsState {
  const navigate = useNavigate();
  const [state, setState] = useState<DestinationsState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    Promise.all([getBooking(reservationId), listLocations()])
      .then(([booking, locations]) => {
        if (active) {
          setState({
            kind: "ready",
            booking,
            destinations: locations.filter((location) => location.code !== booking.hubId),
          });
        }
      })
      .catch((failure: unknown) => {
        if (!active) {
          return;
        }
        if (failure instanceof ApiError && failure.status === 401) {
          clearSession();
          void navigate("/login", { replace: true });
          return;
        }
        setState({
          kind: "failed",
          message:
            failure instanceof ApiError && failure.status === 404
              ? RESERVATION_NOT_FOUND
              : DESTINATIONS_UNAVAILABLE,
        });
      });
    return () => {
      active = false;
    };
  }, [reservationId, navigate]);

  return state;
}

export function UnlockPage() {
  const { reservationId = "" } = useParams();
  const navigate = useNavigate();
  const destinations = useDestinations(reservationId);
  const now = useNow();
  const [refreshed, setRefreshed] = useState<Booking | null>(null);
  const current = refreshed?.id === reservationId ? refreshed : null;
  const booking = current ?? (destinations.kind === "ready" ? destinations.booking : null);
  const minutes = usePickupMinutes(booking?.status === "RESERVED");
  const blocked = booking === null ? null : unavailableReason(booking);
  const notice = booking === null || blocked !== null ? null : estimateNotice(booking, minutes, now);
  const estimate = booking === null ? null : estimatePickup(booking, minutes, now);
  const [chosen, setDestination] = useState<string | null>(null);
  const [state, setState] = useState<UnlockState>({ kind: "idle" });
  const remembered = recallDestination(reservationId);
  const rememberedValid =
    destinations.kind === "ready" &&
    destinations.destinations.some((location) => location.code === remembered);
  const destination = chosen ?? (rememberedValid ? remembered : "");

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setState({ kind: "loading" });
    try {
      const trip = await unlockReservation(reservationId, destination);
      forgetDestination(reservationId);
      void navigate(`/viagens/${encodeURIComponent(trip.id)}`);
    } catch (error) {
      setState({ kind: "failed", message: errorMessage(error) });
      if (error instanceof ApiError && error.rule === "BR6") {
        getBooking(reservationId)
          .then(setRefreshed)
          .catch(() => undefined);
      }
    }
  }

  return (
    <div className="page-narrow">
      <div className="page-head">
        <p className="eyebrow">A sua reserva</p>
        <h1 className="page-title">Desbloquear bicicleta</h1>
        {blocked === null && estimate?.phase === "open" && estimate.closesAt !== null && (
          <p className="lead">
            Pelas condições atuais, levante a bicicleta até{" "}
            {formatTime(new Date(estimate.closesAt).toISOString())}: faltam{" "}
            <strong>{formatRemaining(estimate.closesAt - now)}</strong>.
          </p>
        )}
        {notice !== null && <p className="lead">{notice}</p>}
      </div>
      {destinations.kind === "loading" && <p role="status">A carregar os destinos…</p>}
      {destinations.kind === "failed" && (
        <p role="alert" className="form-error">
          {destinations.message}
        </p>
      )}
      {blocked !== null && (
        <div role="alert" className="form-error">
          <p>{blocked}</p>
          <Link to="/reservas">Ver as minhas reservas</Link>
        </div>
      )}
      {destinations.kind === "ready" && blocked === null && (
        <form className="panel unlock-form" onSubmit={(event) => void handleSubmit(event)}>
          <label htmlFor="unlock-destination">Para onde vai?</label>
          <select
            id="unlock-destination"
            required
            value={destination}
            onChange={(event) => setDestination(event.target.value)}
          >
            <option value="">Escolha um destino</option>
            {destinations.destinations.map((location) => (
              <option key={location.code} value={location.code}>
                {optionLabel(location)}
              </option>
            ))}
          </select>
          <button type="submit" disabled={state.kind === "loading"}>
            {state.kind === "loading" ? "A desbloquear…" : "Desbloquear bicicleta"}
          </button>
          {state.kind === "failed" && (
            <p role="alert" className="form-error">
              {state.message}
            </p>
          )}
        </form>
      )}
    </div>
  );
}
