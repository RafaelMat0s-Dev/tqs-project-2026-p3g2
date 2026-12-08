import { Link } from "react-router";
import { SECTIONS } from "./GlobalNav";

export function Footer() {
  return (
    <footer className="footer">
      <div className="footer-inner">
        <div className="footer-cols">
          <section aria-labelledby="rodape-servico">
            <h2 id="rodape-servico">O serviço</h2>
            <ul>
              {SECTIONS.map((section) => (
                <li key={section.hash}>
                  <Link to={`/#${section.hash}`}>{section.label}</Link>
                </li>
              ))}
            </ul>
          </section>
          <section aria-labelledby="rodape-area">
            <h2 id="rodape-area">Área reservada</h2>
            <ul>
              <li>
                <Link to="/#areas">Hóspedes</Link>
              </li>
              <li>
                <Link to="/entrar">Equipa e hotel</Link>
              </li>
            </ul>
          </section>
        </div>
        <p>
          MarAzul Mobility, bicicletas elétricas partilhadas para os hóspedes do Grupo Costa Alvina, na Ilha
          de Santa Clara.
        </p>
        <p>
          Projeto académico de Teste e Qualidade de Software, Universidade de Aveiro. Hotéis, pessoas e dados
          são fictícios.
        </p>
      </div>
    </footer>
  );
}
