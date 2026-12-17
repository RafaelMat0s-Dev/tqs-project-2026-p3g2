import { useEffect, useRef, useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router";
import { ROLE_LABELS } from "../api/staff";
import { pagesFor } from "../session/staffPages";
import { useStaffSession } from "../session/StaffSession";
import { BrandMark } from "./Art";
import { Footer } from "./Footer";
import { GlobalNav } from "./GlobalNav";
import "./StaffShell.css";

const GROUPS = ["Operação", "Gestão", "Administração"] as const;

export function StaffShell() {
  const { session, logout } = useStaffSession();
  const location = useLocation();
  const navigate = useNavigate();
  const [openPath, setOpenPath] = useState<string>();
  const toggle = useRef<HTMLButtonElement>(null);
  const open = openPath === location.pathname;

  useEffect(() => {
    if (!open) {
      return;
    }
    function close(event: KeyboardEvent) {
      if (event.key === "Escape") {
        setOpenPath(undefined);
        toggle.current?.focus();
      }
    }
    document.addEventListener("keydown", close);
    return () => document.removeEventListener("keydown", close);
  }, [open]);

  if (session.status !== "signed-in") {
    return (
      <>
        <GlobalNav />
        <main id="conteudo">
          <div className="page">
            <Outlet />
          </div>
        </main>
        <Footer />
      </>
    );
  }

  const { account } = session;
  const pages = pagesFor(account.role);

  async function handleLogout() {
    await navigate("/");
    await logout();
  }

  return (
    <div className="shell">
      <header className="shell-bar">
        <NavLink to="/painel" className="brand" aria-label="MarAzul, painel">
          <BrandMark />
          <span className="brand-name">MarAzul</span>
        </NavLink>
        <button
          ref={toggle}
          type="button"
          className="button-small button-quiet shell-menu"
          aria-expanded={open}
          aria-controls="shell-nav"
          onClick={() => setOpenPath(open ? undefined : location.pathname)}
        >
          {open ? "Fechar menu" : "Menu"}
        </button>
      </header>
      <aside id="shell-nav" className={`shell-side${open ? " open" : ""}`} aria-label="Área da equipa">
        <NavLink to="/painel" className="brand shell-brand" aria-label="MarAzul, painel">
          <BrandMark />
          <span className="brand-name">MarAzul</span>
        </NavLink>
        <nav aria-label="Navegação da equipa">
          <NavLink to="/painel" end className="shell-link">
            Painel
          </NavLink>
          {GROUPS.map((group) => {
            const items = pages.filter((page) => page.group === group);
            return (
              items.length > 0 && (
                <section key={group} aria-label={group}>
                  <h2 className="shell-group">{group}</h2>
                  <ul>
                    {items.map((page) => (
                      <li key={page.path}>
                        <NavLink to={page.path} end className="shell-link">
                          {page.label}
                        </NavLink>
                      </li>
                    ))}
                  </ul>
                </section>
              )
            );
          })}
        </nav>
        <div className="shell-account">
          <span className="avatar" aria-hidden="true">
            {account.displayName.charAt(0)}
          </span>
          <span className="shell-who">
            <strong>{account.displayName}</strong>
            <span>{ROLE_LABELS[account.role]}</span>
          </span>
          <button type="button" className="button-small button-quiet" onClick={() => void handleLogout()}>
            Sair
          </button>
        </div>
      </aside>
      <main id="conteudo" className="shell-main">
        <Outlet />
      </main>
      <footer className="shell-footer">
        MarAzul Mobility · Projeto académico de TQS, Universidade de Aveiro · dados fictícios
      </footer>
    </div>
  );
}
