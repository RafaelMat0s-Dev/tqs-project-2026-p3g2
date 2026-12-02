import { type FormEvent, useState } from "react";
import { Navigate, useLocation, useNavigate } from "react-router";
import { ApiError } from "../api/client";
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
    <>
      <p className="eyebrow">Equipa MarAzul</p>
      <h1>Entrar</h1>
      <form className="card stack narrow" onSubmit={(event) => void handleSubmit(event)}>
        <label htmlFor="email">Email profissional</label>
        <input
          id="email"
          type="email"
          autoComplete="username"
          required
          value={email}
          onChange={(event) => setEmail(event.target.value)}
        />
        <label htmlFor="password">Palavra-passe</label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          required
          value={password}
          onChange={(event) => setPassword(event.target.value)}
        />
        <button type="submit" disabled={submitting}>
          {submitting ? "A entrar…" : "Entrar"}
        </button>
        {error && (
          <p role="alert" className="form-error">
            {error}
          </p>
        )}
        <p className="hint">Os hóspedes entram com o código do check-in (em breve).</p>
      </form>
    </>
  );
}
