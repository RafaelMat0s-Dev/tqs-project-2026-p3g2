import { useEffect, useState } from "react";
import { Link } from "react-router";
import { type FleetVehicle, listFleet, STATUS_LABELS, type VehicleStatus } from "../api/fleet";
import { getContract } from "../api/contract";
import { ROLE_LABELS, type StaffAccount, type StaffRole } from "../api/staff";

interface Shortcut {
  title: string;
  description: string;
  to?: string;
}

const SHORTCUTS: Record<StaffRole, Shortcut[]> = {
  ADMINISTRATOR: [
    {
      title: "Contas de staff",
      description: "Criar contas com o papel certo e desativar acessos.",
      to: "/painel/contas",
    },
    {
      title: "Contrato",
      description: "Tarifário, caução, sobretaxa e prazos em vigor.",
      to: "/painel/contrato",
    },
    { title: "Importar estadias", description: "Chega com a US-E1-02." },
    {
      title: "Métricas técnicas",
      description: "Latência, erros 5xx e atraso da telemetria.",
      to: "/painel/metricas",
    },
  ],
  COORDINATOR: [
    { title: "Contrato", description: "Valores em vigor para encargos e prazos.", to: "/painel/contrato" },
    { title: "Bilhetes de manutenção", description: "Chega com a US-E10-01." },
    {
      title: "Métricas técnicas",
      description: "Latência, erros 5xx e atraso da telemetria.",
      to: "/painel/metricas",
    },
  ],
  TECHNICIAN: [{ title: "Os meus bilhetes", description: "Chega com a US-E10-02." }],
  CLIENT_MANAGER: [
    { title: "Contrato", description: "Verificar os valores acordados.", to: "/painel/contrato" },
    { title: "Indicadores", description: "Chega com a US-E11-01." },
    {
      title: "Métricas técnicas",
      description: "Latência, erros 5xx e atraso da telemetria.",
      to: "/painel/metricas",
    },
  ],
};

const FLEET_ROLES: StaffRole[] = ["COORDINATOR", "TECHNICIAN"];
const SUMMARY_ORDER: VehicleStatus[] = ["AVAILABLE", "RESERVED", "IN_USE", "MAINTENANCE", "DISABLED"];

export function DashboardPage({ account }: { account: StaffAccount }) {
  return (
    <>
      <p className="eyebrow">{ROLE_LABELS[account.role]}</p>
      <h1>Olá, {account.displayName.split(" ")[0]}</h1>
      {FLEET_ROLES.includes(account.role) && <FleetSummary />}
      <section aria-labelledby="atalhos-titulo">
        <h2 id="atalhos-titulo" className="section-title">
          O que pode fazer
        </h2>
        <ul className="tiles" aria-label="Atalhos">
          {SHORTCUTS[account.role].map((shortcut) => (
            <li key={shortcut.title} className={`card tile${shortcut.to ? "" : " tile-soon"}`}>
              <h3>{shortcut.to ? <Link to={shortcut.to}>{shortcut.title}</Link> : shortcut.title}</h3>
              <p>{shortcut.description}</p>
              {!shortcut.to && <span className="badge badge-muted">Em breve</span>}
            </li>
          ))}
        </ul>
      </section>
    </>
  );
}

type FleetState =
  { kind: "loading" } | { kind: "loaded"; vehicles: FleetVehicle[]; minimum: number } | { kind: "failed" };

function FleetSummary() {
  const [state, setState] = useState<FleetState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    Promise.all([listFleet(), getContract()])
      .then(([vehicles, contract]) => {
        if (active) {
          setState({ kind: "loaded", vehicles, minimum: contract.minimumBatteryPercentage });
        }
      })
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  if (state.kind === "loading") {
    return <p role="status">A carregar a frota…</p>;
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="form-error">
        Não foi possível carregar a frota.
      </p>
    );
  }
  const lowBattery = state.vehicles.filter(
    (vehicle) => vehicle.status === "AVAILABLE" && (vehicle.batteryPercentage ?? 0) < state.minimum,
  );
  return (
    <section aria-labelledby="frota-titulo">
      <h2 id="frota-titulo" className="section-title">
        Frota agora
      </h2>
      <ul className="stats" aria-label="Frota por estado">
        {SUMMARY_ORDER.map((status) => (
          <li key={status} className="card stat">
            <span className="stat-value">{state.vehicles.filter((v) => v.status === status).length}</span>
            <span className="stat-label">{STATUS_LABELS[status]}</span>
          </li>
        ))}
      </ul>
      <div className="card">
        <h3>Disponíveis abaixo de {state.minimum} % de bateria</h3>
        {lowBattery.length === 0 ? (
          <p>Nenhuma bicicleta disponível está abaixo do mínimo do contrato.</p>
        ) : (
          <ul className="inline-list" aria-label="Bateria abaixo do mínimo">
            {lowBattery.map((vehicle) => (
              <li key={vehicle.id}>
                <strong>{vehicle.code}</strong> {vehicle.batteryPercentage ?? 0} % · {vehicle.baseHubCode}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
