import { describe, expect, it } from "vitest";
import { formatRemaining } from "./useNow";

describe("formatRemaining", () => {
  it.each([
    [0, "00:00"],
    [-5000, "00:00"],
    [1, "00:01"],
    [59_000, "00:59"],
    [60_000, "01:00"],
    [14 * 60_000 + 59_500, "15:00"],
    [15 * 60_000, "15:00"],
  ])("%d ms mostra %s", (ms, expected) => {
    expect(formatRemaining(ms)).toBe(expected);
  });
});
