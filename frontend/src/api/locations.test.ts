import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { listLocations } from "./locations";

afterEach(() => vi.unstubAllGlobals());

const LOCATIONS = [
  {
    code: "sao-bras",
    name: "São Brás",
    kind: "HUB",
    latitude: 40.64,
    longitude: -8.65,
    docks: 10,
    freeDocks: 4,
    acceptsReturns: true,
  },
  {
    code: "miradouro",
    name: "Miradouro",
    kind: "POINT_OF_INTEREST",
    latitude: 40.65,
    longitude: -8.66,
    docks: 0,
    freeDocks: 0,
    acceptsReturns: false,
  },
];

describe("locations api", () => {
  it("listLocations faz GET às localizações", async () => {
    const fetchMock = stubApi(() => Response.json(LOCATIONS));

    await expect(listLocations()).resolves.toEqual(LOCATIONS);
    expect(apiCalls(fetchMock)[0][0]).toBe("/api/locations");
  });

  it("propaga o erro do servidor", async () => {
    stubApi(() => new Response("{}", { status: 500 }));

    await expect(listLocations()).rejects.toBeInstanceOf(ApiError);
  });
});
