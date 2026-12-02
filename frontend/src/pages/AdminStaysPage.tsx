import { type ChangeEvent, type FormEvent, useState } from "react";
import { ApiError, type ApiValidationError } from "../api/client";
import { type ImportResult, importStays } from "../api/stays";
import "./AdminStaysPage.css";

export function formatImportError(error: ApiValidationError): string {
  const parts: string[] = [];
  if (error.index !== null && error.index !== undefined) {
    parts.push(`Estadia n.º ${error.index + 1}`);
  }
  if (error.externalRef) {
    parts.push(error.externalRef);
  }
  const location = parts.join(" · ");
  const detail = error.field ? `${error.field}: ${error.message}` : error.message;
  return location === "" ? detail : `${location} · ${detail}`;
}

type PageState =
  | { kind: "idle" }
  | { kind: "loading" }
  | { kind: "success"; result: ImportResult }
  | { kind: "failed"; message: string; errors: ApiValidationError[] };

function failure(message: string, errors: ApiValidationError[] = []): PageState {
  return { kind: "failed", message, errors };
}

export function importFailure(error: unknown): PageState {
  if (error instanceof ApiError) {
    if (error.status === 401) {
      return failure("Entre como administrador para importar estadias.");
    }
    if (error.status === 403) {
      return failure("Precisa do papel de administrador para importar estadias.");
    }
    if (error.status === 400 || error.status === 422) {
      return failure(
        error.status === 400 ? "Pedido inválido." : "Importação recusada. Nada foi gravado.",
        error.problem.errors ?? [],
      );
    }
    if (error.status === 409) {
      return failure("Conflito com outra importação. Tente novamente.");
    }
  }
  return failure("Não foi possível importar. Tente novamente dentro de momentos.");
}

export function AdminStaysPage() {
  const [file, setFile] = useState<File | null>(null);
  const [state, setState] = useState<PageState>({ kind: "idle" });
  const [copyMessage, setCopyMessage] = useState("");

  function handleFile(event: ChangeEvent<HTMLInputElement>) {
    setFile(event.target.files?.[0] ?? null);
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setCopyMessage("");
    if (file === null) {
      setState(failure("Escolha um ficheiro JSON."));
      return;
    }
    const text = await file.text();
    try {
      JSON.parse(text);
    } catch {
      setState(failure("O ficheiro não é um JSON válido."));
      return;
    }
    setState({ kind: "loading" });
    try {
      const result = await importStays(text);
      setState({ kind: "success", result });
    } catch (error) {
      setState(importFailure(error));
    }
  }

  async function copy(text: string, what: string) {
    try {
      await navigator.clipboard.writeText(text);
      setCopyMessage(`${what} copiado.`);
    } catch {
      setCopyMessage("Não foi possível copiar. Copie manualmente.");
    }
  }

  const loading = state.kind === "loading";

  return (
    <>
      <h1>Importar estadias</h1>
      <form className="card admin-form" onSubmit={(event) => void handleSubmit(event)}>
        <label htmlFor="admin-file">Ficheiro de estadias (JSON)</label>
        <input id="admin-file" type="file" accept="application/json" onChange={handleFile} />
        <button type="submit" disabled={loading}>
          {loading ? "A importar…" : "Importar"}
        </button>
      </form>

      <div role="status" aria-live="polite">
        {state.kind === "success" && (
          <p className="admin-success">
            {state.result.created} estadias criadas, {state.result.updated} atualizadas,{" "}
            {state.result.occupantsRemoved} ocupantes removidos
          </p>
        )}
        {copyMessage !== "" && <p>{copyMessage}</p>}
      </div>

      <div role="alert" aria-live="assertive">
        {state.kind === "failed" && (
          <>
            <p className="admin-error">{state.message}</p>
            {state.errors.length > 0 && (
              <ul className="admin-error-list">
                {state.errors.map((error, position) => (
                  <li key={position}>{formatImportError(error)}</li>
                ))}
              </ul>
            )}
          </>
        )}
      </div>

      {state.kind === "success" && state.result.codes.length > 0 && (
        <section className="card admin-codes" aria-labelledby="codigos-titulo">
          <h2 id="codigos-titulo">Códigos gerados</h2>
          <p className="admin-warning">Guarde estes códigos agora: não voltam a aparecer.</p>
          <div className="admin-actions">
            <button
              type="button"
              onClick={() =>
                void copy(
                  state.result.codes.map((c) => `${c.externalRef}\t${c.name}\t${c.code}`).join("\n"),
                  "Todos os códigos",
                )
              }
            >
              Copiar todos
            </button>
            <button type="button" onClick={() => window.print()}>
              Imprimir
            </button>
          </div>
          <table>
            <thead>
              <tr>
                <th scope="col">Estadia</th>
                <th scope="col">Ocupante</th>
                <th scope="col">Código</th>
                <th scope="col" className="admin-no-print">
                  <span className="visually-hidden">Ações</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {state.result.codes.map((c) => (
                <tr key={`${c.externalRef}/${c.ref}`}>
                  <td>{c.externalRef}</td>
                  <td>{c.name}</td>
                  <td className="admin-code">{c.code}</td>
                  <td className="admin-no-print">
                    <button
                      type="button"
                      className="admin-secondary"
                      aria-label={`Copiar código de ${c.name}`}
                      onClick={() => void copy(c.code, "Código")}
                    >
                      Copiar
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}
    </>
  );
}
