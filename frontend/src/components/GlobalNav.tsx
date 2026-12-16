import { useEffect, useRef, useState } from "react";
import { Link, NavLink, useLocation, useNavigate } from "react-router";
import { ROLE_LABELS } from "../api/staff";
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
  const { session, logout } = useStaffSession();
  const location = useLocation();
  const navigate = useNavigate();
  const here = location.pathname + location.hash;
  const [openMenu, setOpenMenu] = useState<{ which: "sections" | "account"; at: string }>();
  const open = openMenu?.which === "sections" && openMenu.at === here;
  const accountOpen = openMenu?.which === "account" && openMenu.at === here;
  const accountRef = useRef<HTMLDivElement>(null);
  const accountButtonRef = useRef<HTMLButtonElement>(null);
  const [, setGuestVersion] = useState(0);
  const guest = readSession();
  const firstName = guest?.name.trim().split(/\s+/)[0] ?? "";
  const inStaffArea = location.pathname.startsWith("/painel") && session.status === "signed-in";

  useEffect(() => {
    if (!accountOpen) {
      return;
    }
    function closeWhenOutside(event: PointerEvent) {
      if (!accountRef.current?.contains(event.target as Node)) {
        setOpenMenu(undefined);
      }
    }
    function closeOnEscape(event: KeyboardEvent) {
      if (event.key === "Escape" && accountRef.current?.contains(event.target as Node)) {
        setOpenMenu(undefined);
        accountButtonRef.current?.focus();
      }
    }
    document.addEventListener("pointerdown", closeWhenOutside);
    document.addEventListener("keydown", closeOnEscape);
    return () => {
      document.removeEventListener("pointerdown", closeWhenOutside);
      document.removeEventListener("keydown", closeOnEscape);
    };
  }, [accountOpen]);

  function toggle(which: "sections" | "account") {
    setOpenMenu(openMenu?.which === which && openMenu.at === here ? undefined : { which, at: here });
  }

  async function handleLogout() {
    await navigate("/");
    await logout();
  }

  function handleGuestLogout() {
    setOpenMenu(undefined);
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
          onClick={() => toggle("sections")}
        >
          {open ? "Fechar" : "Menu"}
        </button>
        <nav aria-label="Principal">
          <ul id="globalnav-links" className={`globalnav-links${open ? " open" : ""}`}>
            {SECTIONS.map((section) => (
              <li key={section.hash}>
                <Link to={`/#${section.hash}`} onClick={() => setOpenMenu(undefined)}>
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
            <div className="globalnav-account" ref={accountRef}>
              <button
                ref={accountButtonRef}
                type="button"
                className="button-small button-quiet globalnav-account-button"
                aria-expanded={accountOpen}
                aria-controls="globalnav-conta"
                onClick={() => toggle("account")}
              >
                <span className="visually-hidden">Conta de</span>{" "}
                <span className="globalnav-account-name">{firstName}</span>
                <svg
                  className="globalnav-chevron"
                  viewBox="0 0 12 12"
                  width="12"
                  height="12"
                  aria-hidden="true"
                >
                  <path
                    d="M2.5 4.5 6 8l3.5-3.5"
                    fill="none"
                    stroke="currentColor"
                    strokeWidth="1.5"
                    strokeLinecap="round"
                    strokeLinejoin="round"
                  />
                </svg>
              </button>
              <ul id="globalnav-conta" className="globalnav-account-list" hidden={!accountOpen}>
                <li>
                  <Link to="/reservas" onClick={() => setOpenMenu(undefined)}>
                    As minhas reservas
                  </Link>
                </li>
                <li>
                  <Link to="/historico" onClick={() => setOpenMenu(undefined)}>
                    O meu histórico
                  </Link>
                </li>
                <li className="globalnav-account-exit">
                  <button type="button" onClick={handleGuestLogout}>
                    Sair
                  </button>
                </li>
              </ul>
            </div>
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
      {inStaffArea && (
        <div className="localnav">
          <div className="localnav-bar">
            <NavLink to="/painel" end className="localnav-title">
              Painel
            </NavLink>
            <div className="localnav-session">
              <span className="localnav-user">
                <span className="avatar" aria-hidden="true">
                  {session.account.displayName.charAt(0)}
                </span>
                <span>{session.account.displayName}</span>
                <span className="badge">{ROLE_LABELS[session.account.role]}</span>
              </span>
              <button type="button" className="button-small button-quiet" onClick={() => void handleLogout()}>
                Sair
              </button>
            </div>
          </div>
        </div>
      )}
    </header>
  );
}
