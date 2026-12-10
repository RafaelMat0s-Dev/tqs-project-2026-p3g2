import { useEffect, useRef, useState } from "react";
import { Link } from "react-router";
import { type FleetVehicle, listFleet } from "../api/fleet";
import { listMyTickets, type Ticket } from "../api/tickets";
import { typeLabel } from "../api/vehicles";
import { formatWhen, TicketBadges } from "../components/TicketBadges";
import { hubName, useHubs } from "../data/hubs";
import { type Load } from "./load";
import { TicketClose } from "./TicketClose";
import "./TicketsPage.css";

interface Notice {
  kind: "ok" | "error";
  text: string;
}

const GONE = "Este bilhete já não lhe está atribuído ou já foi fechado. A lista foi atualizada.";

export function MyTicketsPage() {
  const [tickets, setTickets] = useState<Load<Ticket[]>>({ kind: "loading" });
  const [vehicles, setVehicles] = useState<FleetVehicle[]>([]);
  const [version, setVersion] = useState(0);
  const [openId, setOpenId] = useState<string | null>(null);
  const [sendingId, setSendingId] = useState<string | null>(null);
  const [notice, setNotice] = useState<Notice | null>(null);
  const noticeRef = useRef<HTMLParagraphElement>(null);
  const network = useHubs();

  useEffect(() => {
    if (notice !== null) {
      noticeRef.current?.focus();
    }
  }, [notice]);

  useEffect(() => {
    let active = true;
    listMyTickets()
      .then((value) => active && setTickets({ kind: "loaded", value }))
      .catch(() => active && setTickets({ kind: "failed" }));
    listFleet()
      .then((value) => active && setVehicles(value))
      .catch(() => active && setVehicles([]));
    return () => {
      active = false;
    };
  }, [version]);

  function reload() {
    setVersion((current) => current + 1);
  }

  function retry() {
    setTickets({ kind: "loading" });
    setVersion((current) => current + 1);
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Manutenção</p>
        <h1 className="page-title">Os meus bilhetes</h1>
        <p className="lead">Atribuídos pelo operador, do prazo mais curto para o mais longo.</p>
      </div>
      <section className="panel" aria-labelledby="bilhetes-atribuidos">
        <h2 id="bilhetes-atribuidos">
          {tickets.kind === "loaded"
            ? `Bilhetes atribuídos (${tickets.value.length})`
            : "Bilhetes atribuídos"}
        </h2>
        {notice && (
          <p
            key={notice.kind}
            ref={noticeRef}
            tabIndex={-1}
            role={notice.kind === "ok" ? "status" : "alert"}
            className={`notice ${notice.kind === "ok" ? "form-ok" : "form-error"}`}
          >
            {notice.text}
          </p>
        )}
        {tickets.kind === "loading" && (
          <p role="status" className="loading">
            A carregar os bilhetes…
          </p>
        )}
        {tickets.kind === "failed" && (
          <div className="notice">
            <p role="alert" className="form-error">
              Não foi possível carregar os bilhetes.
            </p>
            <button type="button" className="button-small" onClick={retry}>
              Tentar de novo
            </button>
          </div>
        )}
        {tickets.kind === "loaded" && tickets.value.length === 0 && (
          <p className="hint">Não tem bilhetes atribuídos.</p>
        )}
        {tickets.kind === "loaded" && tickets.value.length > 0 && (
          <ul className="tickets-list" aria-label="Bilhetes atribuídos">
            {tickets.value.map((ticket) => {
              const vehicle = vehicles.find((candidate) => candidate.code === ticket.vehicleCode);
              return (
                <li key={ticket.id} className="tickets-card">
                  <div className="tickets-card-head">
                    <h3>{ticket.vehicleCode}</h3>
                    <TicketBadges ticket={ticket} />
                  </div>
                  {vehicle && (
                    <p className="tickets-vehicle">
                      {hubName(vehicle.baseHubCode, network)} · {typeLabel(vehicle.type)}
                    </p>
                  )}
                  <p className="hint">
                    Prazo: <time dateTime={ticket.deadline}>{formatWhen(ticket.deadline)}</time>
                  </p>
                  <p className="tickets-description">{ticket.description}</p>
                  <TicketClose
                    ticket={ticket}
                    open={openId === ticket.id}
                    blocked={sendingId !== null && sendingId !== ticket.id}
                    onSending={(sending) => setSendingId(sending ? ticket.id : null)}
                    onOpen={() => {
                      setNotice(null);
                      setOpenId(ticket.id);
                    }}
                    onCancel={() => setOpenId(null)}
                    onClosed={(closed) => {
                      setOpenId((current) => (current === ticket.id ? null : current));
                      setNotice({
                        kind: "ok",
                        text: `Bilhete da ${ticket.vehicleCode} fechado ${closed.closedOnTime === false ? "fora do prazo" : "no prazo"}.`,
                      });
                      setTickets((current) =>
                        current.kind === "loaded"
                          ? { kind: "loaded", value: current.value.filter((t) => t.id !== ticket.id) }
                          : current,
                      );
                      reload();
                    }}
                    onGone={() => {
                      setOpenId((current) => (current === ticket.id ? null : current));
                      setNotice({ kind: "error", text: GONE });
                      reload();
                    }}
                  />
                </li>
              );
            })}
          </ul>
        )}
      </section>
    </>
  );
}
