import { useEffect, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import {
  type FleetVehicle,
  getLowBatteryThreshold,
  isLowBattery,
  listFleet,
  STATUS_LABELS,
  STATUS_NAMES,
  STATUS_ORDER,
  type VehicleStatus,
} from "../api/fleet";
import { ShockAlerts } from "../components/ShockAlerts";
import { typeLabel } from "../api/vehicles";
import { hubName, useHubs, type HubOption } from "../data/hubs";
import "./FleetPage.css";

const EMPTY_BATTERY = 0;
const FULL_BATTERY = 100;

const readingFormat = new Intl.DateTimeFormat("pt-PT", {
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
  hour: "2-digit",
  minute: "2-digit",
  timeZone: "Europe/Lisbon",
});

const STATUS_BADGES: Record<VehicleStatus, string> = {
  AVAILABLE: "badge",
  RESERVED: "badge fleet-status-busy",
  IN_USE: "badge fleet-status-busy",
  MAINTENANCE: "badge fleet-status-repair",
  DISABLED: "badge badge-muted",
  RETIRED: "badge badge-muted",
};

type FleetState =
  | { kind: "loading" }
  | { kind: "loaded"; vehicles: FleetVehicle[]; minimum: number }
  | { kind: "denied" }
  | { kind: "failed" };

type SortKey = "code" | "battery" | "status";

interface Filters {
  status: VehicleStatus | "";
  hub: string;
  lowBattery: boolean;
  search: string;
  sort: SortKey;
}

const NO_FILTERS: Filters = { status: "", hub: "", lowBattery: false, search: "", sort: "code" };

const SORTS: Record<SortKey, (a: FleetVehicle, b: FleetVehicle) => number> = {
  code: (a, b) => a.code.localeCompare(b.code, "pt-PT", { numeric: true }),
  battery: (a, b) => (a.batteryPercentage ?? -1) - (b.batteryPercentage ?? -1),
  status: (a, b) => STATUS_ORDER.indexOf(a.status) - STATUS_ORDER.indexOf(b.status),
};

const SECONDS_PER_MINUTE = 60;
const MINUTES_PER_HOUR = 60;
const HOURS_PER_DAY = 24;

export function relativeReading(instant: string, now: number): string {
  const minutes = Math.max(0, Math.floor((now - Date.parse(instant)) / (SECONDS_PER_MINUTE * 1000)));
  if (minutes < 1) {
    return "agora mesmo";
  }
  if (minutes < MINUTES_PER_HOUR) {
    return `há ${minutes} min`;
  }
  const hours = Math.floor(minutes / MINUTES_PER_HOUR);
  return hours < HOURS_PER_DAY ? `há ${hours} h` : `há ${Math.floor(hours / HOURS_PER_DAY)} d`;
}

export function FleetPage() {
  const [state, setState] = useState<FleetState>({ kind: "loading" });
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    Promise.all([listFleet(), getLowBatteryThreshold()])
      .then(([vehicles, minimum]) => active && setState({ kind: "loaded", vehicles, minimum }))
      .catch(
        (error: unknown) =>
          active &&
          setState({ kind: error instanceof ApiError && error.status === 403 ? "denied" : "failed" }),
      );
    return () => {
      active = false;
    };
  }, [attempt]);

  function retry() {
    setState({ kind: "loading" });
    setAttempt((current) => current + 1);
  }

  if (state.kind === "denied") {
    return (
      <div className="denied">
        <h1 className="page-title">Sem acesso</h1>
        <p role="alert" className="lead">
          O seu perfil não tem acesso ao painel da frota.
        </p>
        <div className="actions">
          <Link to="/painel" className="button">
            Voltar ao painel
          </Link>
        </div>
      </div>
    );
  }

  return (
    <>
      <ShockAlerts />
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Frota</p>
        <h1 className="page-title">Painel da frota</h1>
        <p className="lead">
          O estado, a bateria e o hub de cada bicicleta, para decidir o que carregar primeiro.
        </p>
      </div>
      {state.kind === "loading" && (
        <p role="status" className="loading">
          A carregar a frota…
        </p>
      )}
      {state.kind === "failed" && (
        <div className="notice fleet-error">
          <p role="alert" className="form-error">
            Não foi possível carregar a frota.
          </p>
          <button type="button" className="button-small" onClick={retry}>
            Tentar de novo
          </button>
        </div>
      )}
      {state.kind === "loaded" && <FleetOverview vehicles={state.vehicles} minimum={state.minimum} />}
    </>
  );
}

function FleetOverview({ vehicles, minimum }: { vehicles: FleetVehicle[]; minimum: number }) {
  const [filters, setFilters] = useState<Filters>(NO_FILTERS);
  const network = useHubs();

  if (vehicles.length === 0) {
    return <p className="notice">Ainda não há bicicletas registadas na frota.</p>;
  }

  const hubs = [...new Set(vehicles.map((vehicle) => vehicle.baseHubCode))].sort((a, b) =>
    hubName(a, network).localeCompare(hubName(b, network), "pt-PT", { sensitivity: "base" }),
  );
  const shown = vehicles
    .filter(
      (vehicle) =>
        (filters.status === "" || vehicle.status === filters.status) &&
        (filters.hub === "" || vehicle.baseHubCode === filters.hub) &&
        (!filters.lowBattery || isLowBattery(vehicle, minimum)) &&
        vehicle.code.toLowerCase().includes(filters.search.trim().toLowerCase()),
    )
    .sort(SORTS[filters.sort]);
  const lowCount = vehicles.filter((vehicle) => isLowBattery(vehicle, minimum)).length;

  return (
    <>
      <ul className="stats" aria-label="Frota por estado">
        {STATUS_ORDER.map((status) => (
          <li key={status} className={`stat stat-${status}`}>
            <span className="stat-value">
              {vehicles.filter((vehicle) => vehicle.status === status).length}
            </span>
            <span className="stat-label">{STATUS_LABELS[status]}</span>
          </li>
        ))}
        <li className="stat stat-low">
          <span className="stat-value">{lowCount}</span>
          <span className="stat-label">Abaixo de {minimum} %</span>
        </li>
      </ul>
      <section className="panel panel-spaced" aria-labelledby="filtros-titulo">
        <h2 id="filtros-titulo">Filtros</h2>
        <div className="fleet-filters">
          <div className="field">
            <label htmlFor="filtro-codigo">Código</label>
            <input
              id="filtro-codigo"
              type="search"
              placeholder="Ex.: B-09"
              value={filters.search}
              onChange={(event) => setFilters({ ...filters, search: event.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="filtro-ordem">Ordenar por</label>
            <select
              id="filtro-ordem"
              value={filters.sort}
              onChange={(event) => setFilters({ ...filters, sort: event.target.value as SortKey })}
            >
              <option value="code">Código</option>
              <option value="battery">Bateria (mais baixa primeiro)</option>
              <option value="status">Estado</option>
            </select>
          </div>
          <div className="field">
            <label htmlFor="filtro-estado">Estado</label>
            <select
              id="filtro-estado"
              value={filters.status}
              onChange={(event) =>
                setFilters({ ...filters, status: event.target.value as Filters["status"] })
              }
            >
              <option value="">Todos</option>
              {STATUS_ORDER.map((status) => (
                <option key={status} value={status}>
                  {STATUS_NAMES[status]}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="filtro-hub">Hub</label>
            <select
              id="filtro-hub"
              value={filters.hub}
              onChange={(event) => setFilters({ ...filters, hub: event.target.value })}
            >
              <option value="">Todos</option>
              {hubs.map((hub) => (
                <option key={hub} value={hub}>
                  {hubName(hub, network)}
                </option>
              ))}
            </select>
          </div>
          <div className="fleet-check">
            <input
              id="filtro-bateria"
              type="checkbox"
              checked={filters.lowBattery}
              onChange={(event) => setFilters({ ...filters, lowBattery: event.target.checked })}
            />
            <label htmlFor="filtro-bateria">Bateria baixa (abaixo de {minimum} %)</label>
          </div>
          <div className="fleet-clear">
            <button
              type="button"
              className="button-small button-quiet"
              onClick={() => setFilters(NO_FILTERS)}
            >
              Limpar filtros
            </button>
          </div>
        </div>
        <p className="hint fleet-count" role="status">
          {shown.length} de {vehicles.length} bicicletas
        </p>
      </section>
      <section className="panel" aria-labelledby="tabela-frota">
        <h2 id="tabela-frota">Bicicletas da frota</h2>
        {shown.length === 0 ? (
          <p className="hint">Nenhuma bicicleta corresponde aos filtros.</p>
        ) : (
          <FleetTable vehicles={shown} minimum={minimum} network={network} />
        )}
      </section>
    </>
  );
}

function FleetTable({
  vehicles,
  minimum,
  network,
}: {
  vehicles: FleetVehicle[];
  minimum: number;
  network: HubOption[];
}) {
  const [now] = useState(() => Date.now());
  return (
    <div className="table-wrap" role="region" aria-label="Tabela das bicicletas" tabIndex={0}>
      <table className="fleet-table" aria-labelledby="tabela-frota">
        <thead>
          <tr>
            <th scope="col">Código</th>
            <th scope="col">Tipo</th>
            <th scope="col">Estado</th>
            <th scope="col">Bateria</th>
            <th scope="col">Hub</th>
            <th scope="col">Última leitura</th>
          </tr>
        </thead>
        <tbody>
          {vehicles.map((vehicle) => (
            <tr key={vehicle.id}>
              <th scope="row">{vehicle.code}</th>
              <td>{typeLabel(vehicle.type)}</td>
              <td>
                <span className={STATUS_BADGES[vehicle.status]}>{STATUS_NAMES[vehicle.status]}</span>
              </td>
              <td>
                <Battery vehicle={vehicle} minimum={minimum} />
              </td>
              <td>{hubName(vehicle.baseHubCode, network)}</td>
              <td>
                {vehicle.lastReadingAt === null ? (
                  "—"
                ) : (
                  <time
                    dateTime={vehicle.lastReadingAt}
                    title={readingFormat.format(new Date(vehicle.lastReadingAt))}
                  >
                    {relativeReading(vehicle.lastReadingAt, now)}
                  </time>
                )}
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function Battery({ vehicle, minimum }: { vehicle: FleetVehicle; minimum: number }) {
  if (vehicle.batteryPercentage === null) {
    return <span className="fleet-no-reading">Sem leitura</span>;
  }
  const low = isLowBattery(vehicle, minimum);
  const width = Math.min(FULL_BATTERY, Math.max(EMPTY_BATTERY, vehicle.batteryPercentage));
  return (
    <span className="fleet-battery">
      <span className="fleet-battery-bar" aria-hidden="true">
        <span className={low ? "fleet-battery-low" : undefined} style={{ width: `${width}%` }} />
      </span>
      <span className="fleet-battery-value">{vehicle.batteryPercentage} %</span>
      {low && <span className="badge badge-off">Baixa</span>}
    </span>
  );
}
