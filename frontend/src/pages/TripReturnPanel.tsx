import { type FormEvent, useState } from "react";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import type { Location } from "../api/locations";
import {
  type ReturnRefusal,
  returnTrip,
  type SettlementStatus,
  type TripReturn,
  type TripSettlement,
} from "../api/trips";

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
      {outcome.kind === "refused" && <Refusal outcome={outcome} onChoose={chooseAlternative} />}
      {outcome.kind === "failed" && (
        <p role="alert" className="form-error">
          {outcome.message}
        </p>
      )}
    </section>
  );
}

const PAYMENT_STATUS: Record<SettlementStatus, { label: string; tone: string }> = {
  CAPTURED: { label: "Pagamento concluído", tone: "ok" },
  CHARGED: { label: "Pagamento concluído", tone: "ok" },
  PENDING: { label: "Pagamento pendente", tone: "warn" },
  FAILED: { label: "Pagamento falhado", tone: "warn" },
  SETTLING: { label: "Pagamento em processamento", tone: "wait" },
};

function PaymentStatus({ settlement }: { settlement: TripSettlement | null | undefined }) {
  const status = settlement
    ? PAYMENT_STATUS[settlement.status]
    : { label: "Pagamento em processamento", tone: "wait" };
  return (
    <p className="trip-payment" data-tone={status.tone}>
      {status.label}
    </p>
  );
}

export function TripSummary({ tripReturn, hubName }: { tripReturn: TripReturn; hubName: string | null }) {
  return (
    <section className="panel trip-summary" aria-labelledby="trip-summary-title">
      <h2 id="trip-summary-title">Encargo da viagem</h2>
      <PaymentStatus settlement={tripReturn.settlement} />
      <p>
        {hubName === null
          ? `A viagem foi encerrada pelo operador ao fim de ${formatDuration(tripReturn.durationSeconds)}.`
          : `Devolveu a bicicleta em ${hubName} ao fim de ${formatDuration(tripReturn.durationSeconds)}.`}
      </p>
      <dl className="trip-charge">
        <dt>Desbloqueio</dt>
        <dd>{formatCents(tripReturn.unlockFeeCents)}</dd>
        <dt>{`Tempo (${minutes(tripReturn.chargedMinutes, "minuto iniciado", "minutos iniciados")})`}</dt>
        <dd>{formatCents(tripReturn.timeCents)}</dd>
        <dt>
          {tripReturn.surchargeMinutes > 0
            ? `Sobretaxa (${minutes(tripReturn.surchargeMinutes, "minuto", "minutos")} além da duração máxima)`
            : "Sobretaxa"}
        </dt>
        <dd>{formatCents(tripReturn.surchargeCents)}</dd>
        <dt className="trip-charge-total-label">Total</dt>
        <dd className="trip-charge-total">{formatCents(tripReturn.chargeCents)}</dd>
      </dl>
      <DepositSummary settlement={tripReturn.settlement ?? null} />
    </section>
  );
}

function minutes(count: number, singular: string, plural: string): string {
  return `${count} ${count === 1 ? singular : plural}`;
}

function DepositSummary({ settlement }: { settlement: TripSettlement | null }) {
  if (settlement === null) {
    return (
      <p className="trip-deposit-note">
        A liquidação da caução ainda não está disponível. Volte a abrir esta página dentro de momentos; se a
        mensagem continuar, contacte o operador.
      </p>
    );
  }
  if (settlement.status === "SETTLING" || settlement.status === "FAILED") {
    return (
      <>
        <h3>Caução</h3>
        <p className="trip-deposit-pending">
          {settlement.retrying
            ? `A liquidação da caução está a ser tentada de novo automaticamente. A devolução já ficou registada; a caução de ${formatCents(settlement.depositCents)} ainda não foi capturada nem libertada.`
            : `Não foi possível liquidar a caução automaticamente. A devolução ficou registada; contacte o operador.`}
        </p>
      </>
    );
  }
  return (
    <>
      <h3>Caução</h3>
      <dl className="trip-charge">
        <dt>Caução pré-autorizada</dt>
        <dd>{formatCents(settlement.depositCents)}</dd>
        <dt>Capturado da caução</dt>
        <dd>{formatCents(settlement.capturedCents)}</dd>
        <dt>Caução libertada</dt>
        <dd>{formatCents(settlement.releasedCents)}</dd>
        {settlement.status === "CHARGED" && (
          <>
            <dt>Cobrado à parte</dt>
            <dd>{formatCents(settlement.extraCents)}</dd>
          </>
        )}
        {settlement.status === "PENDING" && (
          <>
            <dt>Pendente</dt>
            <dd>{formatCents(settlement.extraCents)}</dd>
          </>
        )}
      </dl>
      {settlement.status === "PENDING" && (
        <p className="trip-deposit-pending">
          {`A cobrança à parte de ${formatCents(settlement.extraCents)} foi recusada. A devolução ficou registada e o valor fica pendente no seu histórico de encargos.`}
        </p>
      )}
    </>
  );
}
