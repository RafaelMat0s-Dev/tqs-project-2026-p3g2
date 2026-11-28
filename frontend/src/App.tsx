import { Route, Routes } from "react-router";
import { TopBar } from "./components/TopBar";
import { ContractPage } from "./pages/ContractPage";
import { DashboardPage } from "./pages/DashboardPage";
import { HomePage } from "./pages/HomePage";
import { NotFoundPage } from "./pages/NotFoundPage";
import { StaffAccountsPage } from "./pages/StaffAccountsPage";
import { StaffLoginPage } from "./pages/StaffLoginPage";
import { UnlockPage } from "./pages/UnlockPage";
import { RequireStaff } from "./session/RequireStaff";
import { StaffSessionProvider } from "./session/StaffSession";

export function App() {
  return (
    <StaffSessionProvider>
      <a className="skip-link" href="#conteudo">
        Saltar para o conteúdo
      </a>
      <TopBar />
      <main id="conteudo" className="shell">
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/reservas/:reservationId/desbloquear" element={<UnlockPage />} />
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
