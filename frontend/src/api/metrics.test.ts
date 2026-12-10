import { afterEach, describe, expect, it, vi } from "vitest";
import { apiCalls, stubApi } from "../test/mockApi";
import { ApiError } from "./client";
import { getBusinessMetrics, getTechnicalMetrics } from "./metrics";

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

  it("getBusinessMetrics faz GET a /api/metrics/business com from e to", async () => {
    const businessBody = {
      from: "2026-01-01",
      to: "2026-01-31",
      days: 31,
      uses: 1271,
      usesPerDay: 41.0,
      ticketsClosed: 19,
      ticketsOnTime: 18,
      ticketsOnTimePercent: 94.7,
    };
    const fetchMock = stubApi(() => Response.json(businessBody));

    await expect(getBusinessMetrics("2026-01-01", "2026-01-31")).resolves.toEqual(businessBody);
    const [url, init] = apiCalls(fetchMock)[0];
    expect(url).toBe("/api/metrics/business?from=2026-01-01&to=2026-01-31");
    expect(init?.method ?? "GET").toBe("GET");
  });

  it("getBusinessMetrics propaga o ApiError com rule em 422", async () => {
    stubApi(
      () =>
        new Response(
          JSON.stringify({
            status: 422,
            rule: "PERIOD",
            detail: "A data de fim não pode ser anterior à data de início.",
          }),
          { status: 422, headers: { "Content-Type": "application/problem+json" } },
        ),
    );

    await expect(getBusinessMetrics("2026-02-01", "2026-01-01")).rejects.toMatchObject({
      name: ApiError.name,
      status: 422,
      rule: "PERIOD",
    });
  });
});
