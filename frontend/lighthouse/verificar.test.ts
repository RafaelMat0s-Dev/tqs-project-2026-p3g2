// @vitest-environment node
import { describe, expect, it } from "vitest";
import { verificarSemResposta } from "./verificar.ts";

describe("verificação das respostas da API em falta", () => {
  it("sem linhas: está tudo simulado", () => {
    expect(verificarSemResposta("")).toEqual({
      ok: true,
      mensagem: "Lighthouse: todas as respostas da API estavam simuladas.",
    });
    expect(verificarSemResposta("\n  \n").ok).toBe(true);
  });

  it("com linhas: falha e lista cada resposta em falta uma só vez", () => {
    const conteudo = [
      "[lighthouse] sem resposta simulada: GET /api/a",
      "[lighthouse] sem resposta simulada: POST /api/b",
      "[lighthouse] sem resposta simulada: GET /api/a",
      "",
    ].join("\n");
    const { ok, mensagem } = verificarSemResposta(conteudo);
    expect(ok).toBe(false);
    expect(mensagem.match(/GET \/api\/a/g)).toHaveLength(1);
    expect(mensagem).toContain("[lighthouse] sem resposta simulada: POST /api/b");
    expect(mensagem).toContain("Acrescente estas respostas em frontend/lighthouse/dados.ts.");
  });
});
