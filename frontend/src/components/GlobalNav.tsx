import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { clearSession, readSession } from "../auth/session";
import { useStaffSession } from "../session/StaffSession";
import { BrandMark } from "./Art";

export const SECTIONS = [
  { hash: "autonomia", label: "Autonomia" },
  { hash: "como-funciona", label: "Como funciona" },
  { hash: "hubs", label: "Hubs" },
  { hash: "para-hoteis", label: "Para hotéis" },
];

export function GlobalNav() {
  const { session } = useStaffSession();
  const location = useLocation();
  const navigate = useNavigate();
  const [openPath, setOpenPath] = useState<string>();
  const open = openPath === location.pathname + location.hash;
  const [, setGuestVersion] = useState(0);
  const guest = readSession();

  function handleGuestLogout() {
    clearSession();
    setGuestVersion((version) => version + 1);
    void navigate("/");
  }

  return (
    <header className="globalnav">
      <div className="globalnav-bar">
        <Link to="/" className="brand" aria-label="MarAzul, início">
          <BrandMark />
          <span className="brand-name">MarAzul</span>
        </Link>
        <button
          type="button"
          className="globalnav-menu button-small"
          aria-expanded={open}
          aria-controls="globalnav-links"
          onClick={() => setOpenPath(open ? undefined : location.pathname + location.hash)}
        >
          {open ? "Fechar" : "Menu"}
        </button>
        <nav aria-label="Principal">
          <ul id="globalnav-links" className={`globalnav-links${open ? " open" : ""}`}>
            {SECTIONS.map((section) => (
              <li key={section.hash}>
                <Link to={`/#${section.hash}`} onClick={() => setOpenPath(undefined)}>
                  {section.label}
                </Link>
              </li>
            ))}
          </ul>
        </nav>
        <div className="globalnav-guest">
          {guest === null ? (
            session.status !== "signed-in" && (
              <Link to="/login" className="button button-small button-quiet">
                Entrar
              </Link>
            )
          ) : (
            <>
              <Link to="/reservas" className="button-small button-quiet">
                As minhas reservas
              </Link>
              <Link to="/historico" className="button-small button-quiet">
                O meu histórico
              </Link>
              <span className="globalnav-guest-name">Olá, {guest.name}</span>
              <button type="button" className="button-small button-quiet" onClick={handleGuestLogout}>
                Sair
              </button>
            </>
          )}
        </div>
        {session.status !== "loading" && (
          <Link
            to={session.status === "signed-in" ? "/painel" : "/entrar"}
            className="button button-small globalnav-cta"
          >
            Área reservada
          </Link>
        )}
      </div>
    </header>
  );
}
