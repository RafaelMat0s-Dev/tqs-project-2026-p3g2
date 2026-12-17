import AxeBuilder from "@axe-core/playwright";
import { expect, test } from "@playwright/test";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

test.describe("@smoke esqueleto da aplicação", () => {
  test("a página inicial é pública e a API responde através do nginx", async ({ page }) => {
    await page.goto("/");

    await expect(page).toHaveURL(/\/$/);
    await expect(
      page.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeVisible();
    const res = await page.request.get("/actuator/health/readiness");
    expect(res.ok()).toBe(true);
  });

  test("a página inicial não tem violações de acessibilidade", async ({ page }) => {
    await page.goto("/");
    await expect(
      page.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeVisible();

    const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();

    expect(results.violations).toEqual([]);
  });

  test("a página inicial não tem deslocamento horizontal", async ({ page }) => {
    await page.goto("/");
    await expect(
      page.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeVisible();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
    );
    expect(overflow).toBe(false);
  });

  test("a barra global cabe no ecrã e os seus controlos recebem o clique", async ({ page }) => {
    await page.goto("/");
    const banner = page.getByRole("banner");
    const width = page.viewportSize()?.width ?? 0;

    for (const name of ["Entrar", "Área reservada"]) {
      const box = await banner.getByRole("link", { name }).boundingBox();
      expect((box?.x ?? -1) + (box?.width ?? 0)).toBeLessThanOrEqual(width);
    }
    await banner.getByRole("link", { name: "Área reservada" }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();
  });

  test("a página de entrada não tem violações de acessibilidade", async ({ page }) => {
    await page.goto("/login");
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();

    const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();

    expect(results.violations).toEqual([]);
  });

  test("o formulário de entrada do hóspede tem o estilo de cartão", async ({ page }) => {
    await page.goto("/login");
    const form = page.locator(".signin-card");
    await expect(form).toBeVisible();

    const style = await form.evaluate((element) => {
      const computed = getComputedStyle(element);
      return { shadow: computed.boxShadow, padding: parseFloat(computed.paddingLeft) };
    });
    expect(style.shadow).not.toBe("none");
    expect(style.padding).toBeGreaterThan(0);
  });

  test("a página de entrada não tem deslocamento horizontal", async ({ page }) => {
    await page.goto("/login");
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();

    const overflow = await page.evaluate(
      () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
    );
    expect(overflow).toBe(false);
  });
});
