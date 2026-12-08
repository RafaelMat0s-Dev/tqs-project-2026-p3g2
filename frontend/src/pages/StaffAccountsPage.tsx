import { type FormEvent, useEffect, useState } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import {
  createStaff,
  deactivateStaff,
  listStaff,
  ROLE_LABELS,
  type StaffAccount,
  type StaffRole,
  STAFF_ROLES,
} from "../api/staff";

export function createErrorMessage(error: unknown): string {
  if (error instanceof ApiError && error.status === 409) {
    return "Já existe uma conta com esse email.";
  }
  if (error instanceof ApiError && error.status === 400) {
    return error.problem.detail ?? "Os dados da conta não são válidos.";
  }
  return "Não foi possível criar a conta. Tente novamente dentro de momentos.";
}

const EMPTY_FORM = { displayName: "", email: "", password: "", role: "TECHNICIAN" as StaffRole };

export function StaffAccountsPage({ account }: { account: StaffAccount }) {
  const [accounts, setAccounts] = useState<StaffAccount[]>();
  const [loadFailed, setLoadFailed] = useState(false);
  const [form, setForm] = useState(EMPTY_FORM);
  const [message, setMessage] = useState<{ kind: "ok" | "error"; text: string }>();

  useEffect(() => {
    let active = true;
    listStaff()
      .then((list) => active && setAccounts(list))
      .catch(() => active && setLoadFailed(true));
    return () => {
      active = false;
    };
  }, []);

  async function handleCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    try {
      const created = await createStaff(form);
      setAccounts((current) => [...(current ?? []), created].sort((a, b) => a.email.localeCompare(b.email)));
      setForm(EMPTY_FORM);
      setMessage({ kind: "ok", text: `Conta de ${created.displayName} criada.` });
    } catch (error) {
      setMessage({ kind: "error", text: createErrorMessage(error) });
    }
  }

  async function handleDeactivate(target: StaffAccount) {
    try {
      const updated = await deactivateStaff(target.id);
      setAccounts((current) => current?.map((item) => (item.id === updated.id ? updated : item)));
      setMessage({ kind: "ok", text: `Conta de ${updated.displayName} desativada.` });
    } catch {
      setMessage({ kind: "error", text: `Não foi possível desativar a conta de ${target.displayName}.` });
    }
  }

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Administração</p>
        <h1 className="page-title">Contas de staff</h1>
        <p className="lead">Cada pessoa entra com o seu email e vê só o que o papel permite.</p>
      </div>
      {message && (
        <p
          role={message.kind === "ok" ? "status" : "alert"}
          className={`notice ${message.kind === "ok" ? "form-ok" : "form-error"}`}
        >
          {message.text}
        </p>
      )}
      <form className="panel" aria-labelledby="nova-conta" onSubmit={(event) => void handleCreate(event)}>
        <h2 id="nova-conta">Nova conta</h2>
        <div className="form-grid">
          <div className="field">
            <label htmlFor="nome">Nome</label>
            <input
              id="nome"
              required
              value={form.displayName}
              onChange={(event) => setForm({ ...form, displayName: event.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="novo-email">Email</label>
            <input
              id="novo-email"
              type="email"
              required
              autoComplete="off"
              value={form.email}
              onChange={(event) => setForm({ ...form, email: event.target.value })}
            />
          </div>
          <div className="field">
            <label htmlFor="papel">Papel</label>
            <select
              id="papel"
              value={form.role}
              onChange={(event) => setForm({ ...form, role: event.target.value as StaffRole })}
            >
              {STAFF_ROLES.map((role) => (
                <option key={role} value={role}>
                  {ROLE_LABELS[role]}
                </option>
              ))}
            </select>
          </div>
          <div className="field">
            <label htmlFor="nova-palavra-passe">Palavra-passe inicial</label>
            <input
              id="nova-palavra-passe"
              type="password"
              required
              minLength={12}
              autoComplete="new-password"
              aria-describedby="regra-palavra-passe"
              value={form.password}
              onChange={(event) => setForm({ ...form, password: event.target.value })}
            />
            <p id="regra-palavra-passe" className="hint">
              Pelo menos 12 caracteres.
            </p>
          </div>
          <div className="form-actions">
            <button type="submit">Criar conta</button>
          </div>
        </div>
      </form>
      <section className="panel" aria-labelledby="contas-titulo">
        <h2 id="contas-titulo">Contas existentes</h2>
        {loadFailed && (
          <p role="alert" className="form-error">
            Não foi possível carregar as contas.
          </p>
        )}
        {accounts === undefined && !loadFailed && (
          <p role="status" className="loading">
            A carregar as contas…
          </p>
        )}
        {accounts && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Nome</th>
                  <th scope="col">Email</th>
                  <th scope="col">Papel</th>
                  <th scope="col">Estado</th>
                  <th scope="col">
                    <span className="visually-hidden">Ações</span>
                  </th>
                </tr>
              </thead>
              <tbody>
                {accounts.map((item) => (
                  <tr key={item.id}>
                    <td>{item.displayName}</td>
                    <td>{item.email}</td>
                    <td>{ROLE_LABELS[item.role]}</td>
                    <td>
                      <span className={item.active ? "badge" : "badge badge-off"}>
                        {item.active ? "Ativa" : "Desativada"}
                      </span>
                    </td>
                    <td>
                      {item.active && item.id !== account.id && (
                        <button
                          type="button"
                          className="button-small button-secondary"
                          onClick={() => void handleDeactivate(item)}
                          aria-label={`Desativar a conta de ${item.displayName}`}
                        >
                          Desativar
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>
    </>
  );
}
