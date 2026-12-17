import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { type GuestCharges, listMyCharges } from "../api/charges";
import { ApiError } from "../api/client";
import { formatCents } from "../api/contract";
import { listMyTrips, type Trip } from "../api/trips";
import { clearSession } from "../auth/session";
import { hubName } from "../data/hubs";
import { formatDayMonth, formatTime } from "../time/lisbon";
import { formatDuration } from "./TripReturnPanel";
import "./MyHistoryPage.css";

type HistoryState =
  { kind: "loading" } | { kind: "loaded"; trips: Trip[]; charges: GuestCharges } | { kind: "failed" };

function isOngoing(trip: Trip): boolean {
  return trip.status === "IN_PROGRESS" || (trip.status === undefined && (trip.tripReturn ?? null) === null);
}

function durationOf(trip: Trip): number {
  return trip.durationSeconds ?? trip.tripReturn?.durationSeconds ?? 0;
}

function unlockFeeOf(trip: Trip): number {
  return trip.unlockFeeCents ?? trip.tripReturn?.unlockFeeCents ?? 0;
}

function timeFeeOf(trip: Trip): number {
  return trip.timeCents ?? trip.tripReturn?.timeCents ?? 0;
}

function surchargeFeeOf(trip: Trip): number {
  return trip.surchargeCents ?? trip.tripReturn?.surchargeCents ?? 0;
}

function totalChargeOf(trip: Trip): number {
  return trip.chargeCents ?? trip.tripReturn?.chargeCents ?? 0;
}

function pendingOf(trip: Trip): number {
  return trip.pendingCents ?? trip.tripReturn?.settlement?.pendingCents ?? 0;
}

export function MyHistoryPage() {
  const navigate = useNavigate();
  const [state, setState] = useState<HistoryState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    Promise.all([listMyTrips(), listMyCharges()])
      .then(([trips, charges]) => {
        if (active) {
          setState({ kind: "loaded", trips, charges });
        }
      })
      .catch((error: unknown) => {
        if (!active) {
          return;
        }
        if (error instanceof ApiError && error.status === 401) {
          clearSession();
          void navigate("/login?sessao=terminou", { replace: true, state: { from: "/historico" } });
          return;
        }
        setState({ kind: "failed" });
      });
    return () => {
      active = false;
    };
  }, [navigate]);

  return (
    <>
      <div className="page-head">
        <p className="eyebrow">Hóspede</p>
        <h1 className="page-title">O meu histórico</h1>
      </div>
      <HistoryContent state={state} />
    </>
  );
}

function HistoryContent({ state }: { state: HistoryState }) {
  if (state.kind === "loading") {
    return (
      <p role="status" className="loading">
        A carregar o seu histórico…
      </p>
    );
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="notice form-error">
        Não foi possível carregar o histórico. Tente novamente dentro de momentos.
      </p>
    );
  }
  const { trips, charges } = state;
  const totalPending =
    charges.pendingCents > 0 ? charges.pendingCents : trips.reduce((sum, trip) => sum + pendingOf(trip), 0);

  return (
    <>
      {totalPending > 0 && (
        <div role="alert" className="history-pending-banner">
          <p className="history-pending-title">Tem um valor pendente por regularizar</p>
          <p className="history-pending-amount">{`Valor em falta: ${formatCents(totalPending)}`}</p>
        </div>
      )}
      {trips.length === 0 ? (
        <p role="status" className="notice">
          Ainda não tem viagens registadas.
        </p>
      ) : (
        <ul className="history-list" aria-label="O meu histórico de viagens">
          {trips.map((trip) => (
            <HistoryItem key={trip.id} trip={trip} />
          ))}
        </ul>
      )}
    </>
  );
}

function HistoryItem({ trip }: { trip: Trip }) {
  const ongoing = isOngoing(trip);
  const pendingCents = pendingOf(trip);
  const hasPending = pendingCents > 0;
  const settlementStatus = trip.tripReturn?.settlement?.status;
  const paid = settlementStatus === "CAPTURED" || settlementStatus === "CHARGED";
  const origin = hubName(trip.originHubCode);
  const returnHub = trip.tripReturn?.hubCode ? hubName(trip.tripReturn.hubCode) : null;

  return (
    <li className={`history-item${hasPending ? " history-item-pending" : ""}`}>
      <div className="history-item-head">
        <div>
          <span className="history-code">{trip.vehicleCode}</span>
          <p className="history-route">
            {returnHub !== null ? `${origin} → ${returnHub}` : `Partida em ${origin}`}
          </p>
        </div>
        <div className="history-badges">
          <span className="badge">{ongoing ? "Em curso" : "Terminada"}</span>
          {hasPending && <span className="badge badge-off history-badge-pending">Encargo pendente</span>}
          {!hasPending && paid && <span className="badge">Pagamento concluído</span>}
        </div>
      </div>

      <p className="history-meta">
        {`Início: ${formatTime(trip.startedAt)} de ${formatDayMonth(trip.startedAt)} · Duração: ${formatDuration(durationOf(trip))}`}
      </p>

      <dl className="history-charge">
        <div>
          <dt>Desbloqueio</dt>
          <dd>{formatCents(unlockFeeOf(trip))}</dd>
        </div>
        <div>
          <dt>Tempo</dt>
          <dd>{formatCents(timeFeeOf(trip))}</dd>
        </div>
        <div>
          <dt>Sobretaxa</dt>
          <dd>{formatCents(surchargeFeeOf(trip))}</dd>
        </div>
        <div className="history-charge-total">
          <dt>{ongoing ? "Total estimado" : "Total"}</dt>
          <dd>{formatCents(totalChargeOf(trip))}</dd>
        </div>
      </dl>

      {hasPending && (
        <p className="history-item-alert">{`Encargo pendente: ${formatCents(pendingCents)} em falta.`}</p>
      )}

      <Link to={`/viagens/${encodeURIComponent(trip.id)}`}>Ver viagem</Link>
    </li>
  );
}
