import { useEffect, useState } from "react";
import { Link, Route, Routes, useLocation, useNavigate } from "react-router";
import { RequireGuestSession } from "./auth/RequireGuestSession";
import { clearSession, hasStoredSession, readSession } from "./auth/session";
import "./App.css";
import { AdminStaysPage } from "./pages/AdminStaysPage";
import { HomePage } from "./pages/HomePage";
import { LoginPage } from "./pages/LoginPage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { UnlockPage } from "./pages/UnlockPage";

export function App() {
  const location = useLocation();
  const navigate = useNavigate();
  const [, setVersion] = useState(0);
  const session = readSession();

  useEffect(() => {
    if (readSession() === null && hasStoredSession()) {
      clearSession();
      void navigate("/login?sessao=terminou", {
        replace: true,
        state: location.pathname === "/login" ? undefined : { from: location.pathname + location.search },
      });
    }
  }, [location.pathname, location.search, navigate]);

  function handleLogout() {
    clearSession();
    setVersion((version) => version + 1);
    void navigate("/");
  }

  return (
    <>
      <a className="skip-link" href="#conteudo">
        Saltar para o conteúdo
      </a>
      <header className="topbar">
        <span className="brand">MarAzul</span>
        <div className="topbar-session">
          {session === null ? (
            <Link to="/login">Entrar</Link>
          ) : (
            <>
              <span>Olá, {session.name}</span>
              <button type="button" onClick={handleLogout}>
                Sair
              </button>
            </>
          )}
        </div>
      </header>
      <main id="conteudo" className="shell">
        <Routes>
          <Route
            path="/"
            element={
              <RequireGuestSession>
                <HomePage />
              </RequireGuestSession>
            }
          />
          <Route path="/admin/estadias" element={<AdminStaysPage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route
            path="/reservas/:reservationId/desbloquear"
            element={
              <RequireGuestSession>
                <UnlockPage />
              </RequireGuestSession>
            }
          />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </>
  );
}
