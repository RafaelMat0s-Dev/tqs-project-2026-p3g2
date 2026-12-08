import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { getTechnicalMetrics } from "./metrics";

afterEach(() => vi.unstubAllGlobals());

const BODY = {
  requests: 120,
  latencyP95Millis: 300,
  serverErrorPercent: 0.5,
  telemetryDelayP95Seconds: 2,
  serverErrorsAboveLimit: false,
  telemetryDelayAboveLimit: false,
};

describe("metrics api", () => {
  it("getTechnicalMetrics faz GET a /api/metrics/technical e devolve o corpo", async () => {
    const fetchMock = stubApi(() => Response.json(BODY));

    await expect(getTechnicalMetrics()).resolves.toEqual(BODY);
    const [url, init] = apiCalls(fetchMock)[0];
    expect(url).toBe("/api/metrics/technical");
    expect(init?.method ?? "GET").toBe("GET");
  });

  it("getTechnicalMetrics propaga o erro do servidor", async () => {
    stubApi(() => new Response(JSON.stringify({ status: 500 }), { status: 500 }));

    await expect(getTechnicalMetrics()).rejects.toBeDefined();
  });
});
