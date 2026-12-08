import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { getRoute } from "./route";

afterEach(() => vi.unstubAllGlobals());

describe("route api", () => {
  it("getRoute faz GET ao percurso com o hub e o destino codificados", async () => {
    const fetchMock = stubApi(() => Response.json({}));

    await getRoute("são brás", "praia da ribeira");

    expect(apiCalls(fetchMock)[0][0]).toBe(
      "/api/hubs/s%C3%A3o%20br%C3%A1s/percurso?destino=praia%20da%20ribeira",
    );
  });

  it("getRoute devolve o percurso conhecido tal como a API o envia", async () => {
    const body = {
      origin: "hotel-alvina-mar",
      destination: "praia-da-ribeira",
      known: true,
      consumptionPp: 14.1,
      requiredBatteryPercentage: 30,
    };
    stubApi(() => Response.json(body));

    await expect(getRoute("hotel-alvina-mar", "praia-da-ribeira")).resolves.toEqual(body);
  });

  it("getRoute devolve o percurso desconhecido com valores nulos", async () => {
    const body = {
      origin: "hotel-alvina-mar",
      destination: "sao-bras",
      known: false,
      consumptionPp: null,
      requiredBatteryPercentage: null,
    };
    stubApi(() => Response.json(body));

    await expect(getRoute("hotel-alvina-mar", "sao-bras")).resolves.toEqual(body);
  });
});
