import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { searchHubVehicles } from "./vehicles";

afterEach(() => vi.unstubAllGlobals());

function lastQuery(fetchMock: ReturnType<typeof stubApi>) {
  const [path] = apiCalls(fetchMock)[0];
  const [base, query = ""] = path.split("?");
  return { base, params: new URLSearchParams(query) };
}

describe("vehicles api", () => {
  it("searchHubVehicles envia o destino como destino, codificado", async () => {
    const fetchMock = stubApi(() => Response.json([]));

    await searchHubVehicles("hotel-alvina-mar", undefined, "são brás");

    const { base, params } = lastQuery(fetchMock);
    expect(base).toBe("/api/hubs/hotel-alvina-mar/vehicles");
    expect(params.get("destino")).toBe("são brás");
    expect(params.has("type")).toBe(false);
    expect(apiCalls(fetchMock)[0][0]).not.toContain("ã");
  });

  it("searchHubVehicles combina o tipo e o destino", async () => {
    const fetchMock = stubApi(() => Response.json([]));

    await searchHubVehicles("hotel-alvina-mar", "CARGO", "sao-bras");

    const { params } = lastQuery(fetchMock);
    expect(params.get("type")).toBe("CARGO");
    expect(params.get("destino")).toBe("sao-bras");
  });

  it("searchHubVehicles sem destino não envia destino", async () => {
    const fetchMock = stubApi(() => Response.json([]));

    await searchHubVehicles("hotel-alvina-mar", "CARGO");

    expect(apiCalls(fetchMock)[0][0]).toBe("/api/hubs/hotel-alvina-mar/vehicles?type=CARGO");
  });
});
