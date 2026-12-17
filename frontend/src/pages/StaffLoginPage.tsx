import { type FormEvent, useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router";
import { ApiError } from "../api/client";
import { BrandMark } from "../components/Art";
import { useStaffSession } from "../session/StaffSession";

export function loginErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 401) {
    return "Email ou palavra-passe errados, ou a conta está desativada.";
  }
  if (error instanceof ApiError && error.status === 400) {
    return "Indique um email válido e a palavra-passe.";
  }
  return "Não foi possível entrar. Tente novamente dentro de momentos.";
}

export function StaffLoginPage() {
  const { session, login } = useStaffSession();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? "/painel";
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);

  if (session.status === "signed-in" && !submitting) {
    return <Navigate to="/painel" replace />;
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError(undefined);
    try {
      await login(email, password);
      void navigate(from, { replace: true });
    } catch (failure) {
      setError(loginErrorMessage(failure));
      setSubmitting(false);
    }
  }

  return (
    <div className="signin">
      <div className="signin-card">
        <BrandMark />
        <h1 className="page-title">Entrar</h1>
        <p className="lead">
          Área da equipa MarAzul e do Grupo Costa Alvina. Entre com o email profissional.
        </p>
        <form className="stack" onSubmit={(event) => void handleSubmit(event)}>
          <div className="field">
            <label htmlFor="email">Email profissional</label>
            <input
              id="email"
              type="email"
              autoComplete="username"
              required
              value={email}
              onChange={(event) => setEmail(event.target.value)}
            />
          </div>
          <div className="field">
            <label htmlFor="password">Palavra-passe</label>
            <input
              id="password"
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
          </div>
          {error && (
            <p role="alert" className="form-error">
              {error}
            </p>
          )}
          <button type="submit" disabled={submitting}>
            {submitting ? "A entrar…" : "Entrar"}
          </button>
        </form>
        <p className="signin-alt">
          É hóspede? <Link to="/login">Entre com o código do check-in</Link>.{" "}
          <Link to="/#hubs">Ver bicicletas</Link>
        </p>
      </div>
    </div>
  );
}
