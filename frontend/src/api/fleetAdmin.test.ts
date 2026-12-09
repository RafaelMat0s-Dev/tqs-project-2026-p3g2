import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { activateVehicle, deactivateVehicle, registerVehicle, retireVehicle } from "./fleetAdmin";

afterEach(() => vi.unstubAllGlobals());

const VEHICLE = {
  id: "v17",
  code: "B-17",
  type: "BIKE",
  baseHubCode: "hotel-alvina-mar",
  status: "AVAILABLE",
  batteryPercentage: null,
  lastReadingAt: null,
};

function problem(status: number, rule: string, detail: string) {
  return Response.json(
    { status, rule, detail },
    { status, headers: { "Content-Type": "application/problem+json" } },
  );
}

describe("fleetAdmin api", () => {
  it("registerVehicle faz POST /api/vehicles com code, type e baseHubCode e devolve o veículo", async () => {
    const fetchMock = stubApi(() => Response.json(VEHICLE, { status: 201 }));

    await expect(
      registerVehicle({ code: "B-17", type: "BIKE", baseHubCode: "hotel-alvina-mar" }),
    ).resolves.toEqual(VEHICLE);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe("/api/vehicles");
    expect(init.method).toBe("POST");
    expect(JSON.parse(init.body as string)).toEqual({
      code: "B-17",
      type: "BIKE",
      baseHubCode: "hotel-alvina-mar",
    });
  });

  it.each([
    ["activate", activateVehicle],
    ["deactivate", deactivateVehicle],
    ["retire", retireVehicle],
  ])("%s faz PATCH ao id codificado e devolve o veículo", async (action, call) => {
    const fetchMock = stubApi(() => Response.json(VEHICLE));

    await expect(call("v 17")).resolves.toEqual(VEHICLE);

    const [path, init] = apiCalls(fetchMock)[0];
    expect(path).toBe(`/api/vehicles/v%2017/${action}`);
    expect(init.method).toBe("PATCH");
  });

  it.each([
    ["activateVehicle", activateVehicle],
    ["deactivateVehicle", deactivateVehicle],
    ["retireVehicle", retireVehicle],
  ])("%s com 422 rejeita com ApiError com a regra e o detalhe", async (_name, call) => {
    const detail = "Transição inválida: Abatida → Disponível";
    stubApi(() => problem(422, "VEHICLE_LIFECYCLE", detail));

    const error = await call("v17").catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 422, rule: "VEHICLE_LIFECYCLE", message: detail });
  });

  it("registerVehicle com 409 rejeita com ApiError VEHICLE_CODE", async () => {
    stubApi(() => problem(409, "VEHICLE_CODE", "Já existe uma viatura com o código B-17"));

    const error = await registerVehicle({ code: "B-17", type: "BIKE", baseHubCode: "x" }).catch(
      (e: unknown) => e,
    );

    expect(error).toBeInstanceOf(ApiError);
    expect(error).toMatchObject({ status: 409, rule: "VEHICLE_CODE" });
  });

  it("retireVehicle com 404 rejeita com ApiError 404", async () => {
    stubApi(() => Response.json({ status: 404 }, { status: 404 }));

    const error = await retireVehicle("inexistente").catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).status).toBe(404);
  });
});
