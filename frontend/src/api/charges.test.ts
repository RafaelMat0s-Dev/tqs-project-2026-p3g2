import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { listMyCharges } from "./charges";

afterEach(() => vi.unstubAllGlobals());

describe("charges api", () => {
  it("listMyCharges pede os encargos do próprio hóspede", async () => {
    const payload = { charges: [], pendingCents: 3100 };
    const fetchMock = stubApi(() => Response.json(payload));

    await expect(listMyCharges()).resolves.toEqual(payload);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/charges");
    expect(init.method).toBeUndefined();
  });
});
