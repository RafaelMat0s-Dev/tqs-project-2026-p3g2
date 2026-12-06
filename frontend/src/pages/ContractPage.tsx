import { useEffect, useState } from "react";
import { Link } from "react-router";
import { type Contract, formatCents, getContract } from "../api/contract";

const dateFormat = new Intl.DateTimeFormat("pt-PT", { dateStyle: "long", timeZone: "Europe/Lisbon" });

type ContractState = { kind: "loading" } | { kind: "loaded"; contract: Contract } | { kind: "failed" };

export function ContractPage() {
  const [state, setState] = useState<ContractState>({ kind: "loading" });

  useEffect(() => {
    let active = true;
    getContract()
      .then((contract) => active && setState({ kind: "loaded", contract }))
      .catch(() => active && setState({ kind: "failed" }));
    return () => {
      active = false;
    };
  }, []);

  return (
    <>
      <Link to="/painel" className="back">
        Voltar ao painel
      </Link>
      <div className="page-head">
        <p className="eyebrow">Contrato</p>
        <h1 className="page-title">Contrato em vigor</h1>
      </div>
      {state.kind === "loading" && (
        <p role="status" className="loading">
          A carregar o contrato…
        </p>
      )}
      {state.kind === "failed" && (
        <p role="alert" className="form-error">
          Não foi possível carregar o contrato.
        </p>
      )}
      {state.kind === "loaded" && <ContractDetails contract={state.contract} />}
    </>
  );
}

function ContractDetails({ contract }: { contract: Contract }) {
  const since = new Date(contract.effectiveFrom);
  const groups = [
    {
      title: "Tarifário",
      rows: [
        ["Desbloqueio", formatCents(contract.unlockFeeCents)],
        ["Preço por minuto", formatCents(contract.perMinuteCents)],
        ["Caução", formatCents(contract.depositCents)],
      ],
    },
    {
      title: "Sobretaxa",
      rows: [
        ["Por minuto", formatCents(contract.surchargePerMinuteCents)],
        ["Tolerância", `${contract.surchargeToleranceMinutes} min`],
        ["Limite", formatCents(contract.surchargeCapCents)],
      ],
    },
    {
      title: "Prazos de reparação",
      rows: [
        ["Crítico", `${contract.slaCriticalHours} h de operação`],
        ["Alto", `${contract.slaHighHours} h de operação`],
        ["Normal", `${contract.slaNormalHours} h de operação`],
      ],
    },
    {
      title: "Regras de uso",
      rows: [
        ["Bateria mínima para reservar", `${contract.minimumBatteryPercentage} %`],
        ["Janela de levantamento", `${contract.pickupWindowMinutes} min`],
      ],
    },
  ];
  return (
    <>
      <p className="lead contract-version">
        Versão {contract.version}
        {since.getUTCFullYear() > 1970 && <>, em vigor desde {dateFormat.format(since)}</>}.
      </p>
      <div className="facts-groups">
        {groups.map((group, index) => (
          <section key={group.title} className="panel" aria-labelledby={`grupo-${index}`}>
            <h2 id={`grupo-${index}`}>{group.title}</h2>
            <dl className="facts">
              {group.rows.map(([label, value]) => (
                <div key={label}>
                  <dt>{label}</dt>
                  <dd>{value}</dd>
                </div>
              ))}
            </dl>
          </section>
        ))}
      </div>
    </>
  );
}
