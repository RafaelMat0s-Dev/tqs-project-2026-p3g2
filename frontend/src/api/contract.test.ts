import { afterEach, describe, expect, it, vi } from "vitest";
import { CONTRACT_V1 } from "../test/fakeApi";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { getContractVersions, updateUsageRules } from "./contract";

afterEach(() => vi.unstubAllGlobals());

describe("contract usage rules api", () => {
  it("getContractVersions faz GET a /api/contract/versions", async () => {
    const versions = [
      {
        version: 1,
        effectiveFrom: CONTRACT_V1.effectiveFrom,
        publishedAt: CONTRACT_V1.effectiveFrom,
        author: null,
        changes: [],
        contract: CONTRACT_V1,
      },
    ];
    const fetchMock = stubApi(() => Response.json(versions));

    await expect(getContractVersions()).resolves.toEqual(versions);
    expect(apiCalls(fetchMock)[0][0]).toBe("/api/contract/versions");
  });

  it("updateUsageRules faz PATCH a /api/contract/usage-rules", async () => {
    const updated = {
      ...CONTRACT_V1,
      version: 2,
      maxDurationMinutes: 180,
      returnDeadline: "19:00",
      roundTripSpeedKmh: 20,
    };
    const fetchMock = stubApi(() => Response.json(updated));

    await expect(
      updateUsageRules({
        maxDurationMinutes: 180,
        minimumAge: 16,
        adultAge: 18,
        returnDeadline: "19:00",
        roundTripSpeedKmh: 20,
      }),
    ).resolves.toEqual(updated);
    const patchCall = apiCalls(fetchMock).find(([url]) => url === "/api/contract/usage-rules");
    expect(patchCall?.[1]?.method).toBe("PATCH");
    expect(JSON.parse(patchCall?.[1]?.body as string)).toEqual({
      maxDurationMinutes: 180,
      minimumAge: 16,
      adultAge: 18,
      returnDeadline: "19:00",
      roundTripSpeedKmh: 20,
    });
  });

  it("propaga o ApiError com rule em 422", async () => {
    stubApi(
      () =>
        new Response(
          JSON.stringify({
            status: 422,
            rule: "BR11",
            detail: "A duração máxima da reserva tem de estar entre 30 e 480 minutos.",
          }),
          { status: 422, headers: { "Content-Type": "application/problem+json" } },
        ),
    );

    await expect(
      updateUsageRules({ maxDurationMinutes: 500, minimumAge: 16, adultAge: 18 }),
    ).rejects.toMatchObject({
      name: ApiError.name,
      status: 422,
      rule: "BR11",
    });
  });
});
