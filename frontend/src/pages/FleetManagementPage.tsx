import { useEffect, useRef, useState, type FormEvent } from "react";
import { Link } from "react-router";
import { ApiError } from "../api/client";
import { type FleetVehicle, listFleet, STATUS_NAMES } from "../api/fleet";
import { activateVehicle, deactivateVehicle, registerVehicle, retireVehicle } from "../api/fleetAdmin";
import { typeLabel } from "../api/vehicles";
import { hubName, useHubs } from "../data/hubs";
import "./FleetPage.css";

const CODE_FORMAT = /^B-\d{2,3}$/;
const TYPES = ["E_BIKE", "CARGO"];
const REGISTER = "novo";
const FORMAT_MESSAGE = "Use o formato B-12 ou B-123.";
const GENERIC_MESSAGE = "Não foi possível concluir a operação.";

type View = "loading" | "loaded" | "denied" | "failed";
type Message = { ok: boolean; text: string } | null;

function failureText(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 404) {
      return "Esta bicicleta já não existe.";
    }
    if (error.status === 400) {
      return FORMAT_MESSAGE;
    }
    if ((error.status === 409 || error.status === 422) && error.problem.detail) {
      return error.problem.detail;
    }
  }
  return GENERIC_MESSAGE;
}

export function FleetManagementPage() {
  const network = useHubs();
  const [view, setView] = useState<View>("loading");
  const [vehicles, setVehicles] = useState<FleetVehicle[]>([]);
  const [attempt, setAttempt] = useState(0);
  const [message, setMessage] = useState<Message>(null);
  const [busy, setBusy] = useState<string | null>(null);
  const [confirming, setConfirming] = useState<FleetVehicle | null>(null);
  const [code, setCode] = useState("");
  const [type, setType] = useState(TYPES[0]);
  const [hub, setHub] = useState("");
  const messageRef = useRef<HTMLParagraphElement>(null);
  const confirmRef = useRef<HTMLDivElement>(null);
  const cancelRef = useRef<HTMLButtonElement>(null);
  const refocusId = useRef<string | null>(null);

  useEffect(() => {
    if (confirming) {
      confirmRef.current?.scrollIntoView?.({ block: "nearest" });
      cancelRef.current?.focus();
    }
  }, [confirming]);

  useEffect(() => {
    if (message && view === "loaded") messageRef.current?.scrollIntoView?.({ block: "nearest" });
  }, [message, view]);

  useEffect(() => {
    const id = refocusId.current;
    if (id === null || busy !== null || view !== "loaded") return;
    refocusId.current = null;
    const retired = vehicles.some((vehicle) => vehicle.id === id && vehicle.status === "RETIRED");
    const button = retired ? null : document.getElementById(`abater-${id}`);
    (button ?? messageRef.current)?.focus();
  }, [confirming, busy, view, vehicles]);

  useEffect(() => {
    let active = true;
    listFleet()
      .then((list) => {
        if (active) {
          setVehicles(list);
          setView("loaded");
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setView(error instanceof ApiError && error.status === 403 ? "denied" : "failed");
        }
      });
    return () => {
      active = false;
    };
  }, [attempt]);

  function cancelRetire() {
    refocusId.current = confirming?.id ?? null;
    setConfirming(null);
  }

  function confirmRetire(vehicle: FleetVehicle) {
    refocusId.current = vehicle.id;
    void run(
      vehicle.id,
      () => retireVehicle(vehicle.id),
      () => `${vehicle.code} abatida.`,
    );
  }

  function retry() {
    setView("loading");
    setAttempt((current) => current + 1);
  }

  async function run(
    key: string,
    call: () => Promise<FleetVehicle>,
    success: (saved: FleetVehicle) => string,
  ) {
    setBusy(key);
    setMessage(null);
    setConfirming(null);
    try {
      const saved = await call();
      setVehicles((list) => [...list.filter((vehicle) => vehicle.id !== saved.id), saved]);
      setMessage({ ok: true, text: success(saved) });
      return true;
    } catch (error) {
      if (error instanceof ApiError && error.status === 403) {
        setView("denied");
      } else {
        setMessage({ ok: false, text: failureText(error) });
        if (error instanceof ApiError && error.status === 404) {
          retry();
        }
      }
      return false;
    } finally {
      setBusy(null);
    }
  }

  async function register(event: FormEvent) {
    event.preventDefault();
    if (!CODE_FORMAT.test(code)) {
      setMessage({ ok: false, text: FORMAT_MESSAGE });
      return;
    }
    const baseHubCode = hub || network[0].code;
    const saved = await run(
      REGISTER,
      () => registerVehicle({ code, type, baseHubCode }),
      (vehicle) => `${vehicle.code} registada. Está Inativa; ative-a para a pôr em serviço.`,
    );
    if (saved) {
      setCode("");
    }
  }

  if (view === "denied") {
    return (
      <div className="denied">
        <h1 className="page-title">Sem acesso</h1>
        <p role="alert" className="lead">
          O seu perfil não tem acesso à gestão da frota.
        </p>
        <div className="actions">
          <Link to="/painel" className="button">
            Voltar ao painel
          </Link>
        </div>
      </div>
    );
  }

  const sorted = [...vehicles].sort((a, b) => a.code.localeCompare(b.code, "pt-PT", { numeric: true }));

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Frota</p>
        <h1 className="page-title">Gestão da frota</h1>
        <p className="lead">Registe bicicletas e ative, desative ou abata cada uma.</p>
      </div>
      <p
        ref={messageRef}
        role="status"
        tabIndex={-1}
        className={`notice fleet-message ${message?.ok === false ? "form-error" : "form-ok"}`}
      >
        {message?.text}
      </p>
      {view === "loading" && (
        <p role="status" className="loading">
          A carregar a frota…
        </p>
      )}
      {view === "failed" && (
        <div className="notice fleet-error">
          <p role="alert" className="form-error">
            Não foi possível carregar a frota.
          </p>
          <button type="button" className="button button-small" onClick={retry}>
            Tentar de novo
          </button>
        </div>
      )}
      {view === "loaded" && (
        <>
          <section className="panel panel-spaced" aria-labelledby="registar-titulo">
            <h2 id="registar-titulo">Registar bicicleta</h2>
            <form className="fleet-filters" onSubmit={register} noValidate>
              <div className="field">
                <label htmlFor="registo-codigo">Código</label>
                <input
                  id="registo-codigo"
                  value={code}
                  placeholder="B-12"
                  onChange={(event) => setCode(event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="registo-tipo">Tipo</label>
                <select id="registo-tipo" value={type} onChange={(event) => setType(event.target.value)}>
                  {TYPES.map((option) => (
                    <option key={option} value={option}>
                      {typeLabel(option)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="registo-hub">Hub</label>
                <select
                  id="registo-hub"
                  value={hub || network[0].code}
                  onChange={(event) => setHub(event.target.value)}
                >
                  {network.map((option) => (
                    <option key={option.code} value={option.code}>
                      {option.name}
                    </option>
                  ))}
                </select>
              </div>
              <div className="fleet-clear">
                <button type="submit" className="button" disabled={busy === REGISTER}>
                  Registar bicicleta
                </button>
              </div>
            </form>
          </section>
          <section className="panel" aria-labelledby="tabela-gestao">
            <h2 id="tabela-gestao">Bicicletas da frota</h2>
            {sorted.length === 0 ? (
              <p className="hint">Ainda não há bicicletas registadas na frota.</p>
            ) : (
              <div className="table-wrap">
                <table className="fleet-table" aria-label="Bicicletas da frota (gestão)">
                  <thead>
                    <tr>
                      <th scope="col">Código</th>
                      <th scope="col">Tipo</th>
                      <th scope="col">Hub</th>
                      <th scope="col">Estado</th>
                      <th scope="col">Ações</th>
                    </tr>
                  </thead>
                  <tbody>
                    {sorted.map((vehicle) => (
                      <tr key={vehicle.id}>
                        <th scope="row">{vehicle.code}</th>
                        <td>{typeLabel(vehicle.type)}</td>
                        <td>{hubName(vehicle.baseHubCode, network)}</td>
                        <td>
                          <span className={vehicle.status === "AVAILABLE" ? "badge" : "badge badge-muted"}>
                            {STATUS_NAMES[vehicle.status]}
                          </span>
                        </td>
                        <td>
                          <div className="actions">
                            <button
                              type="button"
                              className="button button-small"
                              disabled={busy !== null}
                              onClick={() =>
                                run(
                                  vehicle.id,
                                  () => activateVehicle(vehicle.id),
                                  () => `${vehicle.code} ativada.`,
                                )
                              }
                            >
                              Ativar {vehicle.code}
                            </button>
                            <button
                              type="button"
                              className="button button-small button-secondary"
                              disabled={busy !== null}
                              onClick={() =>
                                run(
                                  vehicle.id,
                                  () => deactivateVehicle(vehicle.id),
                                  () => `${vehicle.code} desativada.`,
                                )
                              }
                            >
                              Desativar {vehicle.code}
                            </button>
                            <button
                              type="button"
                              id={`abater-${vehicle.id}`}
                              className="button button-small button-quiet"
                              disabled={busy !== null}
                              onClick={() => setConfirming(vehicle)}
                            >
                              Abater {vehicle.code}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            {confirming !== null && (
              <div
                ref={confirmRef}
                role="alertdialog"
                aria-label={`Abater ${confirming.code}?`}
                className="notice fleet-error"
                onKeyDown={(event) => {
                  if (event.key === "Escape") cancelRetire();
                }}
              >
                <p>Abater {confirming.code}? Esta ação não pode ser desfeita.</p>
                <div className="actions">
                  <button
                    type="button"
                    className="button button-small"
                    onClick={() => confirmRetire(confirming)}
                  >
                    Confirmar abate
                  </button>
                  <button
                    ref={cancelRef}
                    type="button"
                    className="button button-small button-quiet"
                    onClick={cancelRetire}
                  >
                    Cancelar
                  </button>
                </div>
              </div>
            )}
          </section>
        </>
      )}
    </>
  );
}
