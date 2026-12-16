import { type ReactNode, useEffect, useState } from "react";
import { Link } from "react-router";
import type { Load } from "../pages/load";
import "./Kpi.css";

export function useLoad<T>(loader: () => Promise<T>): Load<T> {
  const [state, setState] = useState<Load<T>>({ kind: "loading" });
  useEffect(() => {
    let active = true;
    loader()
      .then((value) => active && setState({ kind: "loaded", value }))
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, [loader]);
  return state;
}

export type KpiTone = "ok" | "warn" | "bad" | "neutral";

interface KpiProps {
  label: string;
  value: ReactNode;
  hint?: string;
  tone?: KpiTone;
  to?: string;
}

export function Kpi({ label, value, hint, tone = "neutral", to }: KpiProps) {
  return (
    <li className={`kpi kpi-${tone}`}>
      <span className="kpi-label">{to ? <Link to={to}>{label}</Link> : label}</span>
      <span className="kpi-value">{value}</span>
      {hint && <span className="kpi-hint">{hint}</span>}
    </li>
  );
}

export function KpiGrid({ label, children }: { label: string; children: ReactNode }) {
  return (
    <ul className="kpi-grid" aria-label={label}>
      {children}
    </ul>
  );
}

export function KpiUnavailable({ state, what }: { state: Load<unknown>; what: string }) {
  if (state.kind === "loading") {
    return (
      <p role="status" className="loading">
        A carregar {what}…
      </p>
    );
  }
  return (
    state.kind === "failed" && (
      <p role="alert" className="form-error notice">
        Não foi possível carregar {what}.
      </p>
    )
  );
}

export interface Slice {
  key: string;
  label: string;
  value: number;
}

export function DistributionBar({ slices, label }: { slices: Slice[]; label: string }) {
  const total = slices.reduce((sum, slice) => sum + slice.value, 0);
  if (total === 0) {
    return null;
  }
  return (
    <figure className="distribution">
      <div className="distribution-bar" aria-hidden="true">
        {slices
          .filter((slice) => slice.value > 0)
          .map((slice) => (
            <span
              key={slice.key}
              className={`distribution-slice slice-${slice.key}`}
              style={{ flexGrow: slice.value }}
            />
          ))}
      </div>
      <ul className="distribution-legend" aria-label={`Legenda: ${label}`}>
        {slices.map((slice) => (
          <li key={slice.key}>
            <span className={`swatch slice-${slice.key}`} aria-hidden="true" /> {slice.label}: {slice.value}
          </li>
        ))}
      </ul>
    </figure>
  );
}
