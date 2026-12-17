import { defineConfig, devices } from "@playwright/test";

const mode = process.env.E2E_MODE;
const real = mode === "real";

export default defineConfig({
  testDir: real ? "./e2e/real" : "./e2e",
  testIgnore: real ? [] : ["**/real/**", ...(mode === "mock" ? ["**/smoke.spec.ts", "**/gbfs.spec.ts"] : [])],
  fullyParallel: !real,
  forbidOnly: !!process.env.CI,
  retries: process.env.CI && !real ? 1 : 0,
  reporter: [["list"], ["html", { open: "never" }], ["junit", { outputFile: "test-results/e2e-junit.xml" }]],
  use: {
    baseURL:
      process.env.E2E_BASE_URL ?? (mode === "mock" ? "http://127.0.0.1:4173" : "http://localhost:5173"),
    locale: "pt-PT",
    timezoneId: "Europe/Lisbon",
    trace: "retain-on-failure",
    screenshot: "only-on-failure",
  },
  projects: [
    { name: "desktop", use: { ...devices["Desktop Chrome"] } },
    ...(!real
      ? [{ name: "mobile-360", use: { ...devices["Pixel 5"], viewport: { width: 360, height: 740 } } }]
      : []),
  ],
  ...(mode === "mock" && {
    webServer: {
      command: "npm run preview -- --host 127.0.0.1",
      url: "http://127.0.0.1:4173/",
    },
  }),
});
