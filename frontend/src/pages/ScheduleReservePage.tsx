import { type FormEvent, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router";
import { type Booking, bookingErrorMessage, scheduleBooking } from "../api/bookings";
import { hubName } from "../data/hubs";
import { formatDayMonth, formatEuros, formatTime, lisbonToUtc, todayInLisbon } from "../time/lisbon";
import "./ScheduleReservePage.css";

type ReserveState =
  | { kind: "idle" }
  | { kind: "loading" }
  | { kind: "booked"; booking: Booking }
  | { kind: "failed"; message: string };

const MISSING_START = "Escolha um dia e uma hora no futuro.";

export function ScheduleReservePage() {
  const { hubId = "", vehicleId = "" } = useParams();
  const [day, setDay] = useState("");
  const [time, setTime] = useState("");
  const [state, setState] = useState<ReserveState>({ kind: "idle" });
  const headingRef = useRef<HTMLHeadingElement>(null);
  const errorRef = useRef<HTMLParagraphElement>(null);

  useEffect(() => {
    if (state.kind === "booked") {
      headingRef.current?.focus();
    } else if (state.kind === "failed") {
      errorRef.current?.focus();
    }
  }, [state]);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const startsAt = lisbonToUtc(day, time);
    if (startsAt === null) {
      setState({ kind: "failed", message: MISSING_START });
      return;
    }
    setState({ kind: "loading" });
    try {
      setState({ kind: "booked", booking: await scheduleBooking(vehicleId, startsAt) });
    } catch (error) {
      setState({ kind: "failed", message: bookingErrorMessage(error) });
    }
  }

  if (state.kind === "booked") {
    return <Confirmation booking={state.booking} headingRef={headingRef} />;
  }

  return (
    <div className="page-narrow">
      <Link to={`/hubs/${encodeURIComponent(hubId)}/bicicletas`} className="back">
        Voltar às bicicletas
      </Link>
      <div className="page-head">
        <p className="eyebrow">Reservar bicicleta</p>
        <h1 className="page-title">Reservar para mais tarde</h1>
        <p className="lead">
          Hub <strong>{hubName(hubId)}</strong>. Escolha o dia e a hora a que quer começar.
        </p>
      </div>
      <form className="panel schedule-form" onSubmit={(event) => void handleSubmit(event)} noValidate>
        <div className="schedule-fields">
          <div className="field">
            <label htmlFor="reserve-day">Dia</label>
            <input
              id="reserve-day"
              type="date"
              min={todayInLisbon(new Date())}
              value={day}
              onChange={(event) => setDay(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="reserve-time">Hora</label>
            <input
              id="reserve-time"
              type="time"
              value={time}
              onChange={(event) => setTime(event.target.value)}
            />
          </div>
        </div>
        <p className="hint">Pagamento da caução simulado (cartão de demonstração)</p>
        <button type="submit" disabled={state.kind === "loading"}>
          {state.kind === "loading" ? "A reservar…" : "Confirmar reserva"}
        </button>
        {state.kind === "failed" && (
          <p ref={errorRef} tabIndex={-1} role="alert" className="form-error schedule-error">
            {state.message}
          </p>
        )}
      </form>
    </div>
  );
}

function Confirmation({
  booking,
  headingRef,
}: {
  booking: Booking;
  headingRef: React.RefObject<HTMLHeadingElement | null>;
}) {
  return (
    <div className="page-narrow">
      <div className="panel schedule-confirmation" role="status">
        <h2 ref={headingRef} tabIndex={-1}>
          Reserva confirmada.
        </h2>
        <p>
          A bicicleta {booking.vehicleCode} fica reservada das {formatTime(booking.startsAt)} às{" "}
          {formatTime(booking.endsAt)} de {formatDayMonth(booking.startsAt)}.
        </p>
        <p>Caução de {formatEuros(booking.depositCents)} pré-autorizada.</p>
        <Link to="/reservas">Ver as minhas reservas</Link>
      </div>
    </div>
  );
}
