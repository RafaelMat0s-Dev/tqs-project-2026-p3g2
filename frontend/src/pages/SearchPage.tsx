import { useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router";
import { type AvailableVehicle, searchHubVehicles } from "../api/vehicles";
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
      <h1>Bicicletas disponíveis</h1>
      <p>
        Hub <strong>{hubName(hubId)}</strong>. Só aparecem bicicletas com bateria suficiente para reservar.
      </p>
      <div className="card search-filter">
        <label htmlFor="vehicle-type">Tipo de bicicleta</label>
        <select id="vehicle-type" value={type} onChange={(event) => chooseType(event.target.value)}>
          <option value={ALL_TYPES}>Todos os tipos</option>
          {types.map((option) => (
            <option key={option} value={option}>
              {option}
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
    return <p role="status">A procurar bicicletas…</p>;
  }
  if (state.kind === "failed") {
    return (
      <p role="alert" className="search-error">
        Não foi possível carregar as bicicletas. Tente novamente dentro de momentos.
      </p>
    );
  }
  if (state.vehicles.length === 0) {
    return <p role="status">Não há bicicletas disponíveis neste hub.</p>;
  }
  return (
    <ul className="search-list" aria-label="Bicicletas disponíveis">
      {state.vehicles.map((vehicle) => (
        <li key={vehicle.id} className="card search-item">
          <span className="search-code">{vehicle.code}</span>
          <span>{vehicle.type}</span>
          <span>Bateria {vehicle.batteryPercentage} %</span>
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
        </li>
      ))}
    </ul>
  );
}
