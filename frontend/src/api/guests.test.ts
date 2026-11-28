import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { authorizeMinor, fetchMyStay, revokeMinor } from "./guests";

afterEach(() => vi.unstubAllGlobals());

describe("guests api", () => {
  it("fetchMyStay faz GET à estadia", async () => {
    const body = { me: { id: "a", adult: true }, occupants: [] };
    const fetchMock = stubApi(() => Response.json(body));

    await expect(fetchMyStay()).resolves.toEqual(body);
    expect(fetchMock.mock.calls[0][0]).toBe("/api/guests/me/stay");
  });

  it("authorizeMinor faz POST e revokeMinor faz DELETE", async () => {
    const fetchMock = stubApi(
      () => Response.json({ id: "m 1", authorized: true }),
      () => new Response(null, { status: 204 }),
    );

    await expect(authorizeMinor("m 1")).resolves.toMatchObject({ authorized: true });
    await expect(revokeMinor("m 1")).resolves.toBeUndefined();

    const [p1, i1] = apiCalls(fetchMock)[0];
    const [p2, i2] = apiCalls(fetchMock)[1];
    expect(p1).toBe("/api/guests/m%201/authorization");
    expect(i1.method).toBe("POST");
    expect(p2).toBe("/api/guests/m%201/authorization");
    expect(i2.method).toBe("DELETE");
  });
});
