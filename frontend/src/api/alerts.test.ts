import { afterEach, describe, expect, it, vi } from "vitest";
import { acknowledgeAlert, listAlerts } from "./alerts";
import { apiCalls, stubApi } from "../test/mockApi";

afterEach(() => vi.unstubAllGlobals());

const ALERT = {
  id: "a1",
  vehicleCode: "B-17",
  hubId: "sao-bras",
  severity: "CRITICAL",
  detectedAt: "2026-11-20T14:31:07Z",
  acknowledgedBy: null,
  acknowledgedAt: null,
};

describe("alerts api", () => {
  it("listAlerts faz GET a /api/alerts e devolve a lista", async () => {
    const fetchMock = stubApi(() => Response.json([ALERT]));

    await expect(listAlerts()).resolves.toEqual([ALERT]);
    const [url, init] = apiCalls(fetchMock)[0];
    expect(url).toBe("/api/alerts");
    expect(init?.method ?? "GET").toBe("GET");
  });

  it("acknowledgeAlert faz PATCH a /api/alerts/{id}/ack e devolve o alerta confirmado", async () => {
    const confirmed = { ...ALERT, acknowledgedBy: "Rui Sampaio", acknowledgedAt: "2026-11-20T14:32:00Z" };
    const fetchMock = stubApi(() => Response.json(confirmed));

    await expect(acknowledgeAlert("a1")).resolves.toEqual(confirmed);
    const [url, init] = apiCalls(fetchMock)[0];
    expect(url).toBe("/api/alerts/a1/ack");
    expect(init.method).toBe("PATCH");
  });

  it("acknowledgeAlert propaga o 409 de um alerta já confirmado", async () => {
    stubApi(() => new Response(JSON.stringify({ status: 409 }), { status: 409 }));

    await expect(acknowledgeAlert("a1")).rejects.toMatchObject({ status: 409 });
  });
});
