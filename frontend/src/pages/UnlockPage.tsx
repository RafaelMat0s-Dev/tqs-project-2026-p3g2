import { type FormEvent, useState } from "react";
import { Navigate, useParams } from "react-router";
import { readSession } from "../auth/session";
import { ApiError } from "../api/client";
import { type Trip, unlockReservation } from "../api/trips";
import "./UnlockPage.css";

type UnlockState =
  | { kind: "idle" }
  | { kind: "loading" }
  | { kind: "unlocked"; trip: Trip }
  | { kind: "failed"; message: string };

const timeFormat = new Intl.DateTimeFormat("pt-PT", {
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/Lisbon",
});

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 422 && error.rule === "BR6") {
      return (
        error.problem.detail ??
        "A sua reserva expirou porque passaram mais de 15 minutos. Faça uma nova reserva."
      );
    }
    if (error.status === 403) {
      return "Esta reserva pertence a outro hóspede.";
    }
    if (error.status === 404) {
      return "Não encontrámos esta reserva, ou ela já foi desbloqueada.";
    }
    if (error.status === 400) {
      return "O pedido não é válido. Abra de novo a página da sua reserva.";
    }
  }
  return "Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos.";
}

export function UnlockPage() {
  const session = readSession();
  if (session === null) {
    return <Navigate to="/login" replace />;
  }
  return <UnlockForm guestId={session.guestId} />;
}

function UnlockForm({ guestId }: { guestId: string }) {
  const { reservationId = "" } = useParams();
  const [state, setState] = useState<UnlockState>({ kind: "idle" });

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setState({ kind: "loading" });
    try {
      setState({ kind: "unlocked", trip: await unlockReservation(reservationId, guestId) });
    } catch (error) {
      setState({ kind: "failed", message: errorMessage(error) });
    }
  }

  if (state.kind === "unlocked") {
    return (
      <div className="denied">
        <h1 className="page-title">Boa viagem!</h1>
        <p role="status" className="lead">
          A sua viagem começou às {timeFormat.format(new Date(state.trip.startedAt))}.
        </p>
      </div>
    );
  }

  return (
    <div className="page-narrow">
      <div className="page-head">
        <p className="eyebrow">A sua reserva</p>
        <h1 className="page-title">Desbloquear bicicleta</h1>
        <p className="lead">Tem 15 minutos a partir do início da reserva para desbloquear a bicicleta.</p>
      </div>
      <form className="panel unlock-form" onSubmit={(event) => void handleSubmit(event)}>
        <button type="submit" disabled={state.kind === "loading"}>
          {state.kind === "loading" ? "A desbloquear…" : "Desbloquear bicicleta"}
        </button>
        {state.kind === "failed" && (
          <p role="alert" className="form-error">
            {state.message}
          </p>
        )}
      </form>
    </div>
  );
}
