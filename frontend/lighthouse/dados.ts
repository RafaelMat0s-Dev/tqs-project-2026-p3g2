import type { StaffAccount, StaffRole } from "../src/api/staff.ts";
import type { GuestSession } from "../src/auth/session.ts";

export const CONTAS: Record<StaffRole, StaffAccount> = {
  ADMINISTRATOR: {
    id: "a1",
    email: "ana@marazul.test",
    displayName: "Ana Teixeira",
    role: "ADMINISTRATOR",
    active: true,
  },
  COORDINATOR: {
    id: "r1",
    email: "rui@marazul.test",
    displayName: "Rui Sampaio",
    role: "COORDINATOR",
    active: true,
  },
  TECHNICIAN: {
    id: "t1",
    email: "tiago@marazul.test",
    displayName: "Tiago Marques",
    role: "TECHNICIAN",
    active: true,
  },
  CLIENT_MANAGER: {
    id: "h1",
    email: "helena@marazul.test",
    displayName: "Helena Quaresma",
    role: "CLIENT_MANAGER",
    active: true,
  },
};

const DUAS_HORAS_MS = 2 * 60 * 60 * 1000;

export function sessaoDoHospede(agora: Date): GuestSession {
  return {
    token: "lighthouse-token",
    guestId: "g1",
    name: "Marta Ferreira",
    expiresAt: new Date(agora.getTime() + DUAS_HORAS_MS).toISOString(),
  };
}

/** Resposta simulada para a API; `null` quer dizer que o pedido não está simulado. */
export function respostaSimulada(
  metodo: string,
  caminho: string,
  papel: StaffRole | null,
): { estado: number; corpo: unknown } | null {
  if (metodo === "GET" && caminho === "/api/auth/session") {
    return papel === null ? { estado: 401, corpo: { status: 401 } } : { estado: 200, corpo: CONTAS[papel] };
  }
  return null;
}
