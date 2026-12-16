import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { getRoute, type HubRoute } from "../api/route";
import { type AvailableVehicle, searchHubVehicles, typeLabel } from "../api/vehicles";
import { type HubOption, hubName, useHubs, usePointsOfInterest } from "../data/hubs";
import "./SearchPage.css";

type SearchState =
  | { kind: "loading" }
  | { kind: "loaded"; vehicles: AvailableVehicle[]; route?: HubRoute }
  | { kind: "failed" };

const ALL_TYPES = "";
const NO_DESTINATION = "";
const onePlace = new Intl.NumberFormat("pt-PT", { minimumFractionDigits: 1, maximumFractionDigits: 1 });

export function SearchPage() {
  const { hubId = "" } = useParams();
  return <HubSearch key={hubId} hubId={hubId} />;
}

function HubSearch({ hubId }: { hubId: string }) {
  const [type, setType] = useState(ALL_TYPES);
  const [types, setTypes] = useState<string[]>([]);
  const [destination, setDestination] = useState(NO_DESTINATION);
  const hubs = useHubs();
  const pointsOfInterest = usePointsOfInterest();
  const [state, setState] = useState<SearchState>({ kind: "loading" });

  function chooseType(chosen: string) {
    setState({ kind: "loading" });
    setType(chosen);
  }

  function chooseDestination(chosen: string) {
    setState({ kind: "loading" });
    setDestination(chosen);
  }

  useEffect(() => {
    let active = true;
    const search = searchHubVehicles(hubId, type || undefined, destination || undefined);
    const show = (vehicles: AvailableVehicle[], route?: HubRoute) => {
      if (!active) {
        return;
      }
      setState({ kind: "loaded", vehicles, route });
      // Os tipos do seletor saem sempre da lista sem filtros, para não encolherem quando há tipo ou destino.
      if (type === ALL_TYPES && !destination) {
        setTypes(
          [...new Set(vehicles.map((vehicle) => vehicle.type))].sort((a, b) => a.localeCompare(b, "pt")),
        );
      }
    };
    (destination
      ? Promise.all([getRoute(hubId, destination), search]).then(([route, vehicles]) => show(vehicles, route))
      : search.then(show)
    ).catch(() => {
      if (active) {
        setState({ kind: "failed" });
      }
    });
    return () => {
      active = false;
    };
  }, [hubId, type, destination]);

  return (
    <>
      <Link to="/#hubs" className="back">
        Voltar aos hubs
      </Link>
      <div className="page-head">
        <p className="eyebrow">Encontrar bicicleta</p>
        <h1 className="page-title">Bicicletas disponíveis</h1>
        <p className="lead">
          Hub <strong>{hubName(hubId, hubs)}</strong>. Só aparecem bicicletas com bateria suficiente para
          reservar.
        </p>
      </div>
      <div className="search-filter">
        <label htmlFor="vehicle-type">Tipo de bicicleta</label>
        <select id="vehicle-type" value={type} onChange={(event) => chooseType(event.target.value)}>
          <option value={ALL_TYPES}>Todos os tipos</option>
          {types.map((option) => (
            <option key={option} value={option}>
              {typeLabel(option)}
            </option>
          ))}
        </select>
        <label htmlFor="vehicle-destination">Destino</label>
        <select
          id="vehicle-destination"
          value={destination}
          onChange={(event) => chooseDestination(event.target.value)}
        >
          <option value={NO_DESTINATION}>Sem destino</option>
          {hubs
            .filter((hub) => hub.code !== hubId)
            .map((hub) => (
              <option key={hub.code} value={hub.code}>
                {hub.name}
              </option>
            ))}
          {pointsOfInterest.map((point) => (
            <option key={point.code} value={point.code}>
              {point.name} (sem hub)
            </option>
          ))}
        </select>
      </div>
      <SearchResult state={state} hubId={hubId} hubs={hubs} pointsOfInterest={pointsOfInterest} />
    </>
  );
}

function routeNotice(route: HubRoute, hubs: HubOption[], pointsOfInterest: HubOption[]): string {
  if (!route.known) {
    return "Não há percurso conhecido até este destino.";
  }
  const consumption = onePlace.format(route.consumptionPp ?? 0);
  const required = route.requiredBatteryPercentage;
  const point = pointsOfInterest.find((candidate) => candidate.code === route.destination);
  if (point) {
    return `Até ${point.name} e volta gasta ${consumption} pp; precisa de pelo menos ${required} % de carga. O destino não tem hub, por isso a carga inclui o regresso.`;
  }
  return `Até ${hubName(route.destination, hubs)} gasta ${consumption} pp; precisa de pelo menos ${required} % de carga.`;
}

function SearchResult({
  state,
  hubId,
  hubs,
  pointsOfInterest,
}: {
  state: SearchState;
  hubId: string;
  hubs: HubOption[];
  pointsOfInterest: HubOption[];
}) {
  const navigate = useNavigate();
  if (state.kind === "loading") {
    return (
      <p role="status" className="loading">
        A procurar bicicletas…
      </p>
    );
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="notice form-error">
        Não foi possível carregar as bicicletas. Tente novamente dentro de momentos.
      </p>
    );
  }
  const route = state.route;
  const notice = route && (
    <p role="status" className="notice">
      {routeNotice(route, hubs, pointsOfInterest)}
    </p>
  );
  if (state.vehicles.length === 0 && !route) {
    return (
      <p role="status" className="notice">
        Não há bicicletas disponíveis neste hub.
      </p>
    );
  }
  return (
    <>
      {notice}
      {route?.known && state.vehicles.length === 0 && (
        <p role="status" className="notice">
          Nenhuma bicicleta tem carga suficiente para este destino.
        </p>
      )}
      {state.vehicles.length > 0 && (
        <p className="search-count">
          {state.vehicles.length === 1 ? "1 bicicleta" : `${state.vehicles.length} bicicletas`} com carga para
          reservar
        </p>
      )}
      {state.vehicles.length > 0 && (
        <ul className="search-list" aria-label="Bicicletas disponíveis">
          {state.vehicles.map((vehicle) => (
            <li key={vehicle.id} className="search-item" data-type={vehicle.type}>
              <span className="search-code">{vehicle.code}</span>
              <span className="search-type">{typeLabel(vehicle.type)}</span>
              <span className="battery" aria-hidden="true">
                <span style={{ width: `${Math.min(100, Math.max(0, vehicle.batteryPercentage))}%` }} />
              </span>
              <span className="search-charge">Bateria {vehicle.batteryPercentage} %</span>
              <button
                type="button"
                aria-label={`Reservar agora a ${vehicle.code}`}
                onClick={() =>
                  void navigate(`/hubs/${hubId}/bicicletas/${vehicle.id}/reservar`, {
                    state: { vehicle, hubName: hubName(hubId, hubs) },
                  })
                }
              >
                Reservar agora
              </button>
              <Link
                to={`/hubs/${encodeURIComponent(hubId)}/bicicletas/${encodeURIComponent(vehicle.id)}/reservar-mais-tarde`}
                className="button button-small button-secondary"
              >
                Reservar para mais tarde
              </Link>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
