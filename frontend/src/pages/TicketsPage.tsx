import { type FormEvent, useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import { type Contract, getContract } from "../api/contract";
import { type FleetVehicle, listFleet, STATUS_NAMES } from "../api/fleet";
import {
  listOpenTickets,
  openTicket,
  type Severity,
  SEVERITY_NAMES,
  SEVERITY_ORDER,
  type Ticket,
} from "../api/tickets";
import { typeLabel } from "../api/vehicles";
import { FieldError } from "../components/FieldError";
import { type VehicleChoice, VehicleCombobox } from "../components/VehicleCombobox";
import { hubName, useHubs, type HubOption } from "../data/hubs";
import "./TicketsPage.css";

const MAX_DESCRIPTION = 500;

const lisbonParts = new Intl.DateTimeFormat("pt-PT", {
  day: "2-digit",
  month: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: "Europe/Lisbon",
});

function when(instant: string): string {
  const parts = Object.fromEntries(
    lisbonParts.formatToParts(new Date(instant)).map((part) => [part.type, part.value]),
  );
  return `${parts.day}/${parts.month} às ${parts.hour}:${parts.minute}`;
}

const OPEN_ERRORS: Record<number, string> = {
  404: "Bicicleta não encontrada.",
  409: "Esta bicicleta já tem um bilhete aberto.",
  422: "Esta bicicleta foi abatida e não pode receber bilhetes.",
};

const OUT_OF_SERVICE = "A bicicleta saiu de serviço.";
const AFTER_TRIP = "A bicicleta entra em manutenção quando a viagem terminar.";
const CARD_AFTER_TRIP = "Entra em manutenção quando a viagem terminar.";

const STATE_CHANGED = "A bicicleta mudou de estado entretanto. A lista foi atualizada; tente de novo.";

const OPEN_FAILED = "Não foi possível abrir o bilhete. Tente novamente dentro de momentos.";

const SLA_HOURS: Record<Severity, (contract: Contract) => number> = {
  CRITICAL: (contract) => contract.slaCriticalHours,
  NORMAL: (contract) => contract.slaNormalHours,
  PLANNED: (contract) => contract.slaPlannedHours,
};

type Load<T> = { kind: "loading" } | { kind: "loaded"; value: T } | { kind: "failed" };

function keepLoaded<T>(current: Load<T>): Load<T> {
  return current.kind === "loaded" ? current : { kind: "failed" };
}

interface FormData {
  vehicles: FleetVehicle[];
  contract: Contract;
}

interface Message {
  kind: "ok" | "error";
  text: string;
}

export function TicketsPage() {
  const [tickets, setTickets] = useState<Load<Ticket[]>>({ kind: "loading" });
  const [formData, setFormData] = useState<Load<FormData>>({ kind: "loading" });
  const [version, setVersion] = useState(0);
  const network = useHubs();

  useEffect(() => {
    let active = true;
    listOpenTickets()
      .then((value) => active && setTickets({ kind: "loaded", value }))
      .catch(() => active && setTickets(keepLoaded));
    Promise.all([listFleet(), getContract()])
      .then(
        ([vehicles, contract]) => active && setFormData({ kind: "loaded", value: { vehicles, contract } }),
      )
      .catch(() => active && setFormData(keepLoaded));
    return () => {
      active = false;
    };
  }, [version]);

  function reload() {
    setVersion((current) => current + 1);
  }

  function retry() {
    setTickets({ kind: "loading" });
    setFormData({ kind: "loading" });
    reload();
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Manutenção</p>
        <h1 className="page-title">Bilhetes de manutenção</h1>
        <p className="lead">
          Abrir um bilhete tira a bicicleta de serviço e conta o prazo em horas de operação.
        </p>
      </div>
      <div className="tickets-layout">
        <section className="panel" aria-labelledby="novo-bilhete">
          <h2 id="novo-bilhete">Abrir bilhete</h2>
          {formData.kind === "loading" && (
            <p role="status" className="loading">
              A carregar as bicicletas…
            </p>
          )}
          {formData.kind === "failed" && (
            <LoadError text="Não foi possível carregar as bicicletas e o contrato." onRetry={retry} />
          )}
          {formData.kind === "loaded" && (
            <TicketForm
              data={formData.value}
              network={network}
              withTicket={tickets.kind === "loaded" ? tickets.value.map((ticket) => ticket.vehicleCode) : []}
              onChanged={reload}
            />
          )}
        </section>
        <OpenTickets
          state={tickets}
          vehicles={formData.kind === "loaded" ? formData.value.vehicles : []}
          network={network}
          onRetry={retry}
        />
      </div>
    </>
  );
}

function LoadError({ text, onRetry }: { text: string; onRetry: () => void }) {
  return (
    <div className="notice">
      <p role="alert" className="form-error">
        {text}
      </p>
      <button type="button" className="button-small" onClick={onRetry}>
        Tentar de novo
      </button>
    </div>
  );
}

interface FieldErrors {
  vehicle?: string;
  severity?: string;
  description?: string;
}

async function currentEffect(code: string): Promise<string | undefined> {
  try {
    const status = (await listFleet()).find((vehicle) => vehicle.code === code)?.status;
    if (status === "IN_USE") {
      return AFTER_TRIP;
    }
    return status === "MAINTENANCE" ? OUT_OF_SERVICE : undefined;
  } catch {
    return undefined;
  }
}

function vehicleLabel(vehicle: FleetVehicle, network: HubOption[]): string {
  return [hubName(vehicle.baseHubCode, network), typeLabel(vehicle.type), STATUS_NAMES[vehicle.status]].join(
    " · ",
  );
}

function TicketForm({
  data,
  network,
  withTicket,
  onChanged,
}: {
  data: FormData;
  network: HubOption[];
  withTicket: string[];
  onChanged: () => void;
}) {
  const [pickerKey, setPickerKey] = useState(0);
  const [vehicleCode, setVehicleCode] = useState("");
  const [severity, setSeverity] = useState<Severity | null>(null);
  const [description, setDescription] = useState("");
  const [errors, setErrors] = useState<FieldErrors>({});
  const [message, setMessage] = useState<Message | null>(null);
  const [sending, setSending] = useState(false);
  const pickerRef = useRef<HTMLInputElement>(null);
  const severityRef = useRef<HTMLInputElement>(null);
  const descriptionRef = useRef<HTMLTextAreaElement>(null);
  const messageRef = useRef<HTMLParagraphElement>(null);

  useEffect(() => {
    if (message !== null) {
      messageRef.current?.focus();
    }
  }, [message]);

  const candidates = data.vehicles
    .filter(
      (vehicle) =>
        vehicle.status !== "RETIRED" &&
        vehicle.status !== "MAINTENANCE" &&
        !withTicket.includes(vehicle.code),
    )
    .sort((a, b) => a.code.localeCompare(b.code, "pt-PT", { numeric: true }));
  const choices: VehicleChoice[] = candidates.map((vehicle) => ({
    value: vehicle.code,
    label: `${vehicle.code} · ${vehicleLabel(vehicle, network)}`,
    keys: [vehicle.code, hubName(vehicle.baseHubCode, network)],
  }));
  const chosen = candidates.some((vehicle) => vehicle.code === vehicleCode) ? vehicleCode : "";

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const text = description.trim();
    const found: FieldErrors = {
      vehicle: chosen === "" ? "Escolha uma bicicleta da lista." : undefined,
      severity: severity === null ? "Escolha a severidade." : undefined,
      description: text === "" ? "Descreva a avaria." : undefined,
    };
    setErrors(found);
    if (found.vehicle) {
      pickerRef.current?.focus();
      return;
    }
    if (severity === null) {
      severityRef.current?.focus();
      return;
    }
    if (found.description) {
      descriptionRef.current?.focus();
      return;
    }
    setSending(true);
    try {
      const ticket = await openTicket({ vehicleCode: chosen, severity, description: text });
      const effect = await currentEffect(ticket.vehicleCode);
      setMessage({
        kind: "ok",
        text: [`Bilhete aberto para a ${ticket.vehicleCode}.`, effect, `Prazo: ${when(ticket.deadline)}.`]
          .filter(Boolean)
          .join(" "),
      });
      setPickerKey((current) => current + 1);
      setVehicleCode("");
      setSeverity(null);
      setDescription("");
      onChanged();
    } catch (error: unknown) {
      const status = error instanceof ApiError ? error.status : 0;
      const stateChanged = error instanceof ApiError && error.rule === "VEHICLE_STATE_CHANGED";
      setMessage({
        kind: "error",
        text: stateChanged ? STATE_CHANGED : (OPEN_ERRORS[status] ?? OPEN_FAILED),
      });
      if (status in OPEN_ERRORS) {
        onChanged();
      }
    } finally {
      setSending(false);
    }
  }

  return (
    <form noValidate onSubmit={(event) => void submit(event)}>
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
      <div className="stack">
        <VehicleCombobox
          key={pickerKey}
          choices={choices}
          value={chosen}
          onChange={setVehicleCode}
          error={errors.vehicle}
          inputRef={pickerRef}
        />
        <fieldset
          className="form-fieldset tickets-severity"
          aria-describedby={errors.severity ? "erro-severidade" : undefined}
        >
          <legend>Severidade</legend>
          {SEVERITY_ORDER.map((option, index) => (
            <div key={option} className="tickets-radio">
              <input
                id={`severidade-${option}`}
                ref={index === 0 ? severityRef : undefined}
                type="radio"
                name="severidade"
                value={option}
                aria-invalid={errors.severity ? true : undefined}
                checked={severity === option}
                onChange={() => setSeverity(option)}
              />
              <label htmlFor={`severidade-${option}`}>
                {SEVERITY_NAMES[option]} — prazo de {SLA_HOURS[option](data.contract)} h de operação
              </label>
            </div>
          ))}
          {errors.severity && <FieldError id="erro-severidade">{errors.severity}</FieldError>}
        </fieldset>
        <div className="field">
          <label htmlFor="descricao">Descrição da avaria</label>
          <textarea
            id="descricao"
            ref={descriptionRef}
            rows={4}
            maxLength={MAX_DESCRIPTION}
            aria-invalid={errors.description ? true : undefined}
            aria-describedby={["contador-descricao", errors.description ? "erro-descricao" : undefined]
              .filter(Boolean)
              .join(" ")}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
          <p id="contador-descricao" className="hint">
            {description.length} de {MAX_DESCRIPTION} caracteres
          </p>
          {errors.description && <FieldError id="erro-descricao">{errors.description}</FieldError>}
        </div>
        <div>
          <button type="submit" className="button" disabled={sending}>
            Abrir bilhete
          </button>
        </div>
      </div>
    </form>
  );
}

function OpenTickets({
  state,
  vehicles,
  network,
  onRetry,
}: {
  state: Load<Ticket[]>;
  vehicles: FleetVehicle[];
  network: HubOption[];
  onRetry: () => void;
}) {
  return (
    <section className="panel" aria-labelledby="bilhetes-abertos">
      <h2 id="bilhetes-abertos">
        {state.kind === "loaded" ? `Bilhetes abertos (${state.value.length}), por prazo` : "Bilhetes abertos"}
      </h2>
      {state.kind === "loading" && (
        <p role="status" className="loading">
          A carregar os bilhetes…
        </p>
      )}
      {state.kind === "failed" && (
        <LoadError text="Não foi possível carregar os bilhetes." onRetry={onRetry} />
      )}
      {state.kind === "loaded" && state.value.length === 0 && (
        <p className="hint">Não há bilhetes abertos.</p>
      )}
      {state.kind === "loaded" && state.value.length > 0 && (
        <ul className="tickets-list" aria-label="Bilhetes abertos">
          {state.value.map((ticket) => {
            const vehicle = vehicles.find((candidate) => candidate.code === ticket.vehicleCode);
            return (
              <li key={ticket.id} className="tickets-card">
                <div className="tickets-card-head">
                  <h3>{ticket.vehicleCode}</h3>
                  <span className="badge">{SEVERITY_NAMES[ticket.severity]}</span>
                  {ticket.overdue && (
                    <span className="badge badge-off tickets-overdue">
                      <svg aria-hidden="true" viewBox="0 0 16 16" width="12" height="12">
                        <circle cx="8" cy="8" r="7" fill="none" stroke="currentColor" strokeWidth="2" />
                        <path d="M8 4v4.5l3 2" fill="none" stroke="currentColor" strokeWidth="2" />
                      </svg>
                      Fora do prazo
                    </span>
                  )}
                </div>
                {vehicle && <p className="tickets-vehicle">{vehicleLabel(vehicle, network)}</p>}
                {vehicle?.status === "IN_USE" && <p className="tickets-after-trip">{CARD_AFTER_TRIP}</p>}
                <p className="hint">
                  Prazo: <time dateTime={ticket.deadline}>{when(ticket.deadline)}</time> · Aberto:{" "}
                  <time dateTime={ticket.openedAt}>{when(ticket.openedAt)}</time>
                </p>
                <p className="tickets-description">{ticket.description}</p>
              </li>
            );
          })}
        </ul>
      )}
    </section>
  );
}
