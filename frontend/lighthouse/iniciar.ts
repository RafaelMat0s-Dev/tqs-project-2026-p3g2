import { ROTAS } from "./rotas.ts";
import { criarServidor } from "./servidor.ts";

const porta = Number(process.env.LH_PORT ?? 4180);

criarServidor({ dist: "dist", rotas: ROTAS }).listen(porta, () => {
  console.log(`Lighthouse: servidor em http://localhost:${porta}`);
});
