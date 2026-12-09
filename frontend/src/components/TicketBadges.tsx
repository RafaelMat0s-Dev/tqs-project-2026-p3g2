import { SEVERITY_NAMES, type Ticket } from "../api/tickets";

const lisbonParts = new Intl.DateTimeFormat("pt-PT", {
  day: "2-digit",
  month: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
  hourCycle: "h23",
  timeZone: "Europe/Lisbon",
});

export function formatWhen(instant: string): string {
  const parts = Object.fromEntries(
    lisbonParts.formatToParts(new Date(instant)).map((part) => [part.type, part.value]),
  );
  return `${parts.day}/${parts.month} às ${parts.hour}:${parts.minute}`;
}

export function TicketBadges({ ticket }: { ticket: Ticket }) {
  return (
    <>
      <span className="badge">{SEVERITY_NAMES[ticket.severity]}</span>
      {ticket.overdue && (
        <span className="badge badge-off tickets-overdue">
          <svg aria-hidden="true" viewBox="0 0 16 16" width="12" height="12">
            <circle cx="8" cy="8" r="7" fill="none" stroke="currentColor" strokeWidth="2" />
            <path d="M8 4v4.5l3 2" fill="none" stroke="currentColor" strokeWidth="2" />
          </svg>
          Fora do prazo
        </span>
      )}
    </>
  );
}
