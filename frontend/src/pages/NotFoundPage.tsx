import { Link } from "react-router";

export function NotFoundPage() {
  return (
    <div className="denied">
      <h1 className="page-title">Página não encontrada</h1>
      <p className="lead">O endereço pode estar errado ou a página pode ter mudado de sítio.</p>
      <div className="actions">
        <Link to="/" className="button">
          Voltar ao início
        </Link>
      </div>
    </div>
  );
}
