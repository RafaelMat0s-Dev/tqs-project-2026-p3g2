import rotasJson from "./rotas.json" with { type: "json" };

export const SESSOES = [
  "nenhuma",
  "hospede",
  "ADMINISTRATOR",
  "COORDINATOR",
  "TECHNICIAN",
  "CLIENT_MANAGER",
] as const;
export type Sessao = (typeof SESSOES)[number];

export interface Rota {
  padrao: string;
  url: string;
  sessao: Sessao;
}

export const ROTAS: Rota[] = rotasJson as Rota[];

/** Os `path="..."` do App.tsx pela ordem do ficheiro, sem o `*`. */
export function rotasDoApp(fonte: string): string[] {
  if (/\bpath=\{/.test(fonte)) {
    throw new Error('Escreva as rotas como path="..." no App.tsx, para o Lighthouse as conseguir ler.');
  }
  return [...fonte.matchAll(/\bpath="([^"]*)"/g)].map((m) => m[1]).filter((padrao) => padrao !== "*");
}

/** Diz se o url (sem a parte `?...`) corresponde ao padrão, em que cada `:param` é um só segmento. */
export function correspondeAoPadrao(url: string, padrao: string): boolean {
  const caminho = url.split("?")[0];
  const expressao = padrao
    .split("/")
    .map((segmento) => (segmento.startsWith(":") ? "[^/]+" : segmento.replace(/[.*+?^${}()|[\]\\]/g, "\\$&")))
    .join("/");
  return new RegExp(`^${expressao}$`).test(caminho);
}

export type Acesso = { tipo: "livre" } | { tipo: "hospede" } | { tipo: "equipa"; papeis: string[] | null };

/** O acesso exigido por cada `path="..."` do App.tsx: guestOnly, staffOnly (com ou sem lista de papéis) ou livre. */
export function acessoDasRotas(fonte: string): Record<string, Acesso> {
  const acessos: Record<string, Acesso> = {};
  const troços = fonte.split(/\bpath="/).slice(1);
  for (const troço of troços) {
    const padrao = troço.slice(0, troço.indexOf('"'));
    const elemento = /\belement=\{(guestOnly|staffOnly)\(/.exec(troço);
    if (elemento === null) {
      acessos[padrao] = { tipo: "livre" };
    } else if (elemento[1] === "guestOnly") {
      acessos[padrao] = { tipo: "hospede" };
    } else {
      const lista = /,\s*\[([^[\]]*)\]\s*,?\s*\)\s*\}/.exec(troço.slice(elemento.index));
      const papeis = lista === null ? null : [...lista[1].matchAll(/"([^"]+)"/g)].map((m) => m[1]);
      acessos[padrao] = { tipo: "equipa", papeis };
    }
  }
  return acessos;
}
