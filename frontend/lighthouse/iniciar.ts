import { ROTAS } from "./rotas.ts";
import { criarServidor } from "./servidor.ts";

const PORTA = 4180;

criarServidor({ dist: "dist", rotas: ROTAS }).listen(PORTA, "127.0.0.1", () => {
  console.log(`Lighthouse: servidor em http://127.0.0.1:${PORTA}`);
});
