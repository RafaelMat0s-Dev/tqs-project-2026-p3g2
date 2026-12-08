import { useEffect, useState } from "react";
import { getTechnicalMetrics, type TechnicalMetrics } from "../api/metrics";
import "./MetricsPage.css";

const number = new Intl.NumberFormat("pt-PT", { maximumFractionDigits: 1 });

type MetricsState = { kind: "loading" } | { kind: "loaded"; metrics: TechnicalMetrics } | { kind: "failed" };

export function MetricsPage() {
  const [state, setState] = useState<MetricsState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    getTechnicalMetrics()
      .then((metrics) => active && setState({ kind: "loaded", metrics }))
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  return (
    <>
      <p className="eyebrow">Operação</p>
      <h1>Métricas técnicas</h1>
      <p className="lead">Últimas 24 h, só pedidos a /api</p>
      {state.kind === "loading" && <p role="status">A carregar as métricas…</p>}
      {state.kind === "failed" && (
        <p role="alert" className="form-error">
          Não foi possível carregar as métricas.
        </p>
      )}
      {state.kind === "loaded" && <MetricCards metrics={state.metrics} />}
    </>
  );
}

function MetricCards({ metrics }: { metrics: TechnicalMetrics }) {
  const cards = [
    {
      title: "Latência (p95)",
      value: metrics.latencyP95Millis === null ? null : `${number.format(metrics.latencyP95Millis)} ms`,
    },
    {
      title: "Respostas 5xx",
      value: metrics.serverErrorPercent === null ? null : `${number.format(metrics.serverErrorPercent)} %`,
      limit: "1 %",
      alert: metrics.serverErrorsAboveLimit,
    },
    {
      title: "Atraso da telemetria (p95)",
      value:
        metrics.telemetryDelayP95Seconds === null
          ? null
          : `${number.format(metrics.telemetryDelayP95Seconds)} s`,
      limit: "5 s",
      alert: metrics.telemetryDelayAboveLimit,
    },
  ];
  return (
    <div className="tiles">
      {cards.map((card, index) => (
        <section
          key={card.title}
          className={`card tile${card.alert ? " metric-card--alert" : ""}`}
          aria-labelledby={`metrica-${index}`}
        >
          <h2 id={`metrica-${index}`}>{card.title}</h2>
          {card.value === null ? (
            <p>Sem dados nas últimas 24 h</p>
          ) : (
            <p className="metric-value">{card.value}</p>
          )}
          {card.limit && <p>Limite: {card.limit}</p>}
          {card.alert && <p className="metric-flag">Acima de {card.limit}</p>}
        </section>
      ))}
    </div>
  );
}
