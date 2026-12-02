import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { importStays } from "./stays";

afterEach(() => vi.unstubAllGlobals());

describe("importStays", () => {
  it("envia o ficheiro com o token CSRF e sem chave de administração", async () => {
    const body = { created: 1, updated: 0, occupantsRemoved: 0, codes: [] };
    const fetchMock = stubApi(() => Response.json(body));

    await expect(importStays('{"stays":[]}')).resolves.toEqual(body);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/stays");
    expect(init.method).toBe("POST");
    expect(init.body).toBe('{"stays":[]}');
    const headers = new Headers(init.headers);
    expect(headers.get("X-XSRF-TOKEN")).toBe("tok");
    expect(headers.has("X-Admin-Key")).toBe(false);
    expect(init.credentials).toBe("same-origin");
  });

  it("lança ApiError com a lista de erros", async () => {
    const errors = [{ index: 0, externalRef: "A", field: "checkOut", message: "m" }];
    stubApi(() => Response.json({ errors }, { status: 422 }));

    const error = (await importStays("{}").catch((e: unknown) => e)) as ApiError;

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(422);
    expect(error.problem.errors).toEqual(errors);
  });
});
