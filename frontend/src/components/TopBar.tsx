import { Link, NavLink, useNavigate } from "react-router";
import { ROLE_LABELS } from "../api/staff";
import { useStaffSession } from "../session/StaffSession";

export function TopBar() {
  const { session, logout } = useStaffSession();
  const navigate = useNavigate();

  async function handleLogout() {
    await navigate("/", { state: { staffLoggedOut: true } });
    await logout();
  }

  return (
    <header className="topbar">
      <Link to="/" className="brand">
        MarAzul
      </Link>
      <nav aria-label="Principal" className="topbar-nav">
        <NavLink to="/" end>
          Início
        </NavLink>
        <NavLink to="/hubs/hotel-alvina-mar/bicicletas">Encontrar bicicleta</NavLink>
        {session.status === "signed-in" && <NavLink to="/painel">Painel</NavLink>}
      </nav>
      <div className="topbar-session">
        {session.status === "signed-in" ? (
          <>
            <span className="topbar-user">
              {session.account.displayName}
              <span className="badge">{ROLE_LABELS[session.account.role]}</span>
            </span>
            <button type="button" className="button-secondary" onClick={() => void handleLogout()}>
              Sair
            </button>
          </>
        ) : (
          session.status === "anonymous" && (
            <Link to="/entrar" className="button-link">
              Entrar (staff)
            </Link>
          )
        )}
      </div>
    </header>
  );
}
