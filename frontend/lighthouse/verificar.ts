import { existsSync, readFileSync } from "node:fs";

const SEM_RESPOSTA = ".lighthouseci/sem-resposta.txt";

/** Falha se o servidor simulado recebeu pedidos à API sem resposta em `dados.ts`. */
export function verificarSemResposta(conteudo: string): { ok: boolean; mensagem: string } {
  const linhas = [
    ...new Set(
      conteudo
        .split("\n")
        .map((linha) => linha.trim())
        .filter((linha) => linha !== ""),
    ),
  ];
  if (linhas.length === 0) {
    return { ok: true, mensagem: "Lighthouse: todas as respostas da API estavam simuladas." };
  }
  return {
    ok: false,
    mensagem: `${linhas.join("\n")}\nAcrescente estas respostas em frontend/lighthouse/dados.ts.`,
  };
}

if (import.meta.main) {
  const { ok, mensagem } = verificarSemResposta(
    existsSync(SEM_RESPOSTA) ? readFileSync(SEM_RESPOSTA, "utf-8") : "",
  );
  console.log(mensagem);
  if (!ok) process.exitCode = 1;
}
