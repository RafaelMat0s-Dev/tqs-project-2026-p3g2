import { expect, type Page } from "@playwright/test";
import { test } from "./mockTest";

const RUI = {
  id: "r1",
  email: "rui@marazul.test",
  displayName: "Rui Sampaio",
  role: "COORDINATOR",
  active: true,
};
const HUB = {
  code: "hotel-alvina-mar",
  name: "Hotel Alvina Mar",
  kind: "HUB",
  latitude: 40.64,
  longitude: -8.65,
  docks: 10,
  freeDocks: 4,
  acceptsReturns: true,
};

async function openFleet(page: Page) {
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) => route.fulfill({ json: RUI }));
  await page.route("**/api/locations", (route) => route.fulfill({ json: [HUB] }));
  await page.route("**/api/vehicles", (route) => route.fulfill({ json: [] }));
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: 25 } }),
  );
  await page.goto("/painel/frota");
  await expect(page.getByRole("heading", { level: 1, name: "Painel da frota" })).toBeVisible();
}

test.describe("menu lateral do staff", () => {
  test("só há um logótipo visível, com o menu aberto ou fechado", async ({ page, isMobile }) => {
    await openFleet(page);
    const brand = page.getByRole("link", { name: "MarAzul, painel" });

    await expect(brand).toHaveCount(1);
    if (isMobile) {
      await page.getByRole("button", { name: "Menu" }).click();
      await expect(brand).toHaveCount(1);
    }
  });

  test("com o teclado: abre, percorre com Tab, fecha com Escape e devolve o foco ao botão", async ({
    page,
    isMobile,
  }) => {
    test.skip(!isMobile, "o botão do menu só existe em ecrãs estreitos");
    await openFleet(page);
    const toggle = page.getByRole("button", { name: "Menu" });

    await toggle.focus();
    await page.keyboard.press("Enter");
    await expect(page.getByRole("button", { name: "Fechar menu" })).toHaveAttribute("aria-expanded", "true");
    await page.keyboard.press("Tab");
    await expect(page.getByRole("link", { name: "Painel", exact: true })).toBeFocused();
    await page.keyboard.press("Tab");
    await expect(page.getByRole("link", { name: "Frota", exact: true })).toBeFocused();
    await page.keyboard.press("Escape");

    await expect(page.getByRole("button", { name: "Menu" })).toHaveAttribute("aria-expanded", "false");
    await expect(page.getByRole("button", { name: "Menu" })).toBeFocused();
  });
});
