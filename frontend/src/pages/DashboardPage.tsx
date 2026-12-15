import { useEffect, useState } from "react";
import { Link } from "react-router";
import {
  type FleetVehicle,
  getLowBatteryThreshold,
  listFleet,
  STATUS_LABELS,
  type VehicleStatus,
} from "../api/fleet";
import { ROLE_LABELS, type StaffAccount, type StaffRole } from "../api/staff";
import { hubName, useHubs } from "../data/hubs";

interface Shortcut {
  title: string;
  description: string;
  to?: string;
}

const METRICS_SHORTCUT: Shortcut = {
  title: "Métricas técnicas",
  description: "Latência, erros 5xx e atraso da telemetria.",
  to: "/painel/metricas",
};

const INDICATORS_SHORTCUT: Shortcut = {
  title: "Indicadores",
  description: "Utilizações por dia e bilhetes resolvidos no prazo por período.",
  to: "/painel/indicadores",
};

const USAGE_RULES_SHORTCUT: Shortcut = {
  title: "Regras de uso",
  description: "Editar duração máxima, idades, lotação dos hubs e consultar o histórico.",
  to: "/painel/regras",
};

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
    {
      title: "Importar estadias",
      description: "Carregar o ficheiro JSON das estadias e dos ocupantes.",
      to: "/admin/estadias",
    },
    METRICS_SHORTCUT,
    INDICATORS_SHORTCUT,
    USAGE_RULES_SHORTCUT,
  ],
  COORDINATOR: [
    { title: "Frota", description: "Estado, bateria e hub de cada bicicleta.", to: "/painel/frota" },
    {
      title: "Gestão da frota",
      description: "Registar bicicletas e ativar, desativar ou abater.",
      to: "/painel/frota/gestao",
    },
    { title: "Contrato", description: "Valores em vigor para encargos e prazos.", to: "/painel/contrato" },
    {
      title: "Bilhetes de manutenção",
      description: "Abrir bilhetes e ver os prazos dos que estão abertos.",
      to: "/painel/bilhetes",
    },
    {
      title: "Viagens em curso",
      description: "Ver há quanto tempo decorre cada viagem e fazer o fecho forçado das abandonadas.",
      to: "/painel/viagens",
    },
    METRICS_SHORTCUT,
    INDICATORS_SHORTCUT,
  ],
  TECHNICIAN: [
    { title: "Frota", description: "Estado, bateria e hub de cada bicicleta.", to: "/painel/frota" },
    {
      title: "Gestão da frota",
      description: "Registar bicicletas e ativar, desativar ou abater.",
      to: "/painel/frota/gestao",
    },
    {
      title: "Os meus bilhetes",
      description: "Os bilhetes que lhe foram atribuídos, por prazo.",
      to: "/painel/meus-bilhetes",
    },
  ],
  CLIENT_MANAGER: [
    { title: "Contrato", description: "Verificar os valores acordados.", to: "/painel/contrato" },
    USAGE_RULES_SHORTCUT,
    INDICATORS_SHORTCUT,
    METRICS_SHORTCUT,
  ],
};

const FLEET_ROLES: StaffRole[] = ["COORDINATOR", "TECHNICIAN"];
const SUMMARY_ORDER: VehicleStatus[] = ["AVAILABLE", "RESERVED", "IN_USE", "MAINTENANCE", "DISABLED"];

const INTRO: Record<StaffRole, string> = {
  ADMINISTRATOR: "Contas do staff, contrato e estadias do cliente, num só lugar.",
  COORDINATOR: "A frota de agora e o que precisa de si primeiro.",
  TECHNICIAN: "A frota de agora e os bilhetes que tem pela frente.",
  CLIENT_MANAGER: "O contrato acordado e os indicadores do serviço.",
};

export function DashboardPage({ account }: { account: StaffAccount }) {
  return (
    <>
      <div className="greeting">
        <p className="eyebrow">{ROLE_LABELS[account.role]}</p>
        <h1 className="page-title">Olá, {account.displayName.split(" ")[0]}</h1>
        <p className="lead">{INTRO[account.role]}</p>
      </div>
      {FLEET_ROLES.includes(account.role) && <FleetSummary />}
      <section aria-labelledby="atalhos-titulo">
        <h2 id="atalhos-titulo" className="bento-title">
          O que pode fazer
        </h2>
        <ul className="shortcuts" aria-label="Atalhos">
          {SHORTCUTS[account.role].map((shortcut) => (
            <li key={shortcut.title} className={`shortcut${shortcut.to ? "" : " shortcut-soon"}`}>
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
  const hubs = useHubs();

  useEffect(() => {
    let active = true;
    Promise.all([listFleet(), getLowBatteryThreshold()])
      .then(([vehicles, minimum]) => {
        if (active) {
          setState({ kind: "loaded", vehicles, minimum });
        }
      })
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  if (state.kind === "loading") {
    return (
      <p role="status" className="loading">
        A carregar a frota…
      </p>
    );
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="form-error notice">
        Não foi possível carregar a frota.
      </p>
    );
  }
  const lowBattery = state.vehicles.filter(
    (vehicle) => vehicle.status === "AVAILABLE" && (vehicle.batteryPercentage ?? 0) < state.minimum,
  );
  return (
    <section aria-labelledby="frota-titulo">
      <h2 id="frota-titulo" className="bento-title">
        Frota agora
      </h2>
      <ul className="stats" aria-label="Frota por estado">
        {SUMMARY_ORDER.map((status) => (
          <li key={status} className={`stat stat-${status}`}>
            <span className="stat-value">{state.vehicles.filter((v) => v.status === status).length}</span>
            <span className="stat-label">{STATUS_LABELS[status]}</span>
          </li>
        ))}
      </ul>
      <div className="panel panel-spaced">
        <h3>Disponíveis abaixo de {state.minimum} % de bateria</h3>
        {lowBattery.length === 0 ? (
          <p className="hint">Nenhuma bicicleta disponível está abaixo do mínimo do contrato.</p>
        ) : (
          <ul className="low-list" aria-label="Bateria abaixo do mínimo">
            {lowBattery.map((vehicle) => (
              <li key={vehicle.id}>
                <strong>{vehicle.code}</strong> {vehicle.batteryPercentage ?? 0} % ·{" "}
                {hubName(vehicle.baseHubCode, hubs)}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
