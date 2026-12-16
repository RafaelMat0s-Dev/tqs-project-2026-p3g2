import { useCallback } from "react";
import { Link } from "react-router";
import { listAlerts } from "../api/alerts";
import { getLowBatteryThreshold, listFleet, STATUS_LABELS, type VehicleStatus } from "../api/fleet";
import { getBusinessMetrics } from "../api/metrics";
import { listStaff, ROLE_LABELS, type StaffAccount, type StaffRole } from "../api/staff";
import { listMyTickets, listOpenTickets } from "../api/tickets";
import { listTripsInProgress } from "../api/trips";
import { DistributionBar, Kpi, KpiGrid, KpiUnavailable, useLoad } from "../components/Kpi";
import { hubName, useHubs } from "../data/hubs";
import { todayInLisbon } from "../time/lisbon";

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
      {account.role === "COORDINATOR" && <OperationsKpis />}
      {account.role === "TECHNICIAN" && <TechnicianKpis />}
      {FLEET_ROLES.includes(account.role) && <FleetSummary />}
      {(account.role === "CLIENT_MANAGER" || account.role === "ADMINISTRATOR") && <ServiceKpis />}
      {account.role === "ADMINISTRATOR" && <AdminKpis />}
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

function OperationsKpis() {
  const alerts = useLoad(listAlerts);
  const trips = useLoad(listTripsInProgress);
  const tickets = useLoad(listOpenTickets);
  const openAlerts =
    alerts.kind === "loaded" ? alerts.value.filter((alert) => alert.acknowledgedAt === null) : [];
  const overdue = tickets.kind === "loaded" ? tickets.value.filter((ticket) => ticket.overdue).length : 0;
  return (
    <section aria-labelledby="operacao-titulo">
      <h2 id="operacao-titulo" className="bento-title">
        A precisar de atenção
      </h2>
      <KpiGrid label="Operação agora">
        {alerts.kind === "loaded" && (
          <Kpi
            label="Alertas de choque por confirmar"
            value={openAlerts.length}
            tone={openAlerts.length > 0 ? "bad" : "ok"}
            to="/painel/frota"
          />
        )}
        {trips.kind === "loaded" && (
          <Kpi label="Viagens em curso" value={trips.value.length} to="/painel/viagens" />
        )}
        {tickets.kind === "loaded" && (
          <>
            <Kpi label="Bilhetes abertos" value={tickets.value.length} to="/painel/bilhetes" />
            <Kpi
              label="Bilhetes fora do prazo"
              value={overdue}
              tone={overdue > 0 ? "bad" : "ok"}
              to="/painel/bilhetes"
            />
          </>
        )}
      </KpiGrid>
      <KpiUnavailable state={alerts} what="os alertas" />
      <KpiUnavailable state={trips} what="as viagens em curso" />
      <KpiUnavailable state={tickets} what="os bilhetes" />
    </section>
  );
}

function TechnicianKpis() {
  const tickets = useLoad(listMyTickets);
  const open = tickets.kind === "loaded" ? tickets.value.filter((ticket) => ticket.closedAt == null) : [];
  const overdue = open.filter((ticket) => ticket.overdue).length;
  return (
    <section aria-labelledby="meus-titulo">
      <h2 id="meus-titulo" className="bento-title">
        Os seus bilhetes
      </h2>
      {tickets.kind === "loaded" && (
        <KpiGrid label="Os seus bilhetes por estado">
          <Kpi label="Por fechar" value={open.length} to="/painel/meus-bilhetes" />
          <Kpi label="Fora do prazo" value={overdue} tone={overdue > 0 ? "bad" : "ok"} />
        </KpiGrid>
      )}
      <KpiUnavailable state={tickets} what="os seus bilhetes" />
    </section>
  );
}

function ServiceKpis() {
  const today = todayInLisbon(new Date());
  const loader = useCallback(() => getBusinessMetrics(`${today.slice(0, 7)}-01`, today), [today]);
  const metrics = useLoad(loader);
  return (
    <section aria-labelledby="servico-titulo">
      <h2 id="servico-titulo" className="bento-title">
        O serviço este mês
      </h2>
      {metrics.kind === "loaded" && (
        <KpiGrid label="Indicadores do mês">
          <Kpi
            label="Utilizações"
            value={metrics.value.uses}
            hint={`${metrics.value.usesPerDay.toLocaleString("pt-PT")} por dia`}
            to="/painel/indicadores"
          />
          <Kpi
            label="Bilhetes fechados no prazo"
            value={
              metrics.value.ticketsOnTimePercent === null ? "—" : `${metrics.value.ticketsOnTimePercent} %`
            }
            hint={`${metrics.value.ticketsOnTime} de ${metrics.value.ticketsClosed} fechados`}
            tone={metrics.value.ticketsOnTimePercent === null ? "neutral" : "ok"}
          />
        </KpiGrid>
      )}
      <KpiUnavailable state={metrics} what="os indicadores" />
    </section>
  );
}

function AdminKpis() {
  const staff = useLoad(listStaff);
  const active = staff.kind === "loaded" ? staff.value.filter((member) => member.active).length : 0;
  return (
    <section aria-labelledby="contas-titulo">
      <h2 id="contas-titulo" className="bento-title">
        Equipa
      </h2>
      {staff.kind === "loaded" && (
        <KpiGrid label="Contas de staff">
          <Kpi label="Contas ativas" value={active} to="/painel/contas" />
          <Kpi label="Contas desativadas" value={staff.value.length - active} />
        </KpiGrid>
      )}
      <KpiUnavailable state={staff} what="as contas" />
    </section>
  );
}

function FleetSummary() {
  const fleet = useLoad(useCallback(() => Promise.all([listFleet(), getLowBatteryThreshold()]), []));
  const hubs = useHubs();

  if (fleet.kind !== "loaded") {
    return <KpiUnavailable state={fleet} what="a frota" />;
  }
  const [vehicles, minimum] = fleet.value;
  const lowBattery = vehicles.filter(
    (vehicle) => vehicle.status === "AVAILABLE" && (vehicle.batteryPercentage ?? 0) < minimum,
  );
  const slices = SUMMARY_ORDER.map((status) => ({
    key: status,
    label: STATUS_LABELS[status],
    value: vehicles.filter((v) => v.status === status).length,
  }));
  return (
    <section aria-labelledby="frota-titulo">
      <h2 id="frota-titulo" className="bento-title">
        Frota agora
      </h2>
      <ul className="stats" aria-label="Frota por estado">
        {slices.map((slice) => (
          <li key={slice.key} className={`stat stat-${slice.key}`}>
            <span className="stat-value">{slice.value}</span>
            <span className="stat-label">{slice.label}</span>
          </li>
        ))}
      </ul>
      <DistributionBar slices={slices} label={`Frota por estado: ${vehicles.length} bicicletas`} />
      <div className="panel panel-spaced">
        <h3>Disponíveis abaixo de {minimum} % de bateria</h3>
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
