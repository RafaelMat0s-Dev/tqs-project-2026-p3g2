import { type FormEvent, useEffect, useRef, useState } from "react";
import { ApiError } from "../api/client";
import { type BusinessMetrics, getBusinessMetrics } from "../api/metrics";
import { todayInLisbon } from "../time/lisbon";
import "./IndicatorsPage.css";

interface Period {
  from: string;
  to: string;
}

type IndicatorsState =
  { kind: "loading" } | { kind: "loaded"; metrics: BusinessMetrics } | { kind: "failed"; message: string };

const decimal = new Intl.NumberFormat("pt-PT", { maximumFractionDigits: 1 });
const integer = new Intl.NumberFormat("pt-PT");
const MIN_DATE = "2000-01-01";
const MAX_DATE = "2100-12-31";
const MS_PER_DAY = 86_400_000;

export function currentMonthPeriod(today: string): Period {
  return { from: `${today.slice(0, 7)}-01`, to: today };
}

export function previousMonthPeriod(today: string): Period {
  const year = Number(today.slice(0, 4));
  const month = Number(today.slice(5, 7));
  const lastDay = new Date(Date.UTC(year, month - 1, 0));
  const firstDay = new Date(Date.UTC(lastDay.getUTCFullYear(), lastDay.getUTCMonth(), 1));
  return { from: toIsoDate(firstDay), to: toIsoDate(lastDay) };
}

export function lastDaysPeriod(today: string, days: number): Period {
  const year = Number(today.slice(0, 4));
  const month = Number(today.slice(5, 7));
  const day = Number(today.slice(8, 10));
  const endMs = Date.UTC(year, month - 1, day);
  const start = new Date(endMs - (days - 1) * MS_PER_DAY);
  return { from: toIsoDate(start), to: today };
}

function toIsoDate(date: Date): string {
  return date.toISOString().slice(0, 10);
}

function formatIsoDate(iso: string): string {
  const [year, month, day] = iso.split("-");
  return `${day}/${month}/${year}`;
}

function validatePeriod(from: string, to: string): string | null {
  if (from === "" || to === "") {
    return "Indique a data de início e a data de fim.";
  }
  if (from < MIN_DATE || from > MAX_DATE || to < MIN_DATE || to > MAX_DATE) {
    return "Escolha datas entre 2000-01-01 e 2100-12-31.";
  }
  if (from > to) {
    return "A data de fim não pode ser anterior à data de início.";
  }
  return null;
}

function errorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 422) {
    return error.message;
  }
  return "Não foi possível carregar os indicadores.";
}

export function IndicatorsPage() {
  const [initialPeriod] = useState(() => currentMonthPeriod(todayInLisbon(new Date())));
  const [from, setFrom] = useState(initialPeriod.from);
  const [to, setTo] = useState(initialPeriod.to);
  const [state, setState] = useState<IndicatorsState>({ kind: "loading" });
  const requestIdRef = useRef(0);

  useEffect(() => {
    let active = true;
    const id = ++requestIdRef.current;
    getBusinessMetrics(initialPeriod.from, initialPeriod.to)
      .then((metrics) => {
        if (active && id === requestIdRef.current) {
          setState({ kind: "loaded", metrics });
        }
      })
      .catch((error: unknown) => {
        if (active && id === requestIdRef.current) {
          setState({ kind: "failed", message: errorMessage(error) });
        }
      });
    return () => {
      active = false;
    };
  }, [initialPeriod.from, initialPeriod.to]);

  function loadPeriod(nextFrom: string, nextTo: string) {
    const id = ++requestIdRef.current;
    setState({ kind: "loading" });
    getBusinessMetrics(nextFrom, nextTo)
      .then((metrics) => {
        if (id === requestIdRef.current) {
          setState({ kind: "loaded", metrics });
        }
      })
      .catch((error: unknown) => {
        if (id === requestIdRef.current) {
          setState({ kind: "failed", message: errorMessage(error) });
        }
      });
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    const validation = validatePeriod(from, to);
    if (validation !== null) {
      ++requestIdRef.current;
      setState({ kind: "failed", message: validation });
      return;
    }
    loadPeriod(from, to);
  }

  function applyPreset(period: Period) {
    setFrom(period.from);
    setTo(period.to);
    loadPeriod(period.from, period.to);
  }

  const today = todayInLisbon(new Date());

  return (
    <>
      <p className="eyebrow">Serviço</p>
      <h1 className="page-title">Indicadores de negócio</h1>
      <p className="lead">Valores agregados por período, sem identificadores de hóspedes nem trajetos.</p>

      <form className="panel indicators-filter panel-spaced" onSubmit={handleSubmit} noValidate>
        <h2>Período</h2>
        <div className="indicators-fields">
          <div className="field">
            <label htmlFor="indicadores-inicio">Início</label>
            <input
              id="indicadores-inicio"
              type="date"
              min={MIN_DATE}
              max={MAX_DATE}
              required
              value={from}
              onChange={(event) => setFrom(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="indicadores-fim">Fim</label>
            <input
              id="indicadores-fim"
              type="date"
              min={MIN_DATE}
              max={MAX_DATE}
              required
              value={to}
              onChange={(event) => setTo(event.target.value)}
            />
          </div>
          <button type="submit" disabled={state.kind === "loading"}>
            Consultar
          </button>
        </div>

        <div className="indicators-presets" role="group" aria-label="Períodos rápidos">
          <button
            type="button"
            className="button-small button-quiet"
            onClick={() => applyPreset(currentMonthPeriod(today))}
          >
            Este mês
          </button>
          <button
            type="button"
            className="button-small button-quiet"
            onClick={() => applyPreset(previousMonthPeriod(today))}
          >
            Mês anterior
          </button>
          <button
            type="button"
            className="button-small button-quiet"
            onClick={() => applyPreset(lastDaysPeriod(today, 30))}
          >
            Últimos 30 dias
          </button>
        </div>
      </form>

      {state.kind === "loading" && (
        <p role="status" className="loading indicators-status">
          A carregar os indicadores…
        </p>
      )}

      {state.kind === "failed" && (
        <p role="alert" className="form-error indicators-status">
          {state.message}
        </p>
      )}

      {state.kind === "loaded" && <IndicatorResults metrics={state.metrics} />}
    </>
  );
}

function IndicatorResults({ metrics }: { metrics: BusinessMetrics }) {
  const daysLabel = metrics.days === 1 ? "dia" : "dias";
  const usesLabel = metrics.uses === 1 ? "utilização" : "utilizações";
  const closedLabel = metrics.ticketsClosed === 1 ? "bilhete fechado" : "bilhetes fechados";

  return (
    <section className="indicators-results" aria-labelledby="indicadores-resultado">
      <h2 id="indicadores-resultado">
        Período: {formatIsoDate(metrics.from)} a {formatIsoDate(metrics.to)} ({metrics.days} {daysLabel})
      </h2>
      <div className="indicators-cards">
        <section className="card" aria-labelledby="indicador-utilizacoes">
          <h3 id="indicador-utilizacoes">Utilizações por dia</h3>
          <p className="indicators-value">{decimal.format(metrics.usesPerDay)}</p>
          <p className="indicators-detail">
            {integer.format(metrics.uses)} {usesLabel} em {metrics.days} {daysLabel}
          </p>
        </section>

        <section className="card" aria-labelledby="indicador-bilhetes">
          <h3 id="indicador-bilhetes">Bilhetes resolvidos no prazo</h3>
          {metrics.ticketsOnTimePercent === null ? (
            <p className="indicators-empty">Sem bilhetes fechados no período</p>
          ) : (
            <>
              <p className="indicators-value">{decimal.format(metrics.ticketsOnTimePercent)} %</p>
              <p className="indicators-detail">
                {integer.format(metrics.ticketsOnTime)} de {integer.format(metrics.ticketsClosed)}{" "}
                {closedLabel} no prazo
              </p>
            </>
          )}
        </section>
      </div>
      <p className="hint indicators-note">
        Os dias contam-se no fuso horário de Lisboa. A resposta inclui apenas totais agregados.
      </p>
    </section>
  );
}
