import { type FormEvent, useState } from "react";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import type { Location } from "../api/locations";
import { type ReturnRefusal, returnTrip, type TripReturn } from "../api/trips";

const meters = new Intl.NumberFormat("pt-PT", { maximumFractionDigits: 0 });

export function formatDuration(totalSeconds: number): string {
  const minutes = Math.floor(totalSeconds / 60);
  const seconds = totalSeconds % 60;
  return `${minutes} min ${String(seconds).padStart(2, "0")} s`;
}

interface Alternative {
  code: string;
  name: string;
  distance: number;
}

interface Refused {
  kind: "refused";
  message: string;
  alternative?: Alternative;
  contact?: string;
}

type Outcome = { kind: "idle" } | { kind: "sending" } | Refused | { kind: "failed"; message: string };

function Refusal({ outcome, onChoose }: { outcome: Refused; onChoose: (code: string) => void }) {
  const { alternative, contact } = outcome;
  return (
    <div role="alert" className="trip-return-refusal">
      <p>{outcome.message}</p>
      {alternative !== undefined && (
        <button type="button" onClick={() => onChoose(alternative.code)}>
          {`Devolver em ${alternative.name} (a ${meters.format(alternative.distance)} m)`}
        </button>
      )}
      {alternative === undefined && contact !== undefined && (
        <p>
          Contacto do operador: <a href={`mailto:${contact}`}>{contact}</a>
        </p>
      )}
    </div>
  );
}

function refusalOf(error: unknown): Outcome {
  if (!(error instanceof ApiError)) {
    return {
      kind: "failed",
      message: "Não foi possível devolver a bicicleta. Verifique a ligação e tente de novo.",
    };
  }
  const refusal = error.problem as ReturnRefusal;
  if (error.status === 422 && refusal.rule === "BR12") {
    if (refusal.alternativeHubCode !== undefined && refusal.alternativeHubName !== undefined) {
      return {
        kind: "refused",
        message: error.message,
        alternative: {
          code: refusal.alternativeHubCode,
          name: refusal.alternativeHubName,
          distance: refusal.alternativeHubDistanceMeters ?? 0,
        },
      };
    }
    return { kind: "refused", message: error.message, contact: refusal.operatorContact };
  }
  if (error.status === 409) {
    return { kind: "failed", message: "Esta viagem já foi terminada. Atualize a página para ver o encargo." };
  }
  return { kind: "failed", message: error.message };
}

interface ReturnFormProps {
  tripId: string;
  hubs: Location[];
  onReturned: (tripReturn: TripReturn) => void;
}

export function ReturnForm({ tripId, hubs, onReturned }: ReturnFormProps) {
  const [hubCode, setHubCode] = useState("");
  const [outcome, setOutcome] = useState<Outcome>({ kind: "idle" });

  async function send(code: string) {
    setOutcome({ kind: "sending" });
    try {
      onReturned(await returnTrip(tripId, code));
    } catch (error) {
      setOutcome(refusalOf(error));
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void send(hubCode);
  }

  function chooseAlternative(code: string) {
    setHubCode(code);
    void send(code);
  }

  return (
    <section className="panel trip-return" aria-labelledby="trip-return-title">
      <h2 id="trip-return-title">Devolver a bicicleta</h2>
      <form className="trip-return-form" onSubmit={handleSubmit}>
        <label htmlFor="trip-return-hub">Em que hub vai deixar a bicicleta?</label>
        <select
          id="trip-return-hub"
          required
          value={hubCode}
          onChange={(event) => setHubCode(event.target.value)}
        >
          <option value="">Escolha um hub</option>
          {hubs.map((hub) => (
            <option key={hub.code} value={hub.code}>
              {`${hub.name} (${hub.freeDocks} ${hub.freeDocks === 1 ? "doca livre" : "docas livres"})`}
            </option>
          ))}
        </select>
        <button type="submit" disabled={outcome.kind === "sending"}>
          {outcome.kind === "sending" ? "A devolver…" : "Devolver a bicicleta"}
        </button>
      </form>
      <div aria-live="polite">
        {outcome.kind === "refused" && <Refusal outcome={outcome} onChoose={chooseAlternative} />}
        {outcome.kind === "failed" && (
          <p role="alert" className="form-error">
            {outcome.message}
          </p>
        )}
      </div>
    </section>
  );
}

export function TripSummary({ tripReturn, hubName }: { tripReturn: TripReturn; hubName: string }) {
  return (
    <section className="panel trip-summary" aria-labelledby="trip-summary-title">
      <h2 id="trip-summary-title">Encargo da viagem</h2>
      <p>
        Devolveu a bicicleta em {hubName} ao fim de {formatDuration(tripReturn.durationSeconds)}.
      </p>
      <dl className="trip-charge">
        <dt>Desbloqueio</dt>
        <dd>{formatCents(tripReturn.unlockFeeCents)}</dd>
        <dt>{`Tempo (${tripReturn.chargedMinutes} ${tripReturn.chargedMinutes === 1 ? "minuto iniciado" : "minutos iniciados"})`}</dt>
        <dd>{formatCents(tripReturn.timeCents)}</dd>
        <dt>Total</dt>
        <dd className="trip-charge-total">{formatCents(tripReturn.chargeCents)}</dd>
      </dl>
    </section>
  );
}
