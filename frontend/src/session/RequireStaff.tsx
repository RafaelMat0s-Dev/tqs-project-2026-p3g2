import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router";
import type { StaffAccount, StaffRole } from "../api/staff";
import { useStaffSession } from "./StaffSession";

interface RequireStaffProps {
  roles?: StaffRole[];
  children: (account: StaffAccount) => ReactNode;
}

export function RequireStaff({ roles, children }: RequireStaffProps) {
  const { session } = useStaffSession();
  const location = useLocation();

  if (session.status === "loading") {
    return <p role="status">A verificar a sessão…</p>;
  }
  if (session.status === "anonymous") {
    return <Navigate to="/entrar" replace state={{ from: location.pathname }} />;
  }
  if (roles && !roles.includes(session.account.role)) {
    return (
      <>
        <h1>Sem acesso</h1>
        <p role="alert">O seu perfil não tem acesso a esta página.</p>
      </>
    );
  }
  return <>{children(session.account)}</>;
}
