import AxeBuilder from "@axe-core/playwright";
import { expect } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];
const HUB = "hotel-alvina-mar";
const BIKES = [
  { id: "v30", code: "B-30", type: "CARGO", batteryPercentage: 90 },
  { id: "v17", code: "B-17", type: "E_BIKE", batteryPercentage: 25 },
];

test.describe("@US-E6-01 pesquisa por hub e tipo", () => {
  test.beforeEach(async ({ page }) => {
    await page.addInitScript(() => {
      sessionStorage.setItem(
        "marazul.session",
        JSON.stringify({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" }),
      );
    });
    await page.route("**/api/hubs/*/vehicles*", async (route) => {
      const { searchParams } = new URL(route.request().url());
      const type = searchParams.get("type");
      const destination = searchParams.get("destino");
      await route.fulfill({
        json: BIKES.filter(
          (bike) => (!type || bike.type === type) && (!destination || bike.batteryPercentage >= 30),
        ),
      });
    });
  });

  test("@US-E7-01 a pesquisa por destino mostra só as bicicletas elegíveis e explica o mínimo", async ({
    page,
  }) => {
    await page.route("**/api/locations", (route) =>
      route.fulfill({
        json: [
          { code: HUB, name: "Hotel Alvina Mar", kind: "HUB" },
          { code: "praia-da-ribeira", name: "Praia da Ribeira", kind: "HUB" },
        ],
      }),
    );
    await page.route("**/api/hubs/*/percurso?destino=praia-da-ribeira", (route) =>
      route.fulfill({
        json: {
          known: true,
          destination: "praia-da-ribeira",
          consumptionPp: 14.1,
          requiredBatteryPercentage: 30,
        },
      }),
    );
    await page.goto(`/hubs/${HUB}/bicicletas`);
    const list = page.getByRole("list", { name: "Bicicletas disponíveis" });
    await expect(list.getByRole("listitem")).toHaveCount(2);
    await page.getByLabel("Destino", { exact: true }).selectOption("praia-da-ribeira");
    await expect(page.getByRole("status")).toContainText("precisa de pelo menos 30 %");
    await expect(list.getByRole("listitem")).toHaveCount(1);
    await expect(list).toContainText("B-30");
  });

  test("a Marta vê as bicicletas do hub e filtra por tipo", async ({ page }) => {
    await page.goto(`/hubs/${HUB}/bicicletas`);

    const list = page.getByRole("list", { name: "Bicicletas disponíveis" });
    await expect(list.getByRole("listitem")).toHaveCount(2);
    await expect(list.getByRole("listitem").first()).toContainText("B-30");

    await page.getByLabel("Tipo de bicicleta").selectOption("E_BIKE");

    await expect(list.getByRole("listitem")).toHaveCount(1);
    await expect(list.getByRole("listitem").first()).toContainText("B-17");
    await expect(list.getByRole("listitem").first()).toContainText("Bateria 25 %");
  });

  test("a página de pesquisa não tem violações de acessibilidade", async ({ page }) => {
    await page.goto(`/hubs/${HUB}/bicicletas`);
    await expect(page.getByRole("list", { name: "Bicicletas disponíveis" })).toBeVisible();

    const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();

    expect(results.violations).toEqual([]);
  });

  test("a página de pesquisa não tem deslocamento horizontal", async ({ page }) => {
    await page.goto(`/hubs/${HUB}/bicicletas`);
    await expect(page.getByRole("list", { name: "Bicicletas disponíveis" })).toBeVisible();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
    );
    expect(overflow).toBe(false);
  });
});
