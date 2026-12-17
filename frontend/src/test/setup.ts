import "@testing-library/jest-dom/vitest";
import { cleanup } from "@testing-library/react";
import { afterEach, vi } from "vitest";
import { forgetCsrfToken } from "../api/client";

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
  forgetCsrfToken();
  if (typeof sessionStorage !== "undefined") {
    sessionStorage.clear();
    localStorage.clear();
  }
});
