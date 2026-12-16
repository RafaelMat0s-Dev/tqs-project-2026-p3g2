import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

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
      const type = new URL(route.request().url()).searchParams.get("type");
      await route.fulfill({ json: type ? BIKES.filter((bike) => bike.type === type) : BIKES });
    });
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
