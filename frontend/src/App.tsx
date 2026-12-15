import { type ReactNode, useEffect } from "react";
import { Outlet, Route, Routes, useLocation, useNavigate } from "react-router";
import type { StaffAccount, StaffRole } from "./api/staff";
import { RequireGuestSession } from "./auth/RequireGuestSession";
import { clearSession, hasStoredSession, readSession } from "./auth/session";
import { Footer } from "./components/Footer";
import { GlobalNav } from "./components/GlobalNav";
import { AdminStaysPage } from "./pages/AdminStaysPage";
import { ContractPage } from "./pages/ContractPage";
import { DashboardPage } from "./pages/DashboardPage";
import { FleetManagementPage } from "./pages/FleetManagementPage";
import { FleetPage } from "./pages/FleetPage";
import { IndicatorsPage } from "./pages/IndicatorsPage";
import { LandingPage } from "./pages/LandingPage";
import { LoginPage } from "./pages/LoginPage";
import { MetricsPage } from "./pages/MetricsPage";
import { MyBookingsPage } from "./pages/MyBookingsPage";
import { MyHistoryPage } from "./pages/MyHistoryPage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { ReservationPage } from "./pages/ReservationPage";
import { ReservePage } from "./pages/ReservePage";
import { ScheduleReservePage } from "./pages/ScheduleReservePage";
import { SearchPage } from "./pages/SearchPage";
import { StaffAccountsPage } from "./pages/StaffAccountsPage";
import { StaffLoginPage } from "./pages/StaffLoginPage";
import { MyTicketsPage } from "./pages/MyTicketsPage";
import { TicketsPage } from "./pages/TicketsPage";
import { TripPage } from "./pages/TripPage";
import { TripsInProgressPage } from "./pages/TripsInProgressPage";
import { UnlockPage } from "./pages/UnlockPage";
import { UsageRulesPage } from "./pages/UsageRulesPage";
import { RequireStaff } from "./session/RequireStaff";
import { StaffSessionProvider } from "./session/StaffSession";

function PageLayout() {
  return (
    <div className="page">
      <Outlet />
    </div>
  );
}

function staffOnly(page: (account: StaffAccount) => ReactNode, roles?: StaffRole[]) {
  return <RequireStaff roles={roles}>{page}</RequireStaff>;
}

function guestOnly(page: ReactNode) {
  return <RequireGuestSession>{page}</RequireGuestSession>;
}

export function App() {
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    if (readSession() === null && hasStoredSession()) {
      clearSession();
      void navigate("/login?sessao=terminou", {
        replace: true,
        state: location.pathname === "/login" ? undefined : { from: location.pathname + location.search },
      });
    }
  }, [location.pathname, location.search, navigate]);

  return (
    <StaffSessionProvider>
      <a className="skip-link" href="#conteudo">
        Saltar para o conteúdo
      </a>
      <GlobalNav />
      <main id="conteudo">
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/entrar" element={<StaffLoginPage />} />
          <Route element={<PageLayout />}>
            <Route path="/login" element={<LoginPage />} />
            <Route path="/admin/estadias" element={<AdminStaysPage />} />
            <Route path="/hubs/:hubId/bicicletas" element={guestOnly(<SearchPage />)} />
            <Route path="/hubs/:hubId/bicicletas/:vehicleId/reservar" element={guestOnly(<ReservePage />)} />
            <Route
              path="/hubs/:hubId/bicicletas/:vehicleId/reservar-mais-tarde"
              element={guestOnly(<ScheduleReservePage />)}
            />
            <Route path="/reservas" element={guestOnly(<MyBookingsPage />)} />
            <Route path="/historico" element={guestOnly(<MyHistoryPage />)} />
            <Route path="/reservas/:reservationId" element={guestOnly(<ReservationPage />)} />
            <Route path="/reservas/:reservationId/desbloquear" element={guestOnly(<UnlockPage />)} />
            <Route path="/viagens/:tripId" element={guestOnly(<TripPage />)} />
            <Route
              path="/painel"
              element={staffOnly((account) => (
                <DashboardPage account={account} />
              ))}
            />
            <Route
              path="/painel/contas"
              element={staffOnly(
                (account) => (
                  <StaffAccountsPage account={account} />
                ),
                ["ADMINISTRATOR"],
              )}
            />
            <Route
              path="/painel/contrato"
              element={staffOnly(
                () => (
                  <ContractPage />
                ),
                ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
              )}
            />
            <Route
              path="/painel/regras"
              element={staffOnly(
                () => (
                  <UsageRulesPage />
                ),
                ["ADMINISTRATOR", "CLIENT_MANAGER"],
              )}
            />
            <Route
              path="/painel/metricas"
              element={staffOnly(
                () => (
                  <MetricsPage />
                ),
                ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
              )}
            />
            <Route
              path="/painel/indicadores"
              element={staffOnly(
                () => (
                  <IndicatorsPage />
                ),
                ["ADMINISTRATOR", "COORDINATOR", "CLIENT_MANAGER"],
              )}
            />
            <Route
              path="/painel/frota"
              element={staffOnly(
                () => (
                  <FleetPage />
                ),
                ["COORDINATOR", "TECHNICIAN"],
              )}
            />
            <Route
              path="/painel/frota/gestao"
              element={staffOnly(
                () => (
                  <FleetManagementPage />
                ),
                ["COORDINATOR", "TECHNICIAN"],
              )}
            />
            <Route
              path="/painel/bilhetes"
              element={staffOnly(
                () => (
                  <TicketsPage />
                ),
                ["COORDINATOR"],
              )}
            />
            <Route
              path="/painel/viagens"
              element={staffOnly(
                () => (
                  <TripsInProgressPage />
                ),
                ["COORDINATOR"],
              )}
            />
            <Route
              path="/painel/meus-bilhetes"
              element={staffOnly(
                () => (
                  <MyTicketsPage />
                ),
                ["TECHNICIAN"],
              )}
            />
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Routes>
      </main>
      <Footer />
    </StaffSessionProvider>
  );
}
