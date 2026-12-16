import { type FormEvent, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { type Booking, listMyBookings } from "../api/bookings";
import { MyStaySection } from "../components/MyStaySection";
import { hubName, useHubs } from "../data/hubs";
import { formatDayMonth, formatTime } from "../time/lisbon";
import "./GuestHome.css";

type BookingsState = { kind: "loading" } | { kind: "loaded"; bookings: Booking[] } | { kind: "failed" };

function BookingHighlight({ booking }: { booking: Booking }) {
  const hubs = useHubs();
  const inProgress = booking.status === "CONVERTED";
  return (
    <section className="guest-highlight" aria-labelledby="destaque-titulo">
      <p className="eyebrow">{inProgress ? "Em curso" : "Reserva ativa"}</p>
      <h2 id="destaque-titulo">
        {booking.vehicleCode} · {hubName(booking.hubId, hubs)}
      </h2>
      <p>
        {formatDayMonth(booking.startsAt)}, das {formatTime(booking.startsAt)} às {formatTime(booking.endsAt)}
      </p>
      <div className="actions">
        <Link to={`/reservas/${booking.id}`} className="button">
          {inProgress ? "Ver reserva" : "Abrir reserva"}
        </Link>
      </div>
    </section>
  );
}

export function GuestHome({ name }: { name: string }) {
  const hubs = useHubs();
  const navigate = useNavigate();
  const [hub, setHub] = useState("");
  const [state, setState] = useState<BookingsState>({ kind: "loading" });
  const selectedHub = hubs.some((option) => option.code === hub) ? hub : hubs[0].code;

  useEffect(() => {
    let active = true;
    listMyBookings()
      .then(
        (bookings) =>
          active && setState(Array.isArray(bookings) ? { kind: "loaded", bookings } : { kind: "failed" }),
      )
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void navigate(`/hubs/${selectedHub}/bicicletas`);
  }

  const current =
    state.kind === "loaded"
      ? state.bookings.find((booking) => booking.status === "CONVERTED" || booking.status === "RESERVED")
      : undefined;

  return (
    <div className="guest-home">
      <div className="guest-head">
        <p className="eyebrow">MarAzul · Ilha de Santa Clara</p>
        <h1 className="headline-m">Olá, {name}</h1>
        <p className="lead">Escolha onde está e veja as bicicletas com carga para o seu passeio.</p>
      </div>
      <div className="guest-grid">
        <form className="guest-search" onSubmit={handleSearch} aria-labelledby="procurar-titulo">
          <h2 id="procurar-titulo">Procurar bicicletas</h2>
          <div className="field">
            <label htmlFor="hub">Onde está?</label>
            <select id="hub" value={selectedHub} onChange={(event) => setHub(event.target.value)}>
              {hubs.map((option) => (
                <option key={option.code} value={option.code}>
                  {option.name}
                </option>
              ))}
            </select>
          </div>
          <button type="submit">Ver bicicletas</button>
        </form>
        {state.kind === "loading" && (
          <p role="status" className="loading">
            A carregar as suas reservas…
          </p>
        )}
        {state.kind === "failed" && (
          <p role="alert" className="form-error notice">
            Não foi possível carregar as suas reservas.
          </p>
        )}
        {current !== undefined && <BookingHighlight booking={current} />}
        {state.kind === "loaded" && current === undefined && (
          <section className="guest-highlight guest-highlight-empty" aria-labelledby="sem-reserva">
            <h2 id="sem-reserva">Sem reservas ativas</h2>
            <p>Quando reservar uma bicicleta, a reserva aparece aqui.</p>
          </section>
        )}
      </div>
      <ul className="guest-links" aria-label="Atalhos">
        <li>
          <Link to="/reservas">As minhas reservas</Link>
          <span>Reservas ativas e futuras</span>
        </li>
        <li>
          <Link to="/historico">O meu histórico</Link>
          <span>Viagens, encargos e recibos</span>
        </li>
        <li>
          <Link to="/#como-funciona">Como funciona</Link>
          <span>Do código ao regresso</span>
        </li>
      </ul>
      <MyStaySection />
    </div>
  );
}
