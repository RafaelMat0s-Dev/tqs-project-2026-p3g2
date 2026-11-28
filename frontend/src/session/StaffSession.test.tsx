import { renderHook } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { hubName } from "../data/hubs";
import { useStaffSession } from "./StaffSession";

describe("StaffSession", () => {
  it("falha de forma clara quando usada fora do provider", () => {
    expect(() => renderHook(() => useStaffSession())).toThrow(
      "useStaffSession tem de estar dentro de StaffSessionProvider",
    );
  });

  it.each([
    ["hotel-alvina-mar", "Hotel Alvina Mar"],
    ["sao-bras", "São Brás"],
    ["hub-4", "hub-4"],
  ])("o hub %s aparece como %s", (code, name) => {
    expect(hubName(code)).toBe(name);
  });
});
