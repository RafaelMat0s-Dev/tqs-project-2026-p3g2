import { appendFileSync, mkdirSync, writeFileSync } from "node:fs";
import { ROTAS } from "./rotas.ts";
import { criarServidor } from "./servidor.ts";

const PORTA = 4180;
const SEM_RESPOSTA = ".lighthouseci/sem-resposta.txt";

// O lhci deixa de ler a saída do servidor depois do arranque, por isso as respostas em falta
// vão para um ficheiro, que o passo seguinte (verificar.ts) lê.
mkdirSync(".lighthouseci", { recursive: true });
writeFileSync(SEM_RESPOSTA, "");

criarServidor({
  dist: "dist",
  rotas: ROTAS,
  semResposta: (linha) => appendFileSync(SEM_RESPOSTA, `${linha}\n`),
}).listen(PORTA, "127.0.0.1", () => {
  console.log(`Lighthouse: servidor em http://127.0.0.1:${PORTA}`);
});
