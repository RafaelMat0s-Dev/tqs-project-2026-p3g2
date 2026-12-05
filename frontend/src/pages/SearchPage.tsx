import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router";
import { type AvailableVehicle, searchHubVehicles, typeLabel } from "../api/vehicles";
import { hubName } from "../data/hubs";
import "./SearchPage.css";

type SearchState =
  { kind: "loading" } | { kind: "loaded"; vehicles: AvailableVehicle[] } | { kind: "failed" };

const ALL_TYPES = "";

export function SearchPage() {
  const { hubId = "" } = useParams();
  return <HubSearch key={hubId} hubId={hubId} />;
}

function HubSearch({ hubId }: { hubId: string }) {
  const [type, setType] = useState(ALL_TYPES);
  const [types, setTypes] = useState<string[]>([]);
  const [state, setState] = useState<SearchState>({ kind: "loading" });

  function chooseType(chosen: string) {
    setState({ kind: "loading" });
    setType(chosen);
  }

  useEffect(() => {
    let active = true;
    searchHubVehicles(hubId, type || undefined)
      .then((vehicles) => {
        if (!active) {
          return;
        }
        setState({ kind: "loaded", vehicles });
        if (type === ALL_TYPES) {
          setTypes(
            [...new Set(vehicles.map((vehicle) => vehicle.type))].sort((a, b) => a.localeCompare(b, "pt")),
          );
        }
      })
      .catch(() => {
        if (active) {
          setState({ kind: "failed" });
        }
      });
    return () => {
      active = false;
    };
  }, [hubId, type]);

  return (
    <>
      <Link to="/#hubs" className="back">
        Voltar aos hubs
      </Link>
      <div className="page-head">
        <p className="eyebrow">Encontrar bicicleta</p>
        <h1 className="page-title">Bicicletas disponíveis</h1>
        <p className="lead">
          Hub <strong>{hubName(hubId)}</strong>. Só aparecem bicicletas com bateria suficiente para reservar.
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
      </div>
      <SearchResult state={state} hubId={hubId} />
    </>
  );
}

function SearchResult({ state, hubId }: { state: SearchState; hubId: string }) {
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
  if (state.vehicles.length === 0) {
    return (
      <p role="status" className="notice">
        Não há bicicletas disponíveis neste hub.
      </p>
    );
  }
  return (
    <ul className="search-list" aria-label="Bicicletas disponíveis">
      {state.vehicles.map((vehicle) => (
        <li key={vehicle.id} className="search-item">
          <span className="search-code">{vehicle.code}</span>
          <span className="search-type">{typeLabel(vehicle.type)}</span>
          <span className="battery" aria-hidden="true">
            <span style={{ width: `${Math.min(100, Math.max(0, vehicle.batteryPercentage))}%` }} />
          </span>
          <span className="search-charge">Bateria {vehicle.batteryPercentage} %</span>
          <button
            type="button"
            aria-label={`Reservar a ${vehicle.code}`}
            onClick={() =>
              void navigate(`/hubs/${hubId}/bicicletas/${vehicle.id}/reservar`, {
                state: { vehicle, hubName: hubName(hubId) },
              })
            }
          >
            Reservar
          </button>
          <Link
            to={`/hubs/${encodeURIComponent(hubId)}/bicicletas/${encodeURIComponent(vehicle.id)}/reservar-mais-tarde`}
            className="button button-small"
          >
            Reservar para mais tarde
          </Link>
        </li>
      ))}
    </ul>
  );
}
