import { useEffect, useState } from "react";
import { Link, Route, Routes, useLocation, useNavigate } from "react-router";
import { RequireGuestSession } from "./auth/RequireGuestSession";
import { clearSession, hasStoredSession, readSession } from "./auth/session";
import "./App.css";
import { TopBar } from "./components/TopBar";
import { AdminStaysPage } from "./pages/AdminStaysPage";
import { ContractPage } from "./pages/ContractPage";
import { DashboardPage } from "./pages/DashboardPage";
import { HomePage } from "./pages/HomePage";
import { LoginPage } from "./pages/LoginPage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { ReservationPage } from "./pages/ReservationPage";
import { ReservePage } from "./pages/ReservePage";
import { SearchPage } from "./pages/SearchPage";
import { StaffAccountsPage } from "./pages/StaffAccountsPage";
import { StaffLoginPage } from "./pages/StaffLoginPage";
import { UnlockPage } from "./pages/UnlockPage";
import { RequireStaff } from "./session/RequireStaff";
import { StaffSessionProvider } from "./session/StaffSession";

export function App() {
  const location = useLocation();
  const navigate = useNavigate();
  const [, setVersion] = useState(0);
  const session = readSession();
  const staffLoggedOut =
    typeof location.state === "object" &&
    location.state !== null &&
    "staffLoggedOut" in location.state &&
    location.state.staffLoggedOut === true;
  const isStaffPage =
    location.pathname === "/entrar" ||
    location.pathname.startsWith("/painel") ||
    location.pathname === "/admin/estadias";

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
    <StaffSessionProvider>
      <a className="skip-link" href="#conteudo">
        Saltar para o conteúdo
      </a>
      {isStaffPage ? (
        <TopBar />
      ) : (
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
            <Link to="/entrar">Entrar (staff)</Link>
          </div>
        </header>
      )}
      <main id="conteudo" className="shell">
        <Routes>
          <Route
            path="/"
            element={
              staffLoggedOut ? (
                <HomePage />
              ) : (
                <RequireGuestSession>
                  <HomePage />
                </RequireGuestSession>
              )
            }
          />
          <Route
            path="/hubs/:hubId/bicicletas"
            element={
              <RequireGuestSession>
                <SearchPage />
              </RequireGuestSession>
            }
          />
          <Route
            path="/hubs/:hubId/bicicletas/:vehicleId/reservar"
            element={
              <RequireGuestSession>
                <ReservePage />
              </RequireGuestSession>
            }
          />
          <Route
            path="/reservas/:reservationId"
            element={
              <RequireGuestSession>
                <ReservationPage />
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
          <Route path="/entrar" element={<StaffLoginPage />} />
          <Route
            path="/painel"
            element={<RequireStaff>{(account) => <DashboardPage account={account} />}</RequireStaff>}
          />
          <Route
            path="/painel/contas"
            element={
              <RequireStaff roles={["ADMINISTRATOR"]}>
                {(account) => <StaffAccountsPage account={account} />}
              </RequireStaff>
            }
          />
          <Route
            path="/painel/contrato"
            element={
              <RequireStaff roles={["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"]}>
                {() => <ContractPage />}
              </RequireStaff>
            }
          />
          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </StaffSessionProvider>
  );
}
