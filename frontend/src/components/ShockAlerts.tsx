import { useCallback, useEffect, useState } from "react";
import { acknowledgeAlert, type Alert, listAlerts } from "../api/alerts";
import { ApiError } from "../api/client";
import { hubName, useHubs } from "../data/hubs";
import { useStaffSession } from "../session/StaffSession";
import "./ShockAlerts.css";

const POLL_MS = 3000;
const MS_PER_SECOND = 1000;
const SERVER_ERROR = 500;
const UNAUTHORIZED = 401;
const FORBIDDEN = 403;
const CONFLICT = 409;
const SECONDS_PER_MINUTE = 60;
const SECONDS_PER_HOUR = 3600;
// Limite de apresentação (não é regra do contrato): evita que dezenas de alertas empurrem a frota para fora do ecrã.
const VISIBLE_ALERTS = 3;
const LIST_ID = "shock-alert-list";

function elapsedText(seconds: number): string {
  if (seconds < SECONDS_PER_MINUTE) {
    return `há ${seconds} s`;
  }
  if (seconds < SECONDS_PER_HOUR) {
    return `há ${Math.floor(seconds / SECONDS_PER_MINUTE)} min`;
  }
  return `há ${Math.floor(seconds / SECONDS_PER_HOUR)} h`;
}

export function ShockAlerts() {
  const { session } = useStaffSession();
  const network = useHubs();
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [now, setNow] = useState(() => Date.now());
  const [message, setMessage] = useState<string | null>(null);
  const [retryable, setRetryable] = useState(false);
  const [ackMessage, setAckMessage] = useState<string | null>(null);
  const [confirming, setConfirming] = useState<string[]>([]);
  const [showAll, setShowAll] = useState(false);

  const refresh = useCallback(() => {
    return listAlerts()
      .then((open) => {
        setNow(Date.now());
        setAlerts(open.filter((alert) => alert.acknowledgedAt === null));
        setMessage(null);
      })
      .catch((error: unknown) => {
        const status = error instanceof ApiError ? error.status : SERVER_ERROR;
        if (status === UNAUTHORIZED || status === FORBIDDEN) {
          setAlerts([]);
          setRetryable(false);
          setMessage("Sessão expirada ou sem permissão para ver os alertas.");
        } else if (status < SERVER_ERROR) {
          setAlerts([]);
          setMessage(null);
        } else {
          setRetryable(true);
          setMessage("Não foi possível obter os alertas.");
        }
      });
  }, []);

  useEffect(() => {
    void refresh();
    const timer = setInterval(() => void refresh(), POLL_MS);
    return () => clearInterval(timer);
  }, [refresh]);

  function confirm(id: string) {
    setAckMessage(null);
    setConfirming((current) => [...current, id]);
    acknowledgeAlert(id)
      .then(() => setAlerts((current) => current.filter((alert) => alert.id !== id)))
      .catch((error: unknown) => {
        const status = error instanceof ApiError ? error.status : SERVER_ERROR;
        setAckMessage(
          status === CONFLICT
            ? "Este alerta já foi confirmado."
            : status === FORBIDDEN
              ? "Não tem permissão para confirmar alertas."
              : "Não foi possível confirmar o alerta.",
        );
        void refresh();
      })
      .finally(() => setConfirming((current) => current.filter((pending) => pending !== id)));
  }

  const sorted = [...alerts].sort((a, b) => Date.parse(b.detectedAt) - Date.parse(a.detectedAt));
  const shown = showAll ? sorted : sorted.slice(0, VISIBLE_ALERTS);
  const canConfirm = session.status === "signed-in" && session.account.role === "COORDINATOR";
  if (alerts.length === 0 && message === null && ackMessage === null) {
    return null;
  }

  return (
    <div className="shock-alerts">
      {message !== null && (
        <div role="status" className="notice shock-error">
          <p className="form-error">{message}</p>
          {retryable && (
            <button type="button" className="button-small" onClick={() => void refresh()}>
              Tentar de novo
            </button>
          )}
        </div>
      )}
      {ackMessage !== null && (
        <p role="status" className="form-error">
          {ackMessage}
        </p>
      )}
      {alerts.length > 0 && (
        <p className="shock-total">
          {alerts.length === 1
            ? "1 alerta de choque por confirmar"
            : `${alerts.length} alertas de choque por confirmar`}
        </p>
      )}
      <div id={LIST_ID} className="shock-alert-list">
        {shown.map((alert, index) => (
          <div key={alert.id} className="shock-alert">
            <span role={index === 0 ? "alert" : undefined}>
              Choque · {alert.vehicleCode} · {hubName(alert.hubId, network)}
            </span>
            <span>
              {elapsedText(
                Math.max(0, Math.floor((now - new Date(alert.detectedAt).getTime()) / MS_PER_SECOND)),
              )}
            </span>
            {canConfirm && (
              <button
                type="button"
                className="button-small"
                aria-label={`Confirmar alerta da ${alert.vehicleCode}`}
                disabled={confirming.includes(alert.id)}
                onClick={() => confirm(alert.id)}
              >
                Confirmar
              </button>
            )}
          </div>
        ))}
      </div>
      {alerts.length > VISIBLE_ALERTS && (
        <button
          type="button"
          className="button-small shock-toggle"
          aria-expanded={showAll}
          aria-controls={LIST_ID}
          onClick={() => setShowAll((current) => !current)}
        >
          {showAll ? "Mostrar menos" : `Ver todos os alertas (${alerts.length})`}
        </button>
      )}
    </div>
  );
}
