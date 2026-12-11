import assert from "node:assert/strict";
import { afterEach, beforeEach, describe, it, mock } from "node:test";
import { createLoop } from "../src/loop.js";

const clock = () => new Date("2026-11-27T14:31:05Z");
const calm = () => 0.5;

function vehicles(n) {
  return Array.from({ length: n }, (_, i) => ({
    vehicleId: `B-${String(i + 1).padStart(2, "0")}`,
    batteryPercentage: 50,
    locked: true,
    hubId: "sao-bras",
    shock: false,
  }));
}

describe("loop", () => {
  let published;
  let publisher;

  beforeEach(() => {
    mock.timers.enable({ apis: ["setInterval", "setTimeout"] });
    published = [];
    publisher = { publish: async (reading) => published.push(reading), publishRaw: async () => {} };
  });

  afterEach(() => mock.timers.reset());

  it("publishes 10 readings in one second at 10 per second", () => {
    const loop = createLoop({ fleet: vehicles(60), publisher, rate: 10, random: calm, clock });
    loop.start();
    mock.timers.tick(1000);
    loop.stop();

    assert.equal(published.length, 10);
  });

  it("publishes one bike every 100 ms, in rotation", () => {
    const loop = createLoop({ fleet: vehicles(3), publisher, rate: 10, random: calm, clock });
    loop.start();
    mock.timers.tick(99);
    assert.equal(published.length, 0);
    mock.timers.tick(1);
    assert.deepEqual(published.map((r) => r.vehicleId), ["B-01"]);
    mock.timers.tick(300);
    loop.stop();

    assert.deepEqual(published.map((r) => r.vehicleId), ["B-01", "B-02", "B-03", "B-01"]);
  });

  it("stamps each reading with the injected clock", () => {
    const loop = createLoop({ fleet: vehicles(2), publisher, rate: 10, random: calm, clock });
    loop.start();
    mock.timers.tick(100);
    loop.stop();

    assert.equal(published[0].originAt, "2026-11-27T14:31:05.000Z");
  });

  it("stops publishing after stop()", () => {
    const loop = createLoop({ fleet: vehicles(3), publisher, rate: 10, random: calm, clock });
    loop.start();
    mock.timers.tick(200);
    loop.stop();
    mock.timers.tick(1000);

    assert.equal(published.length, 2);
  });

  it("names the vehicle whose publication failed in the error log", async () => {
    const errors = [];
    mock.method(console, "error", (message) => errors.push(message));
    publisher.publish = async (reading) => {
      if (reading.vehicleId === "B-01") throw new Error("broker em baixo");
    };
    const loop = createLoop({ fleet: vehicles(3), publisher, rate: 10, random: calm, clock });
    loop.start();
    mock.timers.tick(100);
    loop.stop();
    await new Promise((resolve) => setImmediate(resolve));

    assert.equal(errors.length, 1);
    assert.match(errors[0], /B-01/);
    assert.doesNotMatch(errors[0], /B-02/);
  });

  it("uses the configured shock probability", () => {
    const certain = createLoop({ fleet: vehicles(1), publisher, rate: 10, random: () => 0, clock, shockProbability: 1 });
    certain.start();
    mock.timers.tick(100);
    certain.stop();
    assert.equal(published[0].shock, true);

    published.length = 0;
    const never = createLoop({ fleet: vehicles(1), publisher, rate: 10, random: () => 0, clock, shockProbability: 0 });
    never.start();
    mock.timers.tick(1000);
    never.stop();
    assert.ok(published.length > 0);
    assert.ok(published.every((reading) => reading.shock === false));
  });
});
