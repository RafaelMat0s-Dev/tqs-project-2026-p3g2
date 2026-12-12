import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import { forceCloseTrip, listTripsInProgress, type TripInProgress } from "../api/trips";
import { formatWhen } from "../components/TicketBadges";
import { hubName, useHubs } from "../data/hubs";
import { formatEuros } from "../time/lisbon";
import { type Load } from "./load";
import "./TicketsPage.css";

interface Notice {
  kind: "ok" | "error";
  text: string;
}

const ALREADY_ENDED = "Esta viagem já tinha terminado. A lista foi atualizada.";
const FAILED = "Não foi possível fazer o fecho forçado. Tente de novo.";

export function formatElapsed(totalSeconds: number): string {
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  return hours > 0 ? `${hours} h ${String(minutes).padStart(2, "0")} min` : `${minutes} min`;
}

export function TripsInProgressPage() {
  const [trips, setTrips] = useState<Load<TripInProgress[]>>({ kind: "loading" });
  const [version, setVersion] = useState(0);
  const [confirmingId, setConfirmingId] = useState<string | null>(null);
  const [sendingId, setSendingId] = useState<string | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  const noticeRef = useRef<HTMLParagraphElement>(null);
  const network = useHubs();

  useEffect(() => {
    if (notice !== null) {
      noticeRef.current?.focus();
    }
  }, [notice]);

  useEffect(() => {
    let active = true;
    listTripsInProgress()
      .then((value) => active && setTrips({ kind: "loaded", value }))
      .catch(() => active && setTrips({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, [version]);

  function reload() {
    setVersion((current) => current + 1);
  }

  function retry() {
    setTrips({ kind: "loading" });
    reload();
  }

  async function forceClose(trip: TripInProgress) {
    setSendingId(trip.id);
    setNotice(null);
    try {
      const closed = await forceCloseTrip(trip.id);
      setNotice({
        kind: "ok",
        text: `Viagem da ${trip.vehicleCode} encerrada. Encargo: ${formatEuros(closed.chargeCents)}.`,
      });
      setTrips((current) =>
        current.kind === "loaded"
          ? { kind: "loaded", value: current.value.filter((candidate) => candidate.id !== trip.id) }
          : current,
      );
      reload();
    } catch (error) {
      const gone = error instanceof ApiError && (error.status === 409 || error.status === 404);
      setNotice({ kind: "error", text: gone ? ALREADY_ENDED : FAILED });
      if (gone) {
        reload();
      }
    } finally {
      setSendingId(null);
      setConfirmingId(null);
    }
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Operações</p>
        <h1 className="page-title">Viagens em curso</h1>
        <p className="lead">
          Da mais antiga para a mais recente. O fecho forçado encerra uma viagem abandonada e cobra até ao
          instante do fecho.
        </p>
      </div>
      <section className="panel" aria-labelledby="viagens-em-curso">
        <h2 id="viagens-em-curso">
          {trips.kind === "loaded" ? `Viagens em curso (${trips.value.length})` : "Viagens em curso"}
        </h2>
        {notice && (
          <p
            key={notice.text}
            ref={noticeRef}
            tabIndex={-1}
            role={notice.kind === "ok" ? "status" : "alert"}
            className={`notice ${notice.kind === "ok" ? "form-ok" : "form-error"}`}
          >
            {notice.text}
          </p>
        )}
        {trips.kind === "loading" && (
          <p role="status" className="loading">
            A carregar as viagens…
          </p>
        )}
        {trips.kind === "failed" && (
          <div className="notice">
            <p role="alert" className="form-error">
              Não foi possível carregar as viagens em curso.
            </p>
            <button type="button" className="button-small" onClick={retry}>
              Tentar de novo
            </button>
          </div>
        )}
        {trips.kind === "loaded" && trips.value.length === 0 && (
          <p className="hint">Não há viagens em curso.</p>
        )}
        {trips.kind === "loaded" && trips.value.length > 0 && (
          <ul className="tickets-list" aria-label="Viagens em curso">
            {trips.value.map((trip) => (
              <li key={trip.id} className="tickets-card">
                <div className="tickets-card-head">
                  <h3>{trip.vehicleCode}</h3>
                </div>
                <p className="tickets-vehicle">Partiu de {hubName(trip.originHubCode, network)}</p>
                <p className="hint">
                  Desde <time dateTime={trip.startedAt}>{formatWhen(trip.startedAt)}</time> · em curso há{" "}
                  {formatElapsed(trip.elapsedSeconds)}
                </p>
                {confirmingId === trip.id ? (
                  <div className="notice">
                    <p>
                      Encerrar a viagem da {trip.vehicleCode}? O encargo é calculado até agora e a bicicleta
                      fica disponível, ou em manutenção se tiver um bilhete aberto.
                    </p>
                    <button
                      type="button"
                      className="button-small"
                      disabled={sendingId !== null}
                      onClick={() => void forceClose(trip)}
                    >
                      {sendingId === trip.id ? "A encerrar…" : "Confirmar fecho forçado"}
                    </button>{" "}
                    <button
                      type="button"
                      className="button-small"
                      disabled={sendingId !== null}
                      onClick={() => setConfirmingId(null)}
                    >
                      Cancelar
                    </button>
                  </div>
                ) : (
                  <button
                    type="button"
                    className="button-small"
                    disabled={sendingId !== null}
                    onClick={() => {
                      setNotice(null);
                      setConfirmingId(trip.id);
                    }}
                  >
                    Fecho forçado
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
