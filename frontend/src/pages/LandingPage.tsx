import { type FormEvent, useEffect, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { apiFetch } from "../api/client";
import { HeroBike, RoleIcon } from "../components/Art";
import { readSession } from "../auth/session";
import { MyStaySection } from "../components/MyStaySection";
import { GuestHome } from "./GuestHome";
import { HUBS, useHubs } from "../data/hubs";
import { useStaffSession } from "../session/StaffSession";

type ApiState = "a verificar" | "operacional" | "indisponível";

const STEPS = [
  {
    title: "Entre com o seu código",
    text: "Recebe um código pessoal no check-in. Não há aplicação para instalar nem conta para criar.",
  },
  {
    title: "Escolha o destino",
    text: "A praia, o miradouro ou outro hotel. Só aparecem as bicicletas com carga para lá chegar.",
  },
  {
    title: "Reserve e desbloqueie",
    text: "A bicicleta fica guardada para si enquanto vai até ao hub. Desbloqueia-a no próprio telemóvel.",
  },
  {
    title: "Devolva e veja o encargo",
    text: "Deixa a bicicleta num hub com docas livres e vê logo quanto pagou e quanto da caução volta.",
  },
];

const ROLES = [
  {
    icon: "operation" as const,
    title: "Operação",
    text: "O estado, a bateria e o hub de cada bicicleta num só ecrã, com os alertas primeiro.",
  },
  {
    icon: "maintenance" as const,
    title: "Manutenção",
    text: "Os bilhetes de cada técnico ordenados por prazo e fechados no local, no telemóvel.",
  },
  {
    icon: "client" as const,
    title: "Gestão do hotel",
    text: "Indicadores calculados pelo sistema, só com dados agregados, e regras de uso com histórico.",
  },
  {
    icon: "admin" as const,
    title: "Administração",
    text: "Contas do staff com o papel certo, o contrato em vigor e a importação das estadias.",
  },
];

export function LandingPage() {
  const { session } = useStaffSession();
  const [apiState, setApiState] = useState<ApiState>("a verificar");
  const [hub, setHub] = useState(HUBS[0].code);
  const hubs = useHubs();
  const selectedHub = hubs.some((option) => option.code === hub) ? hub : hubs[0].code;
  const navigate = useNavigate();
  const { hash } = useLocation();
  const guest = readSession();

  useEffect(() => {
    let active = true;
    apiFetch<{ status: string }>("/actuator/health")
      .then((health) => active && setApiState(health.status === "UP" ? "operacional" : "indisponível"))
      .catch(() => active && setApiState("indisponível"));
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (hash) {
      document.getElementById(hash.slice(1))?.scrollIntoView?.();
    }
  }, [hash]);

  function handleSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void navigate(`/hubs/${selectedHub}/bicicletas`);
  }

  const signedIn = session.status === "signed-in";

  if (guest !== null && hash === "") {
    return <GuestHome name={guest.name} />;
  }

  return (
    <>
      <section className="hero hero-split" aria-labelledby="hero-titulo">
        <div className="hero-copy">
          <p className="eyebrow">MarAzul · Ilha de Santa Clara</p>
          <h1 id="hero-titulo" className="headline">
            Pedale sem pensar na bateria.
          </h1>
          <p className="lead">
            Bicicletas elétricas partilhadas para os hóspedes do Grupo Costa Alvina. Só lhe mostramos as que
            chegam ao destino e, se lá não houver hub, as que também o trazem de volta.
          </p>
          <form className="hero-search" onSubmit={handleSearch} aria-label="Procurar bicicletas">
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
          <p className="hero-links">
            <Link to="/#como-funciona" className="more">
              Ver como funciona
            </Link>
            <Link to={signedIn ? "/painel" : "/entrar"} className="hero-staff">
              {signedIn ? "Painel da equipa" : "Equipa e hotel"}
            </Link>
          </p>
        </div>
        <HeroBike />
      </section>

      <ul className="facts-band" aria-label="O MarAzul em números">
        <li>
          <strong>3</strong>
          <span>hotéis do Grupo Costa Alvina</span>
        </li>
        <li>
          <strong>0</strong>
          <span>aplicações para instalar</span>
        </li>
        <li>
          <strong>1</strong>
          <span>código pessoal, recebido no check-in</span>
        </li>
      </ul>

      <section id="autonomia" className="section night" aria-labelledby="autonomia-titulo">
        <div className="section-inner">
          <p className="eyebrow">Motor de autonomia</p>
          <h2 id="autonomia-titulo" className="headline-m">
            Só vê as bicicletas que lá chegam. E que voltam.
          </h2>
          <p className="lead">
            Antes de mostrar uma bicicleta, o MarAzul calcula a carga que o percurso consome. Se o destino não
            tiver hub, junta o regresso e uma margem de segurança.
          </p>
          <div className="autonomy">
            <figure className="charge-card" aria-labelledby="carga-legenda">
              <div className="route" aria-hidden="true">
                <span className="route-stop">Hotel Alvina Mar</span>
                <span className="route-line" />
                <span className="route-stop route-stop-end">Miradouro da Costa Norte</span>
              </div>
              <div className="charge-bar" aria-hidden="true">
                <span className="charge-go" />
                <span className="charge-back" />
                <span className="charge-margin" />
                <span className="charge-free" />
              </div>
              <ul className="charge-legend" aria-hidden="true">
                <li>
                  <span className="swatch charge-go" /> Ida
                </li>
                <li>
                  <span className="swatch charge-back" /> Regresso
                </li>
                <li>
                  <span className="swatch charge-margin" /> Margem de segurança
                </li>
              </ul>
              <figcaption id="carga-legenda" className="visually-hidden">
                A carga necessária para o miradouro soma a ida, o regresso e uma margem de segurança.
              </figcaption>
            </figure>
            <ul className="points">
              <li>
                <h3>Nunca a meio da subida</h3>
                <p>Uma bicicleta que não chega ao destino simplesmente não aparece na lista.</p>
              </li>
              <li>
                <h3>Avisos durante a viagem</h3>
                <p>Se o consumo subir e a carga deixar de chegar para o regresso, o ecrã da viagem avisa.</p>
              </li>
              <li>
                <h3>Regresso a horas</h3>
                <p>Nos passeios sem hub, a viagem conta com a hora-limite definida pelo hotel.</p>
              </li>
            </ul>
          </div>
        </div>
      </section>

      <section id="como-funciona" className="section section-soft" aria-labelledby="como-titulo">
        <div className="section-inner centered">
          <p className="eyebrow">Como funciona</p>
          <h2 id="como-titulo" className="headline-m">
            Da receção ao regresso, em quatro passos.
          </h2>
        </div>
        <div className="section-inner">
          <ol className="steps">
            {STEPS.map((step) => (
              <li key={step.title} className="step">
                <h3>{step.title}</h3>
                <p>{step.text}</p>
              </li>
            ))}
          </ol>
        </div>
      </section>

      <section id="hubs" className="section" aria-labelledby="hubs-titulo">
        <div className="section-inner">
          <p className="eyebrow">Hubs</p>
          <h2 id="hubs-titulo" className="headline-m">
            Escolha onde está.
          </h2>
          <p className="lead">Cada hotel tem um hub com docas de carregamento à porta.</p>
          <div className="hubs">
            <ul className="hub-list" aria-label="Hubs do Grupo Costa Alvina">
              {hubs.map((option) => (
                <li key={option.code} className="hub-card">
                  <Link to={`/hubs/${option.code}/bicicletas`}>{option.name}</Link>
                  <span>Ver as bicicletas disponíveis</span>
                </li>
              ))}
            </ul>
          </div>
        </div>
      </section>

      <section className="section section-soft" aria-labelledby="encargo-titulo">
        <div className="section-inner receipt">
          <div>
            <p className="eyebrow">Encargos claros</p>
            <h2 id="encargo-titulo" className="headline-m">
              Paga o que usou. Linha a linha.
            </h2>
            <p className="lead">
              No fim de cada viagem vê o desbloqueio, os minutos e a sobretaxa separados. A caução é libertada
              logo a seguir, sem esperas.
            </p>
          </div>
          <div className="receipt-card">
            <h3>Resumo da viagem</h3>
            <ul className="receipt-lines">
              <li>
                Desbloqueio{" "}
                <span className="tick" aria-hidden="true">
                  ✓
                </span>
              </li>
              <li>
                Tempo de viagem{" "}
                <span className="tick" aria-hidden="true">
                  ✓
                </span>
              </li>
              <li>
                Sobretaxa, se passar do tempo{" "}
                <span className="tick" aria-hidden="true">
                  ✓
                </span>
              </li>
              <li>
                Caução libertada{" "}
                <span className="tick" aria-hidden="true">
                  ✓
                </span>
              </li>
            </ul>
          </div>
        </div>
      </section>

      <section id="para-hoteis" className="section section-warm" aria-labelledby="hoteis-titulo">
        <div className="section-inner">
          <p className="eyebrow">Para hotéis e equipa</p>
          <h2 id="hoteis-titulo" className="headline-m">
            Uma operação que se vê.
          </h2>
          <p className="lead">
            O hotel verifica o serviço com os números do próprio sistema. A equipa sabe primeiro do que o
            hóspede quando uma bicicleta precisa de atenção.
          </p>
          <ul className="roles">
            {ROLES.map((role) => (
              <li key={role.title} className="role-card">
                <RoleIcon kind={role.icon} />
                <h3>{role.title}</h3>
                <p>{role.text}</p>
              </li>
            ))}
          </ul>
        </div>
      </section>

      <section id="areas" className="section night" aria-labelledby="areas-titulo">
        <div className="section-inner">
          <p className="eyebrow">Área reservada</p>
          <h2 id="areas-titulo" className="headline-m">
            Entre na sua área.
          </h2>
          <div className="areas">
            <article className="area-card" aria-labelledby="area-hospedes">
              <h3 id="area-hospedes">Hóspedes</h3>
              <p>
                {guest === null
                  ? "Entre com o código pessoal que recebeu no check-in e veja as bicicletas de cada hub."
                  : `Olá, ${guest.name}. Escolha um hub e veja as bicicletas disponíveis.`}
              </p>
              <div className="actions">
                {guest === null ? (
                  <Link to="/login" className="button button-night">
                    Entrar com o código
                  </Link>
                ) : (
                  <Link to="/#hubs" className="button button-night">
                    Ver bicicletas
                  </Link>
                )}
              </div>
              {guest !== null && <MyStaySection heading="h4" />}
            </article>
            <article className="area-card" aria-labelledby="area-equipa">
              <h3 id="area-equipa">Equipa e hotel</h3>
              <p>
                Operadores, técnicos, gestoras do cliente e administradores entram com o email profissional.
              </p>
              <div className="actions">
                <Link to={signedIn ? "/painel" : "/entrar"} className="button">
                  {signedIn ? "Abrir o painel" : "Entrar na área da equipa"}
                </Link>
              </div>
            </article>
          </div>
          <p className="service-status">
            <span
              className={`dot${apiState === "operacional" ? " dot-up" : ""}${apiState === "indisponível" ? " dot-down" : ""}`}
            />
            Estado do serviço: <span role="status">Serviço {apiState}</span>
          </p>
        </div>
      </section>
    </>
  );
}
