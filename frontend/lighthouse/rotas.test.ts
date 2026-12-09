// @vitest-environment node
import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { ROTAS, SESSOES, correspondeAoPadrao, rotasDoApp } from "./rotas.ts";

describe("rotas do Lighthouse", () => {
  it('extrai os path="..." do App.tsx e ignora o *', () => {
    const fonte = `<Route path="/" element={<A />} />\n<Route\n  path="/painel"\n  element={x}\n/>\n<Route path="*" element={<B />} />`;
    expect(rotasDoApp(fonte)).toEqual(["/", "/painel"]);
  });

  it("recusa path={...}, que não se consegue ler como texto", () => {
    expect(() => rotasDoApp(`<Route path={ROTA} element={<A />} />`)).toThrow(
      'Escreva as rotas como path="..."',
    );
  });

  it("cada rota do App.tsx está em lighthouse/rotas.json", () => {
    const fonte = readFileSync(new URL("../src/App.tsx", import.meta.url), "utf8");
    const listadas = new Set(ROTAS.map((rota) => rota.padrao));
    const emFalta = rotasDoApp(fonte).filter((padrao) => !listadas.has(padrao));
    expect(
      emFalta,
      `Rotas sem medição do Lighthouse: ${emFalta.join(", ")}. Acrescente { padrao, url, sessao } em frontend/lighthouse/rotas.json e as respostas da API em frontend/lighthouse/dados.ts.`,
    ).toEqual([]);
  });

  it("a sessão de cada rota é um valor conhecido", () => {
    const invalidas = ROTAS.filter((rota) => !(SESSOES as readonly string[]).includes(rota.sessao));
    expect(
      invalidas,
      `Sessão desconhecida em lighthouse/rotas.json: ${invalidas.map((rota) => `${rota.url} -> "${rota.sessao}"`).join(", ")}. Valores válidos: ${SESSOES.join(", ")}.`,
    ).toEqual([]);
  });

  it("o url de exemplo de cada rota corresponde ao seu padrão", () => {
    for (const rota of ROTAS) expect(correspondeAoPadrao(rota.url, rota.padrao), rota.url).toBe(true);
  });

  it("o padrão com parâmetros aceita só um segmento por parâmetro", () => {
    expect(correspondeAoPadrao("/hubs/sao-bras/bicicletas", "/hubs/:hubId/bicicletas")).toBe(true);
    expect(correspondeAoPadrao("/hubs/a/b/bicicletas", "/hubs/:hubId/bicicletas")).toBe(false);
    expect(correspondeAoPadrao("/hubs/sao-bras/bicicletas?tipo=E_BIKE", "/hubs/:hubId/bicicletas")).toBe(
      true,
    );
  });
});
