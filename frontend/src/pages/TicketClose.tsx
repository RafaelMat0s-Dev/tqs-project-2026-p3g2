import { type FormEvent, useEffect, useRef, useState } from "react";
import { ApiError } from "../api/client";
import { closeTicket, type Ticket } from "../api/tickets";
import { FieldError } from "../components/FieldError";

const MAX_RESOLUTION = 500;
const CLOSE_FAILED = "Não foi possível fechar o bilhete. Tente novamente dentro de momentos.";
const RESOLUTION_REQUIRED = "Descreva o que fez.";

export function TicketClose({
  ticket,
  open,
  blocked,
  onOpen,
  onCancel,
  onClosed,
  onGone,
  onSending,
}: {
  ticket: Ticket;
  open: boolean;
  blocked: boolean;
  onOpen: () => void;
  onCancel: () => void;
  onClosed: (closed: Ticket) => void;
  onGone: () => void;
  onSending: (sending: boolean) => void;
}) {
  const buttonRef = useRef<HTMLButtonElement>(null);
  const focusButton = useRef(false);

  useEffect(() => {
    if (focusButton.current && !open) {
      focusButton.current = false;
      buttonRef.current?.focus();
    }
  }, [open]);

  if (!open) {
    return (
      <div className="tickets-close">
        <button ref={buttonRef} type="button" className="button-small" disabled={blocked} onClick={onOpen}>
          Fechar bilhete <span className="visually-hidden">da {ticket.vehicleCode}</span>
        </button>
      </div>
    );
  }

  return (
    <CloseForm
      ticket={ticket}
      onCancel={() => {
        focusButton.current = true;
        onCancel();
      }}
      onClosed={onClosed}
      onGone={onGone}
      onSending={onSending}
    />
  );
}

function CloseForm({
  ticket,
  onCancel,
  onClosed,
  onGone,
  onSending,
}: {
  ticket: Ticket;
  onCancel: () => void;
  onClosed: (closed: Ticket) => void;
  onGone: () => void;
  onSending: (sending: boolean) => void;
}) {
  const [resolution, setResolution] = useState("");
  const [fieldError, setFieldError] = useState(false);
  const [failed, setFailed] = useState(false);
  const [sending, setSending] = useState(false);
  const sendingRef = useRef(false);
  const boxRef = useRef<HTMLTextAreaElement>(null);
  const boxId = `resolucao-${ticket.id}`;
  const hintId = `dica-${boxId}`;
  const errorId = `erro-${boxId}`;

  useEffect(() => {
    boxRef.current?.focus();
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (sendingRef.current) {
      return;
    }
    const text = resolution.trim();
    if (text === "") {
      setFieldError(true);
      boxRef.current?.focus();
      return;
    }
    setFieldError(false);
    setFailed(false);
    sendingRef.current = true;
    setSending(true);
    onSending(true);
    try {
      onClosed(await closeTicket(ticket.id, text));
    } catch (failure: unknown) {
      const status = failure instanceof ApiError ? failure.status : 0;
      if (status === 404) {
        onGone();
      } else if (status === 400) {
        setFieldError(true);
        boxRef.current?.focus();
      } else {
        setFailed(true);
        boxRef.current?.focus();
      }
    } finally {
      sendingRef.current = false;
      setSending(false);
      onSending(false);
    }
  }

  return (
    <form className="tickets-close" noValidate onSubmit={(event) => void submit(event)}>
      <div className="field">
        <label htmlFor={boxId}>O que fez?</label>
        <textarea
          id={boxId}
          ref={boxRef}
          rows={4}
          maxLength={MAX_RESOLUTION}
          aria-invalid={fieldError ? true : undefined}
          aria-describedby={[hintId, fieldError ? errorId : undefined].filter(Boolean).join(" ")}
          value={resolution}
          onChange={(event) => setResolution(event.target.value)}
        />
        <p id={hintId} className="hint">
          Até {MAX_RESOLUTION} caracteres.
        </p>
        {fieldError && <FieldError id={errorId}>{RESOLUTION_REQUIRED}</FieldError>}
      </div>
      <div className="tickets-close-actions">
        <button type="submit" className="button-small" disabled={sending}>
          Confirmar fecho
        </button>
        <button type="button" className="button-small button-secondary" disabled={sending} onClick={onCancel}>
          Cancelar
        </button>
      </div>
      {failed && (
        <p role="alert" className="notice form-error">
          {CLOSE_FAILED}
        </p>
      )}
    </form>
  );
}
