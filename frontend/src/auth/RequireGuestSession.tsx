import type { ReactNode } from "react";
import { Navigate, useLocation } from "react-router";
import { readSession } from "./session";

export function RequireGuestSession({ children }: { children: ReactNode }) {
  const location = useLocation();
  if (readSession() === null) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  return children;
}
