import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import { type Booking, getBooking } from "../api/bookings";
import { listMyTrips } from "../api/trips";
import { clearSession } from "../auth/session";
import { hubName, useHubs } from "../data/hubs";
import { forgetDestination, recallDestination } from "../session/pendingDestination";
import { formatDayMonth, formatTime } from "../time/lisbon";
import { formatRemaining, useNow } from "../time/useNow";
import "./ReservePage.css";

function useTripId(booking: Booking): string | null {
  const [tripId, setTripId] = useState<string | null>(null);
  const converted = booking.status === "CONVERTED";
  const reservationId = booking.id;
  useEffect(() => {
    if (!converted) {
      return;
    }
    let active = true;
    listMyTrips()
      .then(
        (trips) =>
          active && setTripId(trips.find((trip) => trip.reservationId === reservationId)?.id ?? null),
      )
      .catch(() => active && setTripId(null));
    return () => {
      active = false;
    };
  }, [converted, reservationId]);
  return tripId;
}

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
        <dd>Caução de {formatCents(booking.depositCents)} pré-autorizada</dd>
      </div>
    </dl>
  );
}

function Pickup({ booking }: { booking: Booking }) {
  const now = useNow();
  const startsIn = Date.parse(booking.startsAt) - now;
  const remaining = Date.parse(booking.expiresAt) - now;
  if (startsIn > 0) {
    return (
      <div className="reserve-state">
        <p className="reserve-lead">
          Reserva futura: começa a {formatDayMonth(booking.startsAt)} às {formatTime(booking.startsAt)}.
        </p>
        <p>Levante a bicicleta até {formatTime(booking.expiresAt)}</p>
        <Link className="reserve-link-secondary" to="/reservas">
          Ver as minhas reservas
        </Link>
      </div>
    );
  }
  if (remaining <= 0) {
    return (
      <div className="reserve-state">
        <p role="alert" className="reserve-error">
          O prazo de levantamento terminou. Esta reserva já não pode ser desbloqueada.
        </p>
        <Link className="reserve-link" to={`/hubs/${encodeURIComponent(booking.hubId)}/bicicletas`}>
          Procurar outra bicicleta
        </Link>
      </div>
    );
  }
  return (
    <div className="reserve-state">
      <p className="reserve-lead">Levante a bicicleta até {formatTime(booking.expiresAt)}</p>
      <p className="reserve-countdown" role="timer" aria-label="Tempo restante para levantar">
        <span aria-hidden="true">Faltam </span>
        <strong>{formatRemaining(remaining)}</strong>
      </p>
      <div className="reserve-actions">
        <Link className="reserve-link" to={`/reservas/${encodeURIComponent(booking.id)}/desbloquear`}>
          Desbloquear agora
        </Link>
      </div>
    </div>
  );
}

function Outcome({ booking }: { booking: Booking }) {
  const tripId = useTripId(booking);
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
  return (
    <div className="reserve-state">
      <p className="reserve-lead">
        {booking.status === "CANCELLED"
          ? "Esta reserva foi cancelada."
          : "Esta reserva expirou sem levantamento."}
      </p>
      <Link className="reserve-link" to={`/hubs/${encodeURIComponent(booking.hubId)}/bicicletas`}>
        Procurar outra bicicleta
      </Link>
    </div>
  );
}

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
      <h1>{booking.vehicleCode} reservada</h1>
      <div className="reserve-form">
        <Outcome booking={booking} />
        <Summary booking={booking} />
      </div>
    </>
  );
}
