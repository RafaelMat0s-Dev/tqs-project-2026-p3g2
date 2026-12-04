import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import { type Booking, getBooking } from "../api/bookings";
import { clearSession } from "../auth/session";
import "./ReservePage.css";

const timeFormat = new Intl.DateTimeFormat("pt-PT", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/Lisbon",
});

export function ReservationPage() {
  const { reservationId = "" } = useParams();
  const navigate = useNavigate();
  const [booking, setBooking] = useState<Booking | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    getBooking(reservationId)
      .then((loaded) => active && setBooking(loaded))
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
      <div className="card reserve-form">
        <p>Levante a bicicleta até {timeFormat.format(new Date(booking.expiresAt))}</p>
        <p>Caução de {formatCents(booking.depositCents)} pré-autorizada</p>
        <div className="reserve-actions">
          <Link className="button-link" to={`/reservas/${encodeURIComponent(booking.id)}/desbloquear`}>
            Desbloquear agora
          </Link>
        </div>
      </div>
    </>
  );
}
