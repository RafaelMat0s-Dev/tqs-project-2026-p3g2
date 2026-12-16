import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { forgetDestination } from "../session/pendingDestination";
import { type Booking, cancelBooking, cancelErrorMessage, listMyBookings } from "../api/bookings";
import { hubName } from "../data/hubs";
import { formatDayMonth, formatTime } from "../time/lisbon";
import { estimatePickup, usePickupMinutes } from "../time/pickupWindow";
import { formatRemaining, useNow } from "../time/useNow";
import "./MyBookingsPage.css";

type ListState = { kind: "loading" } | { kind: "loaded"; bookings: Booking[] } | { kind: "failed" };
type Feedback = { kind: "cancelled" } | { kind: "failed"; message: string } | null;

function statusLabel(booking: Booking, minutes: number | null, now: number): string {
  if (booking.status === "CONVERTED") {
    return "Em curso";
  }
  const { phase, closesAt } = estimatePickup(booking, minutes, now);
  if (phase === "notOpen") {
    return "Reserva futura";
  }
  if (phase === "open" && closesAt !== null) {
    return `Levantamento disponível · faltam cerca de ${formatRemaining(closesAt - now)}`;
  }
  return phase === "closed" ? "Prazo de levantamento provavelmente terminado" : "Levantamento em curso";
}

export function MyBookingsPage() {
  const [state, setState] = useState<ListState>({ kind: "loading" });
  const [feedback, setFeedback] = useState<Feedback>(null);
  const feedbackRef = useRef<HTMLParagraphElement>(null);

  const [version, setVersion] = useState(0);

  useEffect(() => {
    let active = true;
    listMyBookings()
      .then((bookings) => {
        if (active) {
          setState({ kind: "loaded", bookings });
        }
      })
      .catch(() => {
        if (active) {
          setState({ kind: "failed" });
        }
      });
    return () => {
      active = false;
    };
  }, [version]);

  useEffect(() => {
    if (feedback !== null) {
      feedbackRef.current?.focus();
    }
  }, [feedback]);

  async function handleCancel(booking: Booking) {
    try {
      await cancelBooking(booking.id);
      forgetDestination(booking.id);
      setFeedback({ kind: "cancelled" });
      setVersion((current) => current + 1);
    } catch (error) {
      setFeedback({ kind: "failed", message: cancelErrorMessage(error) });
    }
  }

  return (
    <>
      <div className="page-head">
        <p className="eyebrow">Hóspede</p>
        <h1 className="page-title">As minhas reservas</h1>
      </div>
      {feedback?.kind === "cancelled" && (
        <p ref={feedbackRef} tabIndex={-1} role="status" className="notice form-ok">
          Reserva cancelada. A caução foi libertada.
        </p>
      )}
      {feedback?.kind === "failed" && (
        <p ref={feedbackRef} tabIndex={-1} role="alert" className="notice form-error">
          {feedback.message}
        </p>
      )}
      <BookingList state={state} onCancel={handleCancel} />
    </>
  );
}

function BookingList({
  state,
  onCancel,
}: {
  state: ListState;
  onCancel: (booking: Booking) => Promise<void>;
}) {
  const now = useNow();
  const minutes = usePickupMinutes(
    state.kind === "loaded" && state.bookings.some((booking) => booking.status === "RESERVED"),
  );
  if (state.kind === "loading") {
    return (
      <p role="status" className="loading">
        A carregar as suas reservas…
      </p>
    );
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="notice form-error">
        Não foi possível carregar as reservas. Tente novamente dentro de momentos.
      </p>
    );
  }
  if (state.bookings.length === 0) {
    return (
      <p role="status" className="notice">
        Ainda não tem reservas.
      </p>
    );
  }
  return (
    <ul className="booking-list" aria-label="As minhas reservas">
      {state.bookings.map((booking) => (
        <BookingItem key={booking.id} booking={booking} minutes={minutes} now={now} onCancel={onCancel} />
      ))}
    </ul>
  );
}

function BookingItem({
  booking,
  minutes,
  now,
  onCancel,
}: {
  booking: Booking;
  minutes: number | null;
  now: number;
  onCancel: (booking: Booking) => Promise<void>;
}) {
  const [confirming, setConfirming] = useState(false);
  const [busy, setBusy] = useState(false);
  const cancelRef = useRef<HTMLButtonElement>(null);
  const noRef = useRef<HTMLButtonElement>(null);
  const returnFocus = useRef(false);
  const cancellable = booking.status === "RESERVED" && Date.parse(booking.expiresAt) > now;

  useEffect(() => {
    if (confirming) {
      noRef.current?.focus();
    } else if (returnFocus.current) {
      returnFocus.current = false;
      cancelRef.current?.focus();
    }
  }, [confirming]);

  function dismiss() {
    returnFocus.current = true;
    setConfirming(false);
  }

  async function confirm() {
    setBusy(true);
    await onCancel(booking);
    setBusy(false);
    setConfirming(false);
  }

  return (
    <li className="booking-item">
      <span className="booking-code">{booking.vehicleCode}</span>
      <p>{hubName(booking.hubId)}</p>
      <p>
        Reservada das {formatTime(booking.startsAt)} às {formatTime(booking.endsAt)} de{" "}
        {formatDayMonth(booking.startsAt)}
      </p>
      <p className="booking-window">Levantamento a partir das {formatTime(booking.startsAt)}</p>
      <p>
        <span className="badge">{statusLabel(booking, minutes, now)}</span>
      </p>
      <Link to={`/reservas/${encodeURIComponent(booking.id)}`}>Ver detalhe</Link>
      {booking.status === "RESERVED" && (
        <Link to={`/reservas/${encodeURIComponent(booking.id)}/desbloquear`}>Desbloquear</Link>
      )}
      {cancellable && !confirming && (
        <div className="booking-actions">
          <button
            ref={cancelRef}
            type="button"
            className="button-small button-secondary"
            onClick={() => setConfirming(true)}
          >
            Cancelar reserva
          </button>
        </div>
      )}
      {cancellable && confirming && (
        <div
          className="booking-confirm"
          role="alertdialog"
          aria-labelledby={`confirm-${booking.id}`}
          onKeyDown={(event) => event.key === "Escape" && dismiss()}
        >
          <p id={`confirm-${booking.id}`}>Cancelar a reserva da {booking.vehicleCode}?</p>
          <div className="booking-actions">
            <button type="button" className="button-small" disabled={busy} onClick={() => void confirm()}>
              Sim, cancelar
            </button>
            <button
              ref={noRef}
              type="button"
              className="button-small button-secondary"
              disabled={busy}
              onClick={dismiss}
            >
              Não
            </button>
          </div>
        </div>
      )}
    </li>
  );
}
