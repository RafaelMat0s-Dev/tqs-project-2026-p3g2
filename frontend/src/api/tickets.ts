import { apiFetch } from "./client";

export type Severity = "CRITICAL" | "NORMAL" | "PLANNED";

export interface Ticket {
  id: string;
  vehicleCode: string;
  severity: Severity;
  description: string;
  openedAt: string;
  deadline: string;
  state: string;
  overdue: boolean;
}

export interface OpenTicketRequest {
  vehicleCode: string;
  severity: Severity;
  description: string;
}

export const SEVERITY_ORDER: Severity[] = ["CRITICAL", "NORMAL", "PLANNED"];

export const SEVERITY_NAMES: Record<Severity, string> = {
  CRITICAL: "Crítica",
  NORMAL: "Normal",
  PLANNED: "Planeada",
};

export function listOpenTickets(): Promise<Ticket[]> {
  return apiFetch<Ticket[]>("/api/tickets");
}

export function openTicket(request: OpenTicketRequest): Promise<Ticket> {
  return apiFetch<Ticket>("/api/tickets", { method: "POST", body: JSON.stringify(request) });
}
