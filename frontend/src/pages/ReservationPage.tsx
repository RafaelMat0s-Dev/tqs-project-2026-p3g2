import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import { type Booking, getBooking } from "../api/bookings";
import { clearSession } from "../auth/session";
import { hubName, useHubs } from "../data/hubs";
import { forgetDestination, recallDestination } from "../session/pendingDestination";
import { formatDayMonth, formatTime } from "../time/lisbon";
import { estimatePickup, usePickupMinutes } from "../time/pickupWindow";
import { formatRemaining, useNow } from "../time/useNow";
import { useReservationTrip } from "./useReservationTrip";
import "./ReservePage.css";

function Summary({ booking }: { booking: Booking }) {
  const hubs = useHubs();
  const destination = recallDestination(booking.id);
  return (
    <dl className="reserve-summary">
      <div>
        <dt>Hub de levantamento</dt>
        <dd>{hubName(booking.hubId, hubs)}</dd>
      </div>
      {destination !== "" && (
        <div>
          <dt>Destino escolhido</dt>
          <dd>{hubName(destination, hubs)}</dd>
        </div>
      )}
      <div>
        <dt>Caução</dt>
        <dd>
          {booking.status === "RESERVED" || booking.status === "CONVERTED"
            ? `Caução de ${formatCents(booking.depositCents)} pré-autorizada`
            : `Valor inicial de ${formatCents(booking.depositCents)}`}
        </dd>
      </div>
    </dl>
  );
}

function Pickup({ booking }: { booking: Booking }) {
  const now = useNow();
  const minutes = usePickupMinutes(true);
  const { phase, closesAt } = estimatePickup(booking, minutes, now);
  const closesLabel = closesAt === null ? null : formatTime(new Date(closesAt).toISOString());
  const unlock = (
    <div className="reserve-actions">
      <Link className="reserve-link" to={`/reservas/${encodeURIComponent(booking.id)}/desbloquear`}>
        {phase === "open" || phase === "unknown" ? "Desbloquear agora" : "Tentar desbloquear"}
      </Link>
    </div>
  );
  if (phase === "notOpen") {
    return (
      <div className="reserve-state">
        <p className="reserve-lead">
          Reserva futura: começa a {formatDayMonth(booking.startsAt)} às {formatTime(booking.startsAt)}.
        </p>
        {closesLabel !== null && <p>Pelas condições atuais, levante a bicicleta até {closesLabel}</p>}
        <Link className="reserve-link-secondary" to="/reservas">
          Ver as minhas reservas
        </Link>
        {unlock}
      </div>
    );
  }
  if (phase === "closed") {
    return (
      <div className="reserve-state">
        <p role="status" className="reserve-lead">
          Pelas condições atuais, o prazo de levantamento terminou às {closesLabel}. Pode tentar desbloquear:
          o sistema confirma.
        </p>
        {unlock}
        <Link className="reserve-link-secondary" to={`/hubs/${encodeURIComponent(booking.hubId)}/bicicletas`}>
          Procurar outra bicicleta
        </Link>
      </div>
    );
  }
  return (
    <div className="reserve-state">
      {phase === "open" && closesAt !== null ? (
        <>
          <p className="reserve-lead">Pelas condições atuais, levante a bicicleta até {closesLabel}</p>
          <p className="reserve-countdown" role="timer" aria-label="Tempo restante estimado para levantar">
            <span aria-hidden="true">Faltam cerca de </span>
            <strong>{formatRemaining(closesAt - now)}</strong>
          </p>
        </>
      ) : (
        <p className="reserve-lead">Pode desbloquear a bicicleta enquanto a reserva estiver ativa.</p>
      )}
      {unlock}
    </div>
  );
}

const CLOSED_TEXT: Record<"CANCELLED" | "EXPIRED" | "COMPLETED", string> = {
  CANCELLED: "Esta reserva foi cancelada.",
  EXPIRED: "Esta reserva expirou sem levantamento.",
  COMPLETED: "A viagem desta reserva já terminou.",
};

function Outcome({ booking }: { booking: Booking }) {
  const trip = useReservationTrip(booking);
  const tripId = trip?.id ?? null;
  if (booking.status === "RESERVED") {
    return <Pickup booking={booking} />;
  }
  if (booking.status === "CONVERTED") {
    return (
      <div className="reserve-state">
        <p className="reserve-lead">A viagem desta reserva já começou.</p>
        <Link
          className="reserve-link"
          to={tripId === null ? "/historico" : `/viagens/${encodeURIComponent(tripId)}`}
        >
          {tripId === null ? "Ver o histórico" : "Ver a viagem"}
        </Link>
      </div>
    );
  }
  const completed = booking.status === "COMPLETED";
  const receipt = completed && tripId !== null;
  const target = completed ? (receipt ? `/viagens/${encodeURIComponent(tripId)}` : "/historico") : null;
  return (
    <div className="reserve-state">
      <p className="reserve-lead">{CLOSED_TEXT[booking.status as keyof typeof CLOSED_TEXT]}</p>
      <Link className="reserve-link" to={target ?? `/hubs/${encodeURIComponent(booking.hubId)}/bicicletas`}>
        {completed ? (receipt ? "Ver o recibo" : "Ver o histórico") : "Procurar outra bicicleta"}
      </Link>
    </div>
  );
}

const TITLES: Record<Booking["status"], (code: string) => string> = {
  RESERVED: (code) => `${code} reservada`,
  CONVERTED: (code) => `${code} em viagem`,
  CANCELLED: (code) => `Reserva da ${code} cancelada`,
  EXPIRED: (code) => `Reserva da ${code} expirada`,
  COMPLETED: (code) => `Viagem com a ${code} concluída`,
};

export function ReservationPage() {
  const { reservationId = "" } = useParams();
  const navigate = useNavigate();
  const [booking, setBooking] = useState<Booking | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getBooking(reservationId)
      .then((loaded) => {
        if (!active) {
          return;
        }
        if (loaded.status !== "RESERVED") {
          forgetDestination(loaded.id);
        }
        setBooking(loaded);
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
        setError(
          failure instanceof ApiError && failure.status === 404
            ? (failure.problem.detail ?? "Reserva não encontrada.")
            : "Não foi possível carregar a reserva. Tente novamente dentro de momentos.",
        );
      });
    return () => {
      active = false;
    };
  }, [reservationId, navigate]);

  if (error !== null) {
    return (
      <p role="alert" className="reserve-error">
        {error}
      </p>
    );
  }
  if (booking === null) {
    return <p role="status">A carregar a reserva…</p>;
  }
  return (
    <>
      <h1>{TITLES[booking.status](booking.vehicleCode)}</h1>
      <div className="reserve-form">
        <Outcome booking={booking} />
        <Summary booking={booking} />
      </div>
    </>
  );
}
