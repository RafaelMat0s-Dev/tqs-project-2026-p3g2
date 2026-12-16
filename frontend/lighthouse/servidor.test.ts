// @vitest-environment node
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { request, type Server } from "node:http";
import type { AddressInfo } from "node:net";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterEach, beforeEach, describe, expect, it } from "vitest";
import type { Rota } from "./rotas.ts";
import { respostaSimulada } from "./dados.ts";
import { criarServidor } from "./servidor.ts";

const INDEX =
  '<!doctype html><html><head><title>t</title></head><body><script type="module" src="/a.js"></script></body></html>';

const SEGREDO = "conteudo-secreto-fora-do-dist";

/** Pedido com o caminho tal como escrito, sem a normalização do fetch. */
function pedirSemNormalizar(base: string, caminho: string): Promise<string> {
  return new Promise((resolver, rejeitar) => {
    request(base, { path: caminho }, (resposta) => {
      let corpo = "";
      resposta.on("data", (parte) => (corpo += parte));
      resposta.on("end", () => resolver(corpo));
    })
      .on("error", rejeitar)
      .end();
  });
}

const ROTAS_TESTE: Rota[] = [
  { padrao: "/painel", url: "/painel", sessao: "COORDINATOR" },
  { padrao: "/reservas", url: "/reservas", sessao: "hospede" },
  { padrao: "/", url: "/", sessao: "nenhuma" },
  { padrao: "/", url: "/?sessao=hospede", sessao: "hospede" },
];

describe("servidor simulado do Lighthouse", () => {
  let pai: string;
  let pasta: string;
  let servidor: Server;
  let base: string;

  beforeEach(async () => {
    pai = mkdtempSync(join(tmpdir(), "lh-pai-"));
    pasta = join(pai, "dist");
    mkdirSync(pasta);
    writeFileSync(join(pai, "segredo.txt"), SEGREDO);
    writeFileSync(join(pasta, "index.html"), INDEX);
    writeFileSync(join(pasta, "a.js"), "export {};");
    servidor = criarServidor({ dist: pasta, rotas: ROTAS_TESTE });
    await new Promise<void>((resolver) => servidor.listen(0, resolver));
    base = `http://localhost:${(servidor.address() as AddressInfo).port}`;
  });

  afterEach(async () => {
    await new Promise<void>((resolver) => servidor.close(() => resolver()));
    rmSync(pai, { recursive: true, force: true });
  });

  it("página de staff: devolve o index.html e o cookie do papel", async () => {
    const r = await fetch(`${base}/painel`);
    expect(r.status).toBe(200);
    expect(r.headers.get("set-cookie")).toContain("lh_papel=COORDINATOR");
    expect(await r.text()).toContain("<title>t</title>");
  });

  it("a sessão do staff vem do cookie", async () => {
    const r = await fetch(`${base}/api/auth/session`, { headers: { cookie: "lh_papel=COORDINATOR" } });
    expect(r.status).toBe(200);
    expect(((await r.json()) as { role: string }).role).toBe("COORDINATOR");
  });

  it("sem cookie, a sessão do staff responde 401", async () => {
    expect((await fetch(`${base}/api/auth/session`)).status).toBe(401);
  });

  it("página do hóspede: a sessão é criada antes do script da aplicação e ainda não expirou", async () => {
    const html = await (await fetch(`${base}/reservas`)).text();
    const inicio = html.indexOf("marazul.session");
    expect(inicio).toBeGreaterThan(-1);
    expect(inicio).toBeLessThan(html.indexOf('type="module"'));
    const literal = html.match(/setItem\("marazul\.session", (.+?)\);<\/script>/)![1];
    const sessao = JSON.parse(JSON.parse(literal) as string) as { expiresAt: string };
    expect(Date.parse(sessao.expiresAt)).toBeGreaterThan(Date.now() + 60 * 60 * 1000);
  });

  it("página pública: limpa o cookie do papel", async () => {
    expect((await fetch(`${base}/`)).headers.get("set-cookie")).toContain("Max-Age=0");
  });

  it("a mesma página com ?sessao=hospede abre com a sessão do hóspede e sem ?… continua pública", async () => {
    const comSessao = await fetch(`${base}/?sessao=hospede`);
    expect(await comSessao.text()).toContain("marazul.session");

    const publica = await fetch(`${base}/`);
    expect(await publica.text()).not.toContain("marazul.session");
    expect(publica.headers.get("set-cookie")).toContain("Max-Age=0");
  });

  it("API sem simulação: 404 e a linha com o método e o caminho vai para semResposta", async () => {
    const linhas: string[] = [];
    const comAviso = criarServidor({ dist: pasta, rotas: ROTAS_TESTE, semResposta: (l) => linhas.push(l) });
    await new Promise<void>((resolver) => comAviso.listen(0, resolver));
    try {
      const { port } = comAviso.address() as AddressInfo;
      expect((await fetch(`http://127.0.0.1:${port}/api/nao-existe?x=1`)).status).toBe(404);
      expect(linhas).toEqual(["[lighthouse] sem resposta simulada: GET /api/nao-existe?x=1"]);
    } finally {
      await new Promise<void>((resolver) => comAviso.close(() => resolver()));
    }
  });

  it("serve os ficheiros do dist com o tipo certo", async () => {
    const r = await fetch(`${base}/a.js`);
    expect(r.headers.get("content-type")).toContain("javascript");
  });

  it.each(["/../segredo.txt", "/%2e%2e/segredo.txt", "/..%2fsegredo.txt", "/%2e%2e%2fsegredo.txt"])(
    "não lê fora do dist: %s",
    async (caminho) => {
      expect(await pedirSemNormalizar(base, caminho)).not.toContain(SEGREDO);
    },
  );

  it("caminho fora da lista: index.html sem cookie nem sessão", async () => {
    const r = await fetch(`${base}/qualquer`);
    expect(r.headers.get("set-cookie")).toBeNull();
    expect(await r.text()).not.toContain("marazul.session");
  });

  it.each([
    "/api/locations",
    "/api/vehicles",
    "/api/vehicles/low-battery-threshold",
    "/api/contract",
    "/api/contract/versions",
    "/api/metrics/technical",
    "/api/metrics/business?from=2026-11-01&to=2026-11-30",
    "/api/auth/staff",
    "/api/hubs/sao-bras/vehicles?tipo=E_BIKE",
    "/api/bookings/terms",
    "/api/bookings/mine",
    "/api/bookings/r-1",
    "/api/guests/me/stay",
    "/api/trips/t-1",
    "/api/tickets",
    "/api/tickets/mine",
    "/api/tickets/technicians",
    "/api/alerts",
    "/actuator/health",
  ])("as páginas medidas têm resposta simulada: %s", (caminho) => {
    expect(respostaSimulada("GET", caminho, "COORDINATOR")?.estado).toBe(200);
  });
});
