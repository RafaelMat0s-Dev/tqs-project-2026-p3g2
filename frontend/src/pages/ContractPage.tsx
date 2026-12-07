import { type FormEvent, type InputHTMLAttributes, useEffect, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import {
  centsToEuros,
  type Contract,
  type ContractTerms,
  eurosToCents,
  formatCents,
  getContract,
  lisbonLocalToUtcIso,
  MAX_INTEGER,
  publishContract,
} from "../api/contract";
import { useStaffSession } from "../session/StaffSession";

const dateFormat = new Intl.DateTimeFormat("pt-PT", { dateStyle: "long", timeZone: "Europe/Lisbon" });
const dateTimeFormat = new Intl.DateTimeFormat("pt-PT", {
  dateStyle: "long",
  timeStyle: "short",
  timeZone: "Europe/Lisbon",
});

type ContractState = { kind: "loading" } | { kind: "loaded"; contract: Contract } | { kind: "failed" };
type Message = { kind: "ok" | "error"; text: string };

type TermKey = keyof ContractTerms;
type FieldKey = TermKey | "effectiveFrom";
type FormValues = Record<FieldKey, string>;
type FieldErrors = Partial<Record<FieldKey, string>>;

interface FieldSpec {
  key: TermKey;
  label: string;
  money?: boolean;
  min?: number;
  max?: number;
}

const FORM_GROUPS: { legend: string; fields: FieldSpec[] }[] = [
  {
    legend: "Tarifário",
    fields: [
      { key: "unlockFeeCents", label: "Desbloqueio (€)", money: true },
      { key: "perMinuteCents", label: "Preço por minuto (€)", money: true },
      { key: "depositCents", label: "Caução (€)", money: true },
    ],
  },
  {
    legend: "Sobretaxa",
    fields: [
      { key: "surchargePerMinuteCents", label: "Sobretaxa por minuto (€)", money: true },
      { key: "surchargeToleranceMinutes", label: "Tolerância da sobretaxa (min)", min: 0 },
      { key: "surchargeCapCents", label: "Limite da sobretaxa (€)", money: true },
    ],
  },
  {
    legend: "Prazos de reparação",
    fields: [
      { key: "slaCriticalHours", label: "Prazo crítico (h de operação)", min: 1 },
      { key: "slaNormalHours", label: "Prazo normal (h de operação)", min: 1 },
      { key: "slaPlannedHours", label: "Prazo planeado (h de operação)", min: 1 },
    ],
  },
  {
    legend: "Regras de uso",
    fields: [
      { key: "minimumBatteryPercentage", label: "Bateria mínima para reservar (%)", min: 0, max: 100 },
      { key: "pickupWindowMinutes", label: "Janela de levantamento (min)", min: 1 },
      { key: "minimumAge", label: "Idade mínima para reservar (anos)", min: 0 },
      { key: "adultAge", label: "Idade adulta (anos)", min: 0 },
    ],
  },
];

const FIELD_SPECS = FORM_GROUPS.flatMap((group) => group.fields);

function isInForce(contract: Contract): boolean {
  return new Date(contract.effectiveFrom).getTime() <= Date.now();
}

function formValuesFrom(contract: Contract): FormValues {
  const values = { effectiveFrom: "" } as FormValues;
  for (const spec of FIELD_SPECS) {
    const value = contract[spec.key];
    values[spec.key] = spec.money ? centsToEuros(value) : String(value);
  }
  return values;
}

function parseInteger(text: string): number | undefined {
  const trimmed = text.trim();
  if (!/^\d{1,10}$/.test(trimmed)) {
    return undefined;
  }
  const value = Number.parseInt(trimmed, 10);
  return value <= MAX_INTEGER ? value : undefined;
}

function integerError(spec: FieldSpec, value: number | undefined): string | undefined {
  const min = spec.min ?? 0;
  if (value === undefined || value < min) {
    return `Indique um número inteiro igual ou superior a ${min}.`;
  }
  if (spec.max !== undefined && value > spec.max) {
    return `Indique um número inteiro entre ${min} e ${spec.max}.`;
  }
  return undefined;
}

export function validate(
  values: FormValues,
  now: number,
): { terms?: ContractTerms; effectiveFrom?: string; errors: FieldErrors } {
  const errors: FieldErrors = {};
  const terms = {} as ContractTerms;
  for (const spec of FIELD_SPECS) {
    const text = values[spec.key];
    if (spec.money) {
      const cents = eurosToCents(text);
      if (cents === undefined) {
        errors[spec.key] =
          "Indique um valor em euros igual ou superior a 0, com vírgula e até 2 casas decimais.";
      } else {
        terms[spec.key] = cents;
      }
    } else {
      const value = parseInteger(text);
      const error = integerError(spec, value);
      if (error === undefined && value !== undefined) {
        terms[spec.key] = value;
      } else {
        errors[spec.key] = error;
      }
    }
  }
  if (errors.minimumAge === undefined && errors.adultAge === undefined && terms.adultAge < terms.minimumAge) {
    errors.adultAge = "A idade adulta não pode ser inferior à idade mínima para reservar.";
  }
  const effectiveFrom = lisbonLocalToUtcIso(values.effectiveFrom);
  if (effectiveFrom === undefined) {
    errors.effectiveFrom = "Indique a data e a hora de entrada em vigor.";
  } else if (new Date(effectiveFrom).getTime() < now) {
    errors.effectiveFrom = "A data de entrada em vigor não pode estar no passado.";
  }
  if (Object.keys(errors).length > 0) {
    return { errors };
  }
  return { terms, effectiveFrom, errors };
}

function withRule(text: string, error: ApiError): string {
  return error.rule ? `${text} (regra ${error.rule})` : text;
}

export function publishErrorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    switch (error.status) {
      case 400:
        return "Os dados enviados não são válidos. Verifique os campos e tente de novo.";
      case 403:
        return "Sem permissão para publicar. Só a administradora pode publicar uma nova versão do contrato.";
      case 409:
        return withRule(
          "Foi publicada outra versão entretanto. Recarregue a página para ver o contrato atual e tente de novo.",
          error,
        );
      case 422:
        return withRule(error.problem.detail ?? "Os valores não cumprem as regras do contrato.", error);
    }
  }
  return "Não foi possível publicar a nova versão. Tente novamente dentro de momentos.";
}

export function ContractPage() {
  const { session } = useStaffSession();
  const canPublish = session.status === "signed-in" && session.account.role === "ADMINISTRATOR";
  const [state, setState] = useState<ContractState>({ kind: "loading" });
  const [message, setMessage] = useState<Message>();

  useEffect(() => {
    let active = true;
    getContract()
      .then((contract) => active && setState({ kind: "loaded", contract }))
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  const contract = state.kind === "loaded" ? state.contract : undefined;
  const pending = contract !== undefined && !isInForce(contract);

  function handlePublished(published: Contract) {
    setState({ kind: "loaded", contract: published });
    setMessage({
      kind: "ok",
      text: `Versão ${published.version} publicada. Entra em vigor a ${dateTimeFormat.format(new Date(published.effectiveFrom))}.`,
    });
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Contrato</p>
        <h1 className="page-title">{pending ? "Nova versão do contrato" : "Contrato em vigor"}</h1>
      </div>
      {message && (
        <p
          role={message.kind === "ok" ? "status" : "alert"}
          className={`notice ${message.kind === "ok" ? "form-ok" : "form-error"}`}
        >
          {message.text}
        </p>
      )}
      {state.kind === "loading" && (
        <p role="status" className="loading">
          A carregar o contrato…
        </p>
      )}
      {state.kind === "failed" && (
        <p role="alert" className="form-error">
          Não foi possível carregar o contrato.
        </p>
      )}
      {contract && <ContractDetails contract={contract} />}
      {contract && canPublish && (
        <PublishForm
          key={contract.version}
          contract={contract}
          onPublished={handlePublished}
          onMessage={setMessage}
        />
      )}
    </>
  );
}

function PublishForm({
  contract,
  onPublished,
  onMessage,
}: {
  contract: Contract;
  onPublished: (contract: Contract) => void;
  onMessage: (message: Message | undefined) => void;
}) {
  const [values, setValues] = useState<FormValues>(() => formValuesFrom(contract));
  const [errors, setErrors] = useState<FieldErrors>({});
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const result = validate(values, Date.now());
    setErrors(result.errors);
    if (result.terms === undefined || result.effectiveFrom === undefined) {
      onMessage({ kind: "error", text: "Corrija os campos assinalados." });
      return;
    }
    onMessage(undefined);
    setSubmitting(true);
    try {
      onPublished(await publishContract(contract, result.terms, result.effectiveFrom));
    } catch (error) {
      onMessage({ kind: "error", text: publishErrorMessage(error) });
      setSubmitting(false);
    }
  }

  function field(key: FieldKey, label: string, input: InputHTMLAttributes<HTMLInputElement>) {
    const id = `campo-${key}`;
    const error = errors[key];
    const hint = key === "effectiveFrom" ? "ajuda-effectiveFrom" : undefined;
    const describedBy = [hint, error ? `erro-${key}` : undefined].filter(Boolean).join(" ") || undefined;
    return (
      <div className="field" key={key}>
        <label htmlFor={id}>{label}</label>
        <input
          id={id}
          required
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          value={values[key]}
          onChange={(event) => setValues({ ...values, [key]: event.target.value })}
          {...input}
        />
        {key === "effectiveFrom" && (
          <p id="ajuda-effectiveFrom" className="hint">
            Hora de Lisboa. Não pode estar no passado.
          </p>
        )}
        {error && (
          <p id={`erro-${key}`} className="hint form-error">
            {error}
          </p>
        )}
      </div>
    );
  }

  return (
    <form
      className="panel panel-spaced"
      aria-labelledby="publicar-titulo"
      noValidate
      onSubmit={(event) => void handleSubmit(event)}
    >
      <h2 id="publicar-titulo">Publicar nova versão</h2>
      <p className="hint">
        Os campos começam com os valores da versão {contract.version}. As viagens já cobradas mantêm a versão
        com que foram cobradas.
      </p>
      {FORM_GROUPS.map((group) => (
        <fieldset key={group.legend} className="form-fieldset">
          <legend>{group.legend}</legend>
          <div className="form-grid">
            {group.fields.map((spec) =>
              field(spec.key, spec.label, {
                inputMode: spec.money ? "decimal" : "numeric",
                autoComplete: "off",
              }),
            )}
          </div>
        </fieldset>
      ))}
      <fieldset className="form-fieldset">
        <legend>Entrada em vigor</legend>
        <div className="form-grid">
          {field("effectiveFrom", "Entra em vigor (hora de Lisboa)", { type: "datetime-local" })}
          <div className="form-actions">
            <button type="submit" disabled={submitting}>
              Publicar nova versão
            </button>
          </div>
        </div>
      </fieldset>
    </form>
  );
}

function ContractDetails({ contract }: { contract: Contract }) {
  const since = new Date(contract.effectiveFrom);
  const groups = [
    {
      title: "Tarifário",
      rows: [
        ["Desbloqueio", formatCents(contract.unlockFeeCents)],
        ["Preço por minuto", formatCents(contract.perMinuteCents)],
        ["Caução", formatCents(contract.depositCents)],
      ],
    },
    {
      title: "Sobretaxa",
      rows: [
        ["Por minuto", formatCents(contract.surchargePerMinuteCents)],
        ["Tolerância", `${contract.surchargeToleranceMinutes} min`],
        ["Limite", formatCents(contract.surchargeCapCents)],
      ],
    },
    {
      title: "Prazos de reparação",
      rows: [
        ["Crítico", `${contract.slaCriticalHours} h de operação`],
        ["Normal", `${contract.slaNormalHours} h de operação`],
        ["Planeado", `${contract.slaPlannedHours} h de operação`],
      ],
    },
    {
      title: "Regras de uso",
      rows: [
        ["Bateria mínima para reservar", `${contract.minimumBatteryPercentage} %`],
        ["Janela de levantamento", `${contract.pickupWindowMinutes} min`],
        ["Idade mínima para reservar", `${contract.minimumAge} anos`],
        ["Idade adulta", `${contract.adultAge} anos`],
      ],
    },
  ];
  return (
    <>
      <p className="lead contract-version">
        Versão {contract.version}
        {isInForce(contract) ? (
          since.getUTCFullYear() > 1970 && <>, em vigor desde {dateFormat.format(since)}</>
        ) : (
          <>, entra em vigor a {dateTimeFormat.format(since)}</>
        )}
        .
      </p>
      <div className="facts-groups">
        {groups.map((group, index) => (
          <section key={group.title} className="panel" aria-labelledby={`grupo-${index}`}>
            <h2 id={`grupo-${index}`}>{group.title}</h2>
            <dl className="facts">
              {group.rows.map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          </section>
        ))}
      </div>
    </>
  );
}
