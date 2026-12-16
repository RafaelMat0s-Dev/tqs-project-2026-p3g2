import { type ReactNode, useEffect } from "react";
import { Outlet, Route, Routes, useLocation, useNavigate } from "react-router";
import type { StaffAccount, StaffRole } from "./api/staff";
import { RequireGuestSession } from "./auth/RequireGuestSession";
import { clearSession, hasStoredSession, readSession } from "./auth/session";
import { Footer } from "./components/Footer";
import { GlobalNav } from "./components/GlobalNav";
import { StaffShell } from "./components/StaffShell";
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
import { rolesOf } from "./session/staffPages";
import { StaffSessionProvider } from "./session/StaffSession";

function PublicLayout() {
  return (
    <>
      <GlobalNav />
      <main id="conteudo">
        <Outlet />
      </main>
      <Footer />
    </>
  );
}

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
      <Routes>
        <Route element={<PublicLayout />}>
          <Route path="/" element={<LandingPage />} />
          <Route path="/entrar" element={<StaffLoginPage />} />
          <Route element={<PageLayout />}>
            <Route path="/login" element={<LoginPage />} />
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
            <Route path="*" element={<NotFoundPage />} />
          </Route>
        </Route>
        <Route element={<StaffShell />}>
          <Route
            path="/admin/estadias"
            element={staffOnly(
              () => (
                <AdminStaysPage />
              ),
              rolesOf("/admin/estadias"),
            )}
          />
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
              rolesOf("/painel/contas"),
            )}
          />
          <Route
            path="/painel/contrato"
            element={staffOnly(
              () => (
                <ContractPage />
              ),
              rolesOf("/painel/contrato"),
            )}
          />
          <Route
            path="/painel/regras"
            element={staffOnly(
              () => (
                <UsageRulesPage />
              ),
              rolesOf("/painel/regras"),
            )}
          />
          <Route
            path="/painel/metricas"
            element={staffOnly(
              () => (
                <MetricsPage />
              ),
              rolesOf("/painel/metricas"),
            )}
          />
          <Route
            path="/painel/indicadores"
            element={staffOnly(
              () => (
                <IndicatorsPage />
              ),
              rolesOf("/painel/indicadores"),
            )}
          />
          <Route
            path="/painel/frota"
            element={staffOnly(
              () => (
                <FleetPage />
              ),
              rolesOf("/painel/frota"),
            )}
          />
          <Route
            path="/painel/frota/gestao"
            element={staffOnly(
              () => (
                <FleetManagementPage />
              ),
              rolesOf("/painel/frota/gestao"),
            )}
          />
          <Route
            path="/painel/bilhetes"
            element={staffOnly(
              () => (
                <TicketsPage />
              ),
              rolesOf("/painel/bilhetes"),
            )}
          />
          <Route
            path="/painel/viagens"
            element={staffOnly(
              () => (
                <TripsInProgressPage />
              ),
              rolesOf("/painel/viagens"),
            )}
          />
          <Route
            path="/painel/meus-bilhetes"
            element={staffOnly(
              () => (
                <MyTicketsPage />
              ),
              rolesOf("/painel/meus-bilhetes"),
            )}
          />
        </Route>
      </Routes>
    </StaffSessionProvider>
  );
}
