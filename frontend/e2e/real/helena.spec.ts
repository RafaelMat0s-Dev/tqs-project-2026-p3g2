import { expect, test } from "@playwright/test";
import { signInAsStaff } from "../journeySteps";
import { createStaff } from "./support";
import { staffNav } from "../staffNav";

test("@US-E11-01 @US-E2-02 a Helena consulta indicadores e confirma a versão das regras após recarregar", async ({
  page,
  request,
}) => {
  const manager = await createStaff(request, "CLIENT_MANAGER", "Helena E2E");
  await signInAsStaff(page, manager.email, manager.password);
  await (await staffNav(page)).getByRole("link", { name: "Indicadores", exact: true }).click();
  await expect(page.getByRole("heading", { name: "Indicadores de negócio" })).toBeVisible();
  await expect(page.getByRole("region", { name: "Utilizações por dia" })).toBeVisible();
  await (await staffNav(page)).getByRole("link", { name: "Painel", exact: true }).click();
  await (await staffNav(page)).getByRole("link", { name: "Regras de uso", exact: true }).click();
  const duration = page.getByLabel("Duração máxima da reserva (min)");
  await expect(duration).toHaveValue(/^\d+$/);
  const previous = await duration.inputValue();
  const next = previous === "180" ? "210" : "180";
  await duration.fill(next);
  await page.getByRole("button", { name: "Guardar regras" }).click();
  await expect(page.getByRole("status").filter({ hasText: /Versão \d+ publicada/ })).toBeVisible();
  await page.reload();
  await expect(duration).toHaveValue(next);
  await expect(page.getByRole("list", { name: "Versões do contrato" })).toContainText(
    `Duração máxima da reserva: ${previous} min para ${next} min`,
  );
});
