import { readFileSync, statSync } from "node:fs";
import { createServer, type Server } from "node:http";
import { extname, isAbsolute, join, relative, resolve } from "node:path";
import { respostaSimulada, sessaoDoHospede } from "./dados.ts";
import { SESSOES, type Rota } from "./rotas.ts";
import type { StaffRole } from "../src/api/staff.ts";

const TIPOS: Record<string, string> = {
  ".html": "text/html; charset=utf-8",
  ".js": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8",
  ".svg": "image/svg+xml",
  ".png": "image/png",
  ".woff2": "font/woff2",
  ".json": "application/json; charset=utf-8",
  ".ico": "image/x-icon",
};

const PAPEIS: string[] = SESSOES.filter((sessao) => sessao !== "nenhuma" && sessao !== "hospede");

function papelDoCookie(cabecalho: string | undefined): StaffRole | null {
  const valor = cabecalho
    ?.split(";")
    .map((parte) => parte.trim())
    .find((parte) => parte.startsWith("lh_papel="))
    ?.slice("lh_papel=".length);
  return valor !== undefined && PAPEIS.includes(valor) ? (valor as StaffRole) : null;
}

/** Caminho de um ficheiro do dist, ou null se não existir ou ficar fora do dist. */
function ficheiroDoDist(dist: string, pathname: string): string | null {
  let decodificado: string;
  try {
    decodificado = decodeURIComponent(pathname);
  } catch {
    return null;
  }
  const raiz = resolve(dist);
  const alvo = resolve(join(raiz, decodificado));
  const relativo = relative(raiz, alvo);
  if (relativo.startsWith("..") || isAbsolute(relativo)) {
    return null;
  }
  try {
    return statSync(alvo).isFile() ? alvo : null;
  } catch {
    return null;
  }
}

function scriptDaSessao(): string {
  const sessao = JSON.stringify(sessaoDoHospede(new Date()));
  const literal = JSON.stringify(sessao).replace(/</g, "\\u003c");
  return `<script>sessionStorage.setItem("marazul.session", ${literal});</script>`;
}

export function criarServidor(opcoes: {
  dist: string;
  rotas: Rota[];
  semResposta?: (linha: string) => void;
}): Server {
  const semResposta = opcoes.semResposta ?? console.warn;
  return createServer((pedido, resposta) => {
    const caminho = pedido.url ?? "/";
    const pathname = caminho.split("?")[0];
    const metodo = pedido.method ?? "GET";

    if (pathname.startsWith("/api/") || pathname.startsWith("/actuator/")) {
      const simulada = respostaSimulada(metodo, caminho, papelDoCookie(pedido.headers.cookie));
      if (simulada === null) {
        semResposta(`[lighthouse] sem resposta simulada: ${metodo} ${caminho}`);
      }
      const { estado, corpo } = simulada ?? { estado: 404, corpo: { status: 404 } };
      resposta.writeHead(estado, { "content-type": "application/json; charset=utf-8" });
      resposta.end(JSON.stringify(corpo));
      return;
    }

    const ficheiro = ficheiroDoDist(opcoes.dist, pathname);
    if (ficheiro !== null) {
      resposta.writeHead(200, { "content-type": TIPOS[extname(ficheiro)] ?? "application/octet-stream" });
      resposta.end(readFileSync(ficheiro));
      return;
    }

    const indice = ficheiroDoDist(opcoes.dist, "/index.html");
    if (indice === null) {
      resposta.writeHead(404);
      resposta.end();
      return;
    }
    let html = readFileSync(indice, "utf-8");
    const cabecalhos: Record<string, string> = { "content-type": TIPOS[".html"] };
    // O url completo (com ?…) escolhe entre duas medições da mesma página, por exemplo "/" e "/?sessao=hospede".
    const rota =
      opcoes.rotas.find((r) => r.url === caminho) ??
      opcoes.rotas.find((r) => r.url.split("?")[0] === pathname);
    if (rota !== undefined) {
      if (rota.sessao === "hospede") {
        html = html.replace(/<head(\s[^>]*)?>/, (abertura) => `${abertura}${scriptDaSessao()}`);
        cabecalhos["set-cookie"] = "lh_papel=; Path=/; Max-Age=0";
      } else if (rota.sessao === "nenhuma") {
        cabecalhos["set-cookie"] = "lh_papel=; Path=/; Max-Age=0";
      } else {
        cabecalhos["set-cookie"] = `lh_papel=${rota.sessao}; Path=/`;
      }
    }
    resposta.writeHead(200, cabecalhos);
    resposta.end(html);
  });
}
