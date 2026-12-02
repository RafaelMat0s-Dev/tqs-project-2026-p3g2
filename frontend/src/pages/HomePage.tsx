import { type FormEvent, useEffect, useState } from "react";
import { Link, useNavigate } from "react-router";
import { apiFetch } from "../api/client";
import { HUBS } from "../data/hubs";
import { MyStaySection } from "../components/MyStaySection";

type ApiState = "a verificar" | "disponível" | "indisponível";

export function HomePage() {
  const [apiState, setApiState] = useState<ApiState>("a verificar");
  const [hub, setHub] = useState(HUBS[0].code);
  const navigate = useNavigate();

  useEffect(() => {
    let active = true;
    apiFetch<{ status: string }>("/actuator/health")
      .then((health) => active && setApiState(health.status === "UP" ? "disponível" : "indisponível"))
      .catch(() => active && setApiState("indisponível"));
    return () => {
      active = false;
    };
  }, []);

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void navigate(`/hubs/${hub}/bicicletas`);
  }

  return (
    <>
      <p className="eyebrow">MarAzul Mobility</p>
      <h1>Bicicletas elétricas que chegam ao seu destino.</h1>
      <p className="lead">
        O MarAzul só propõe bicicletas com carga para chegar ao destino e, se o destino não tiver hub, também
        para voltar.
      </p>
      <div className="tiles">
        <section className="card tile" aria-labelledby="hospede-titulo">
          <h2 id="hospede-titulo">Sou hóspede</h2>
          <p>Escolha o hub onde está e veja as bicicletas que pode reservar agora.</p>
          <form className="stack" onSubmit={handleSearch}>
            <label htmlFor="hub">Onde está?</label>
            <select id="hub" value={hub} onChange={(event) => setHub(event.target.value)}>
              {HUBS.map((option) => (
                <option key={option.code} value={option.code}>
                  {option.name}
                </option>
              ))}
            </select>
            <button type="submit">Ver bicicletas</button>
          </form>
        </section>
        <section className="card tile" aria-labelledby="equipa-titulo">
          <h2 id="equipa-titulo">Sou da equipa</h2>
          <p>Operadores, técnicos, gestoras do cliente e administradores entram com o email profissional.</p>
          <Link to="/entrar" className="button-link">
            Entrar como staff
          </Link>
        </section>
      </div>
      <section className="card status-card" aria-labelledby="estado-titulo">
        <h2 id="estado-titulo">Estado do serviço</h2>
        <p role="status">API {apiState}</p>
      </section>
      <MyStaySection />
    </>
  );
}
