import { useEffect, useState } from "react";
import { ApiError } from "../api/client";
import { authorizeMinor, fetchMyStay, revokeMinor, type MyStay, type StayOccupant } from "../api/guests";
import "./MyStaySection.css";

export function authorizationErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 422 && error.rule === "BR14") {
    return "Só um adulto desta estadia pode autorizar.";
  }
  return "Não foi possível alterar a autorização. Tente novamente dentro de momentos.";
}

export function MyStaySection({ heading: Heading = "h2" }: { heading?: "h2" | "h4" }) {
  const [stay, setStay] = useState<MyStay | null>(null);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [message, setMessage] = useState("");

  useEffect(() => {
    let active = true;
    fetchMyStay()
      .then((result) => active && setStay(result))
      .catch(() => undefined);
    return () => {
      active = false;
    };
  }, []);

  if (stay === null) {
    return null;
  }
  if (!stay.me.adult) {
    return (
      <section className="card my-stay" aria-labelledby="minha-estadia-titulo">
        <Heading id="minha-estadia-titulo">A minha estadia</Heading>
        <p>
          Como menor, só pode reservar se um adulto da sua estadia o autorizar e se cumprir a idade mínima do
          serviço.
        </p>
      </section>
    );
  }

  const minors = stay.occupants.filter((occupant) => occupant.minor);

  async function toggle(minor: StayOccupant) {
    setBusyId(minor.id);
    setMessage("");
    try {
      if (minor.authorized) {
        await revokeMinor(minor.id);
      } else {
        await authorizeMinor(minor.id);
      }
      setStay((current) =>
        current === null
          ? current
          : {
              ...current,
              occupants: current.occupants.map((occupant) =>
                occupant.id === minor.id ? { ...occupant, authorized: !minor.authorized } : occupant,
              ),
            },
      );
    } catch (error) {
      setMessage(authorizationErrorMessage(error));
    } finally {
      setBusyId(null);
    }
  }

  return (
    <section className="card my-stay" aria-labelledby="minha-estadia-titulo">
      <Heading id="minha-estadia-titulo">A minha estadia</Heading>
      {minors.length === 0 ? (
        <p>Não há menores na sua estadia.</p>
      ) : (
        <>
          <p className="my-stay-intro">Autorize os menores da estadia a reservar.</p>
          {minors.some((minor) => minor.canBeAuthorized && !minor.authorized) && (
            <p className="my-stay-hint">Ative a autorização para que o menor possa reservar bicicletas.</p>
          )}
          <ul className="my-stay-list">
            {minors.map((minor) => (
              <li key={minor.id} className="my-stay-item">
                <span id={`menor-${minor.id}`} className="my-stay-name">
                  {minor.name}
                </span>
                {minor.canBeAuthorized ? (
                  <button
                    type="button"
                    role="switch"
                    aria-checked={minor.authorized}
                    aria-labelledby={`menor-${minor.id}`}
                    className="my-stay-switch"
                    disabled={busyId === minor.id}
                    onClick={() => void toggle(minor)}
                  >
                    <span className="my-stay-track" aria-hidden="true" />
                    <span>{minor.authorized ? "Autorizado a reservar" : "Sem autorização"}</span>
                  </button>
                ) : (
                  <span className="my-stay-note">Ainda não pode reservar (demasiado jovem)</span>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
      <p role="alert" aria-live="polite" className="my-stay-error">
        {message}
      </p>
    </section>
  );
}
