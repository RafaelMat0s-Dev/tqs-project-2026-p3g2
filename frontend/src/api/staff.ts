import { ApiError, apiFetch, forgetCsrfToken } from "./client";

export type StaffRole = "ADMINISTRATOR" | "COORDINATOR" | "TECHNICIAN" | "CLIENT_MANAGER";

export interface StaffAccount {
  id: string;
  email: string;
  displayName: string;
  role: StaffRole;
  active: boolean;
}

export interface NewStaffAccount {
  email: string;
  displayName: string;
  password: string;
  role: StaffRole;
}

export const ROLE_LABELS: Record<StaffRole, string> = {
  ADMINISTRATOR: "Administradora",
  COORDINATOR: "Operador",
  TECHNICIAN: "Técnico",
  CLIENT_MANAGER: "Gestora do cliente",
};

export const STAFF_ROLES = Object.keys(ROLE_LABELS) as StaffRole[];

export function isStaffAccount(value: unknown): value is StaffAccount {
  if (typeof value !== "object" || value === null) {
    return false;
  }
  const account = value as Partial<StaffAccount>;
  return (
    typeof account.id === "string" &&
    typeof account.email === "string" &&
    typeof account.displayName === "string" &&
    typeof account.role === "string" &&
    account.role in ROLE_LABELS
  );
}

export async function currentStaff(): Promise<StaffAccount | null> {
  try {
    const session = await apiFetch<unknown>("/api/auth/session");
    return isStaffAccount(session) ? session : null;
  } catch {
    return null;
  }
}

export async function signIn(email: string, password: string): Promise<StaffAccount> {
  const account = await apiFetch<unknown>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  forgetCsrfToken();
  if (!isStaffAccount(account)) {
    throw new ApiError(500, { detail: "Resposta inesperada do servidor." });
  }
  return account;
}

export async function signOut(): Promise<void> {
  try {
    await apiFetch<unknown>("/api/auth/logout", { method: "POST" });
  } finally {
    forgetCsrfToken();
  }
}

export function listStaff(): Promise<StaffAccount[]> {
  return apiFetch<StaffAccount[]>("/api/auth/staff");
}

export function createStaff(account: NewStaffAccount): Promise<StaffAccount> {
  return apiFetch<StaffAccount>("/api/auth/staff", { method: "POST", body: JSON.stringify(account) });
}

export function deactivateStaff(id: string): Promise<StaffAccount> {
  return apiFetch<StaffAccount>(`/api/auth/staff/${encodeURIComponent(id)}/deactivate`, { method: "PATCH" });
}
