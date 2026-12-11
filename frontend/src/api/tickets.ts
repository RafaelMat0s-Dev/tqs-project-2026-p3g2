import { apiFetch } from "./client";

export type Severity = "CRITICAL" | "NORMAL" | "PLANNED";

export interface TicketAssignee {
  id: string;
  name: string;
}

export interface Technician {
  id: string;
  name: string;
}

export interface Ticket {
  id: string;
  vehicleCode: string;
  severity: Severity;
  description: string;
  openedAt: string;
  deadline: string;
  state: string;
  overdue: boolean;
  assignee?: TicketAssignee | null;
  closedAt?: string | null;
  resolution?: string | null;
  closedOnTime?: boolean | null;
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

export function listTechnicians(): Promise<Technician[]> {
  return apiFetch<Technician[]>("/api/tickets/technicians");
}

export function assignTicket(ticketId: string, technicianId: string): Promise<Ticket> {
  return apiFetch<Ticket>(`/api/tickets/${encodeURIComponent(ticketId)}/assignee`, {
    method: "PUT",
    body: JSON.stringify({ technicianId }),
  });
}

export function listMyTickets(): Promise<Ticket[]> {
  return apiFetch<Ticket[]>("/api/tickets/mine");
}

export function closeTicket(ticketId: string, resolution: string): Promise<Ticket> {
  return apiFetch<Ticket>(`/api/tickets/${encodeURIComponent(ticketId)}/close`, {
    method: "POST",
    body: JSON.stringify({ resolution }),
  });
}
