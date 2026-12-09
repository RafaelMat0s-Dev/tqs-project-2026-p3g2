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
