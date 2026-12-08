import { type FormEvent, useEffect, useState } from "react";
import { useNavigate, useParams } from "react-router";
import { getBooking } from "../api/bookings";
import { ApiError } from "../api/client";
import { type Location, listLocations } from "../api/locations";
import { unlockReservation } from "../api/trips";
import "./UnlockPage.css";

type DestinationsState =
  { kind: "loading" } | { kind: "ready"; destinations: Location[] } | { kind: "failed" };

type UnlockState = { kind: "idle" } | { kind: "loading" } | { kind: "failed"; message: string };

const NO_HUB_SUFFIX = " (sem hub)";

export function errorMessage(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 422 && error.rule === "BR6") {
      return (
        error.problem.detail ??
        "A sua reserva expirou porque passaram mais de 15 minutos. Faça uma nova reserva."
      );
    }
    if (error.status === 403) {
      return "Esta reserva pertence a outro hóspede.";
    }
    if (error.status === 404) {
      return "Não encontrámos esta reserva, ou ela já foi desbloqueada.";
    }
    if (error.status === 400) {
      return "Escolha um destino da lista.";
    }
  }
  return "Não foi possível desbloquear a bicicleta. Tente novamente dentro de momentos.";
}

function optionLabel(location: Location): string {
  return location.kind === "POINT_OF_INTEREST" ? `${location.name}${NO_HUB_SUFFIX}` : location.name;
}

function useDestinations(reservationId: string): DestinationsState {
  const [state, setState] = useState<DestinationsState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    Promise.all([getBooking(reservationId), listLocations()])
      .then(([booking, locations]) => {
        if (active) {
          setState({
            kind: "ready",
            destinations: locations.filter((location) => location.code !== booking.hubId),
          });
        }
      })
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, [reservationId]);

  return state;
}

export function UnlockPage() {
  const { reservationId = "" } = useParams();
  const navigate = useNavigate();
  const destinations = useDestinations(reservationId);
  const [destination, setDestination] = useState("");
  const [state, setState] = useState<UnlockState>({ kind: "idle" });

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setState({ kind: "loading" });
    try {
      const trip = await unlockReservation(reservationId, destination);
      void navigate(`/viagens/${encodeURIComponent(trip.id)}`);
    } catch (error) {
      setState({ kind: "failed", message: errorMessage(error) });
    }
  }

  return (
    <div className="page-narrow">
      <div className="page-head">
        <p className="eyebrow">A sua reserva</p>
        <h1 className="page-title">Desbloquear bicicleta</h1>
        <p className="lead">Tem 15 minutos a partir do início da reserva para desbloquear a bicicleta.</p>
      </div>
      {destinations.kind === "loading" && <p role="status">A carregar os destinos…</p>}
      {destinations.kind === "failed" && (
        <p role="alert" className="form-error">
          Não foi possível carregar os destinos. Tente novamente dentro de momentos.
        </p>
      )}
      {destinations.kind === "ready" && (
        <form className="panel unlock-form" onSubmit={(event) => void handleSubmit(event)}>
          <label htmlFor="unlock-destination">Para onde vai?</label>
          <select
            id="unlock-destination"
            required
            value={destination}
            onChange={(event) => setDestination(event.target.value)}
          >
            <option value="">Escolha um destino</option>
            {destinations.destinations.map((location) => (
              <option key={location.code} value={location.code}>
                {optionLabel(location)}
              </option>
            ))}
          </select>
          <button type="submit" disabled={state.kind === "loading"}>
            {state.kind === "loading" ? "A desbloquear…" : "Desbloquear bicicleta"}
          </button>
          {state.kind === "failed" && (
            <p role="alert" className="form-error">
              {state.message}
            </p>
          )}
        </form>
      )}
    </div>
  );
}
