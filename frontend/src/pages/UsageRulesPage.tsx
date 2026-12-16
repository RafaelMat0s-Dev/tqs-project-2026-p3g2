import { type FormEvent, useEffect, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import {
  type Contract,
  type ContractChange,
  type ContractHistoryEntry,
  formatCents,
  getContract,
  getContractVersions,
  updateUsageRules,
} from "../api/contract";
import { listLocations, type Location, updateHubCapacity } from "../api/locations";
import "./UsageRulesPage.css";

interface Notice {
  kind: "ok" | "error";
  text: string;
}

const dateTimeFormat = new Intl.DateTimeFormat("pt-PT", {
  dateStyle: "medium",
  timeStyle: "short",
  timeZone: "Europe/Lisbon",
});

const FIELD_LABELS: Record<string, { label: string; format: (value: string) => string }> = {
  unlockFeeCents: { label: "Desbloqueio", format: (v) => formatCents(Number(v)) },
  perMinuteCents: { label: "Preço por minuto", format: (v) => formatCents(Number(v)) },
  depositCents: { label: "Caução", format: (v) => formatCents(Number(v)) },
  surchargePerMinuteCents: { label: "Sobretaxa por minuto", format: (v) => formatCents(Number(v)) },
  surchargeToleranceMinutes: { label: "Tolerância da sobretaxa", format: (v) => `${v} min` },
  surchargeCapCents: { label: "Limite da sobretaxa", format: (v) => formatCents(Number(v)) },
  slaCriticalHours: { label: "Prazo crítico", format: (v) => `${v} h` },
  slaNormalHours: { label: "Prazo normal", format: (v) => `${v} h` },
  slaPlannedHours: { label: "Prazo planeado", format: (v) => `${v} h` },
  minimumBatteryPercentage: { label: "Bateria mínima", format: (v) => `${v} %` },
  pickupWindowMinutes: { label: "Janela de levantamento", format: (v) => `${v} min` },
  maxDurationMinutes: { label: "Duração máxima da reserva", format: (v) => `${v} min` },
  minimumAge: { label: "Idade mínima para reservar", format: (v) => `${v} anos` },
  adultAge: { label: "Idade adulta", format: (v) => `${v} anos` },
  consumptionHundredthsPerKm: { label: "Consumo por km (centésimos de pp)", format: (v) => v },
  consumptionHundredthsPerClimbMeter: {
    label: "Consumo por metro de subida (centésimos de pp)",
    format: (v) => v,
  },
  autonomyMarginTenthsPp: { label: "Margem de autonomia (décimos de pp)", format: (v) => v },
  returnDeadline: { label: "Hora-limite de regresso", format: (v) => v },
  roundTripSpeedKmh: { label: "Velocidade de ida e volta", format: (v) => `${v} km/h` },
};

function parseWholeNumber(text: string): number | undefined {
  const trimmed = text.trim();
  if (!/^\d{1,6}$/.test(trimmed)) {
    return undefined;
  }
  return Number.parseInt(trimmed, 10);
}

function apiErrorMessage(err: unknown, fallback: string): string {
  if (err instanceof ApiError) {
    const base = err.problem.detail ?? fallback;
    return err.rule ? `${base} (regra ${err.rule})` : base;
  }
  return fallback;
}

function formatChangeValue(field: string, value: string): string {
  const spec = FIELD_LABELS[field];
  return spec ? spec.format(value) : value;
}

function formatChangeLabel(field: string): string {
  return FIELD_LABELS[field]?.label ?? field;
}

export function UsageRulesPage() {
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [versions, setVersions] = useState<ContractHistoryEntry[]>([]);
  const [hubs, setHubs] = useState<Location[]>([]);
  const [maxDuration, setMaxDuration] = useState("");
  const [minimumAge, setMinimumAge] = useState("");
  const [adultAge, setAdultAge] = useState("");
  const [returnDeadline, setReturnDeadline] = useState("");
  const [roundTripSpeed, setRoundTripSpeed] = useState("");
  const [hubDocks, setHubDocks] = useState<Record<string, string>>({});
  const [rulesNotice, setRulesNotice] = useState<Notice | null>(null);
  const [hubsNotice, setHubsNotice] = useState<Notice | null>(null);
  const [savingRules, setSavingRules] = useState(false);
  const [savingHubCode, setSavingHubCode] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    Promise.all([getContract(), getContractVersions(), listLocations()])
      .then(([contract, history, locations]) => {
        if (!active) {
          return;
        }
        const onlyHubs = locations.filter((location) => location.kind === "HUB");
        setMaxDuration(String(contract.maxDurationMinutes));
        setMinimumAge(String(contract.minimumAge));
        setAdultAge(String(contract.adultAge));
        setReturnDeadline(contract.returnDeadline ?? "18:00");
        setRoundTripSpeed(String(contract.roundTripSpeedKmh ?? 15));
        setVersions(history);
        setHubs(onlyHubs);
        setHubDocks(Object.fromEntries(onlyHubs.map((hub) => [hub.code, String(hub.docks)])));
        setLoading(false);
      })
      .catch(() => {
        if (active) {
          setLoadError("Não foi possível carregar as regras de uso e os hubs.");
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, []);

  async function handleSaveRules(event: FormEvent) {
    event.preventDefault();
    const parsedDuration = parseWholeNumber(maxDuration);
    const parsedMinAge = parseWholeNumber(minimumAge);
    const parsedAdultAge = parseWholeNumber(adultAge);

    if (parsedDuration === undefined || parsedDuration < 30 || parsedDuration > 480) {
      setRulesNotice({
        kind: "error",
        text: "A duração máxima da reserva tem de estar entre 30 e 480 minutos (regra BR11).",
      });
      return;
    }
    if (parsedMinAge === undefined || parsedAdultAge === undefined) {
      setRulesNotice({ kind: "error", text: "Indique idades válidas em anos inteiros." });
      return;
    }
    if (parsedAdultAge < parsedMinAge) {
      setRulesNotice({
        kind: "error",
        text: "A idade adulta não pode ser inferior à idade mínima para reservar (regra BR14).",
      });
      return;
    }
    const trimmedDeadline = returnDeadline.trim();
    if (!/^([01]\d|2[0-3]):[0-5]\d$/.test(trimmedDeadline)) {
      setRulesNotice({
        kind: "error",
        text: "Indique a hora-limite de regresso no formato HH:MM (regra BR5).",
      });
      return;
    }
    const parsedSpeed = parseWholeNumber(roundTripSpeed);
    if (parsedSpeed === undefined || parsedSpeed < 1 || parsedSpeed > 100) {
      setRulesNotice({
        kind: "error",
        text: "A velocidade de ida e volta tem de estar entre 1 e 100 km/h (regra BR5).",
      });
      return;
    }

    setSavingRules(true);
    setRulesNotice(null);
    try {
      const published: Contract = await updateUsageRules({
        maxDurationMinutes: parsedDuration,
        minimumAge: parsedMinAge,
        adultAge: parsedAdultAge,
        returnDeadline: trimmedDeadline,
        roundTripSpeedKmh: parsedSpeed,
      });
      const history = await getContractVersions();
      setVersions(history);
      setMaxDuration(String(published.maxDurationMinutes));
      setMinimumAge(String(published.minimumAge));
      setAdultAge(String(published.adultAge));
      setReturnDeadline(published.returnDeadline ?? trimmedDeadline);
      setRoundTripSpeed(String(published.roundTripSpeedKmh ?? parsedSpeed));
      setRulesNotice({
        kind: "ok",
        text: `Versão ${published.version} publicada. Só se aplica às reservas criadas depois.`,
      });
    } catch (err: unknown) {
      setRulesNotice({
        kind: "error",
        text: apiErrorMessage(err, "Não foi possível gravar as regras de uso."),
      });
    } finally {
      setSavingRules(false);
    }
  }

  async function handleSaveHub(hub: Location) {
    const parsedDocks = parseWholeNumber(hubDocks[hub.code] ?? "");
    if (parsedDocks === undefined || parsedDocks < 4 || parsedDocks > 40) {
      setHubsNotice({
        kind: "error",
        text: "Um hub tem de ter entre 4 e 40 docas (regra BR12).",
      });
      return;
    }

    setSavingHubCode(hub.code);
    setHubsNotice(null);
    try {
      const updated = await updateHubCapacity(hub.code, parsedDocks);
      setHubs((current) => current.map((item) => (item.code === updated.code ? updated : item)));
      setHubDocks((current) => ({ ...current, [updated.code]: String(updated.docks) }));
      setHubsNotice({
        kind: "ok",
        text: `Lotação de ${updated.name} atualizada para ${updated.docks} docas.`,
      });
    } catch (err: unknown) {
      setHubsNotice({
        kind: "error",
        text: apiErrorMessage(err, `Não foi possível atualizar a lotação de ${hub.name}.`),
      });
    } finally {
      setSavingHubCode(null);
    }
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Gestão</p>
        <h1 className="page-title">Regras de uso e histórico</h1>
        <p className="lead">
          As alterações às regras aplicam-se apenas às reservas criadas depois de gravadas.
        </p>
      </div>

      {loading && (
        <p role="status" className="loading">
          A carregar as regras de uso…
        </p>
      )}

      {loadError !== null && (
        <p role="alert" className="form-error">
          {loadError}
        </p>
      )}

      {!loading && loadError === null && (
        <>
          <form
            className="panel usage-rules-form"
            aria-labelledby="regras-titulo"
            noValidate
            onSubmit={(event) => void handleSaveRules(event)}
          >
            <h2 id="regras-titulo">Regras de uso</h2>
            {rulesNotice && (
              <p
                role={rulesNotice.kind === "ok" ? "status" : "alert"}
                className={`notice ${rulesNotice.kind === "ok" ? "form-ok" : "form-error"}`}
              >
                {rulesNotice.text}
              </p>
            )}
            <div className="form-grid">
              <div className="field">
                <label htmlFor="regra-duracao">Duração máxima da reserva (min)</label>
                <input
                  id="regra-duracao"
                  aria-describedby="regra-duracao-ajuda"
                  type="number"
                  min={30}
                  max={480}
                  required
                  value={maxDuration}
                  onChange={(event) => setMaxDuration(event.target.value)}
                />
                <p id="regra-duracao-ajuda" className="hint">
                  Intervalo permitido: 30 a 480 minutos (regra BR11).
                </p>
              </div>
              <div className="field">
                <label htmlFor="regra-idade-minima">Idade mínima para reservar (anos)</label>
                <input
                  id="regra-idade-minima"
                  aria-describedby="regra-idade-minima-ajuda"
                  type="number"
                  min={0}
                  required
                  value={minimumAge}
                  onChange={(event) => setMinimumAge(event.target.value)}
                />
                <p id="regra-idade-minima-ajuda" className="hint">
                  Abaixo desta idade não se pode reservar (regra BR14).
                </p>
              </div>
              <div className="field">
                <label htmlFor="regra-idade-adulta">Idade adulta (anos)</label>
                <input
                  id="regra-idade-adulta"
                  aria-describedby="regra-idade-adulta-ajuda"
                  type="number"
                  min={0}
                  required
                  value={adultAge}
                  onChange={(event) => setAdultAge(event.target.value)}
                />
                <p id="regra-idade-adulta-ajuda" className="hint">
                  Igual ou superior à idade mínima (regra BR14).
                </p>
              </div>
              <div className="field">
                <label htmlFor="regra-hora-limite">Hora-limite de regresso (HH:MM)</label>
                <input
                  id="regra-hora-limite"
                  aria-describedby="regra-hora-limite-ajuda"
                  type="text"
                  inputMode="numeric"
                  placeholder="18:00"
                  required
                  value={returnDeadline}
                  onChange={(event) => setReturnDeadline(event.target.value)}
                />
                <p id="regra-hora-limite-ajuda" className="hint">
                  Formato de 24 horas, por exemplo 18:00 (regra BR5).
                </p>
              </div>
              <div className="field">
                <label htmlFor="regra-velocidade">Velocidade de ida e volta (km/h)</label>
                <input
                  id="regra-velocidade"
                  aria-describedby="regra-velocidade-ajuda"
                  type="number"
                  min={1}
                  max={100}
                  required
                  value={roundTripSpeed}
                  onChange={(event) => setRoundTripSpeed(event.target.value)}
                />
                <p id="regra-velocidade-ajuda" className="hint">
                  Intervalo permitido: 1 a 100 km/h (regra BR5).
                </p>
              </div>
              <div className="form-actions">
                <button type="submit" disabled={savingRules}>
                  Guardar regras
                </button>
              </div>
            </div>
          </form>

          <section className="panel panel-spaced" aria-labelledby="hubs-titulo">
            <h2 id="hubs-titulo">Lotação dos hubs</h2>
            {hubsNotice && (
              <p
                role={hubsNotice.kind === "ok" ? "status" : "alert"}
                className={`notice ${hubsNotice.kind === "ok" ? "form-ok" : "form-error"}`}
              >
                {hubsNotice.text}
              </p>
            )}
            {hubs.length === 0 ? (
              <p className="hint">Não existem hubs registados.</p>
            ) : (
              <ul className="usage-hubs" aria-label="Hubs registados">
                {hubs.map((hub) => {
                  const parked = hub.docks - hub.freeDocks;
                  const inputId = `hub-docas-${hub.code}`;
                  return (
                    <li key={hub.code} className="usage-hub-item">
                      <div className="usage-hub-info">
                        <h3>{hub.name}</h3>
                        <p className="usage-hub-meta">
                          {parked} {parked === 1 ? "bicicleta estacionada" : "bicicletas estacionadas"} ·{" "}
                          {hub.freeDocks} {hub.freeDocks === 1 ? "doca livre" : "docas livres"}
                        </p>
                      </div>
                      <div className="usage-hub-controls">
                        <div className="field usage-hub-field">
                          <label htmlFor={inputId}>Lotação (docas)</label>
                          <input
                            id={inputId}
                            type="number"
                            min={4}
                            max={40}
                            value={hubDocks[hub.code] ?? ""}
                            onChange={(event) =>
                              setHubDocks((current) => ({ ...current, [hub.code]: event.target.value }))
                            }
                          />
                        </div>
                        <button
                          type="button"
                          disabled={savingHubCode === hub.code}
                          onClick={() => void handleSaveHub(hub)}
                        >
                          Guardar
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>

          <section className="panel panel-spaced" aria-labelledby="historico-titulo">
            <h2 id="historico-titulo">Histórico de versões</h2>
            {versions.length === 0 ? (
              <p className="hint">Ainda não existem versões registadas.</p>
            ) : (
              <ol className="usage-history" aria-label="Versões do contrato">
                {versions.map((entry) => (
                  <li key={entry.version} className="usage-history-item">
                    <div className="usage-history-head">
                      <h3>Versão {entry.version}</h3>
                      <span className="usage-history-meta">
                        {dateTimeFormat.format(new Date(entry.publishedAt))} · {entry.author ?? "Sistema"}
                      </span>
                    </div>
                    {entry.changes.length === 0 ? (
                      <p className="usage-history-empty">
                        {entry.version === 1
                          ? "Versão inicial do contrato."
                          : "Sem alterações nos parâmetros."}
                      </p>
                    ) : (
                      <ul className="usage-history-changes">
                        {entry.changes.map((change: ContractChange) => (
                          <li key={change.field}>
                            <strong>{formatChangeLabel(change.field)}:</strong>{" "}
                            {formatChangeValue(change.field, change.previousValue)} para{" "}
                            {formatChangeValue(change.field, change.newValue)}
                          </li>
                        ))}
                      </ul>
                    )}
                  </li>
                ))}
              </ol>
            )}
          </section>
        </>
      )}
    </>
  );
}
