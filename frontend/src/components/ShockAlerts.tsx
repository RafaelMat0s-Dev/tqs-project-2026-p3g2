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

export function ShockAlerts() {
  const { session } = useStaffSession();
  const network = useHubs();
  const [alerts, setAlerts] = useState<Alert[]>([]);
  const [now, setNow] = useState(() => Date.now());
  const [message, setMessage] = useState<string | null>(null);
  const [retryable, setRetryable] = useState(false);
  const [ackMessage, setAckMessage] = useState<string | null>(null);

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
      });
  }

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
      {alerts.map((alert) => (
        <div key={alert.id} role="alert" className="shock-alert">
          <span>
            Choque · {alert.vehicleCode} · {hubName(alert.hubId, network)} · há{" "}
            {Math.max(0, Math.floor((now - new Date(alert.detectedAt).getTime()) / MS_PER_SECOND))} s
          </span>
          {canConfirm && (
            <button type="button" className="button-small" onClick={() => confirm(alert.id)}>
              Confirmar
            </button>
          )}
        </div>
      ))}
    </div>
  );
}
