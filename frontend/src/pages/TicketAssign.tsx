import { type FormEvent, useEffect, useRef, useState } from "react";
import { ApiError } from "../api/client";
import { assignTicket, type Technician, type Ticket, type TicketAssignee } from "../api/tickets";
import { FieldError } from "../components/FieldError";

export type Load<T> = { kind: "loading" } | { kind: "loaded"; value: T } | { kind: "failed" };

interface Message {
  kind: "ok" | "error";
  text: string;
}

const NOT_TECHNICIAN = "Esta conta já não é de um técnico ativo. A lista foi atualizada.";
const ASSIGN_FAILED = "Não foi possível atribuir o bilhete. Tente novamente dentro de momentos.";

export function TicketAssign({
  ticket,
  technicians,
  onRetryTechnicians,
  onChanged,
  onNotOpen,
}: {
  ticket: Ticket;
  technicians: Load<Technician[]>;
  onRetryTechnicians: () => void;
  onChanged: () => void;
  onNotOpen: () => void;
}) {
  const [override, setOverride] = useState<{ base: string | null; who: TicketAssignee } | null>(null);
  const current =
    override && (ticket.assignee?.id ?? null) === override.base ? override.who : (ticket.assignee ?? null);
  const [chosenId, setTechnicianId] = useState(ticket.assignee?.id ?? "");
  const technicianId =
    technicians.kind === "loaded" && !technicians.value.some((t) => t.id === chosenId) ? "" : chosenId;
  const [error, setError] = useState<string | undefined>();
  const [message, setMessage] = useState<Message | null>(null);
  const [sending, setSending] = useState(false);
  const [editing, setEditing] = useState(ticket.assignee == null);
  const [focusTarget, setFocusTarget] = useState<"select" | "reassign" | null>(null);
  const reassignRef = useRef<HTMLButtonElement>(null);
  const sendingRef = useRef(false);
  const selectRef = useRef<HTMLSelectElement>(null);
  const messageRef = useRef<HTMLParagraphElement>(null);
  const selectId = `tecnico-${ticket.id}`;
  const errorId = `erro-${selectId}`;

  useEffect(() => {
    if (message !== null) {
      messageRef.current?.focus();
    }
  }, [message]);

  useEffect(() => {
    if (focusTarget === "select") {
      selectRef.current?.focus();
    } else if (focusTarget === "reassign") {
      reassignRef.current?.focus();
    }
  }, [focusTarget]);

  function startReassign() {
    setTechnicianId(current?.id ?? "");
    setError(undefined);
    setMessage(null);
    setEditing(true);
    setFocusTarget("select");
  }

  function cancel() {
    setEditing(false);
    setError(undefined);
    setMessage(null);
    setFocusTarget("reassign");
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sendingRef.current) {
      return;
    }
    if (technicianId === "") {
      setError("Escolha um técnico.");
      selectRef.current?.focus();
      return;
    }
    setError(undefined);
    sendingRef.current = true;
    setSending(true);
    try {
      const updated = await assignTicket(ticket.id, technicianId);
      const chosen = technicians.kind === "loaded" ? technicians.value : [];
      const name = updated.assignee?.name ?? chosen.find((t) => t.id === technicianId)?.name;
      if (name) {
        setOverride({ base: ticket.assignee?.id ?? null, who: { id: technicianId, name } });
      }
      setMessage({
        kind: "ok",
        text: name
          ? `Bilhete da ${ticket.vehicleCode} atribuído a ${name}.`
          : `Bilhete da ${ticket.vehicleCode} atribuído.`,
      });
      setEditing(false);
      setFocusTarget(null);
      onChanged();
    } catch (failure: unknown) {
      const status = failure instanceof ApiError ? failure.status : 0;
      const notTechnician = failure instanceof ApiError && failure.rule === "ASSIGNEE_NOT_TECHNICIAN";
      if (notTechnician) {
        setMessage({ kind: "error", text: NOT_TECHNICIAN });
        onRetryTechnicians();
        onChanged();
      } else if (status === 404) {
        onNotOpen();
      } else {
        setMessage({ kind: "error", text: ASSIGN_FAILED });
      }
    } finally {
      sendingRef.current = false;
      setSending(false);
    }
  }

  return (
    <div className="tickets-assign">
      <p className="tickets-assignee">Técnico: {current?.name ?? "Sem técnico"}</p>
      {!editing && (
        <button
          ref={reassignRef}
          type="button"
          className="button-small button-secondary"
          onClick={startReassign}
        >
          Reatribuir
        </button>
      )}
      {editing && technicians.kind === "loading" && (
        <p role="status" className="loading">
          A carregar os técnicos…
        </p>
      )}
      {editing && technicians.kind === "failed" && (
        <div className="notice">
          <p role="alert" className="form-error">
            Não foi possível carregar os técnicos.
          </p>
          <button type="button" className="button-small" onClick={onRetryTechnicians}>
            Tentar de novo
          </button>
        </div>
      )}
      {editing && technicians.kind === "loaded" && technicians.value.length === 0 && (
        <p className="hint">Não há técnicos ativos. Peça à administradora para criar a conta.</p>
      )}
      {editing && technicians.kind === "loaded" && technicians.value.length > 0 && (
        <form noValidate onSubmit={(event) => void submit(event)}>
          <div className="field">
            <label htmlFor={selectId}>Técnico</label>
            <div className="tickets-assign-row">
              <select
                id={selectId}
                ref={selectRef}
                value={technicianId}
                aria-invalid={error ? true : undefined}
                aria-describedby={error ? errorId : undefined}
                onChange={(event) => setTechnicianId(event.target.value)}
              >
                <option value="">Escolher técnico…</option>
                {technicians.value.map((technician) => (
                  <option key={technician.id} value={technician.id}>
                    {technician.name}
                  </option>
                ))}
              </select>
              <button type="submit" className="button-small" disabled={sending}>
                Atribuir
              </button>
              {current && (
                <button
                  type="button"
                  className="button-small button-secondary"
                  disabled={sending}
                  onClick={cancel}
                >
                  Cancelar
                </button>
              )}
            </div>
            {error && <FieldError id={errorId}>{error}</FieldError>}
          </div>
        </form>
      )}
      {message && (
        <p
          ref={messageRef}
          tabIndex={-1}
          role={message.kind === "ok" ? "status" : "alert"}
          className={`notice ${message.kind === "ok" ? "form-ok" : "form-error"}`}
        >
          {message.text}
        </p>
      )}
    </div>
  );
}
