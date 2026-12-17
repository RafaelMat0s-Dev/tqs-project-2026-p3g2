import type { Page } from "@playwright/test";

export async function staffNav(page: Page) {
  const side = page.locator("#shell-nav");
  await side.waitFor({ state: "attached" });
  if (!(await side.isVisible())) {
    await page.getByRole("button", { name: "Menu" }).click();
  }
  return page.getByRole("navigation", { name: "Navegação da equipa" });
}
