import { expect, test } from "@playwright/test";
import { signInAsStaff } from "../journeySteps";
import { createStaff } from "./support";
import { staffNav } from "../staffNav";

test("@US-E4-01 @US-E4-02 o Rui regista e ativa a bicicleta e confirma-a no painel da frota", async ({
  page,
  request,
}) => {
  const operator = await createStaff(request, "COORDINATOR", "Rui E2E");
  await signInAsStaff(page, operator.email, operator.password);
  await (await staffNav(page)).getByRole("link", { name: "Gestão da frota" }).click();
  await page.getByLabel("Código", { exact: true }).fill("B-61");
  await page.getByLabel("Tipo", { exact: true }).selectOption({ label: "Elétrica" });
  await page.getByLabel("Hub", { exact: true }).selectOption("sao-bras");
  await page.getByRole("button", { name: "Registar bicicleta" }).click();
  const row = page.getByRole("row", { name: /B-61/ });
  await expect(row).toContainText("Inativa");
  await row.getByRole("button", { name: "Ativar B-61", exact: true }).click();
  await expect(row).toContainText("Disponível");
  await (await staffNav(page)).getByRole("link", { name: "Painel", exact: true }).click();
  await (await staffNav(page)).getByRole("link", { name: "Frota", exact: true }).click();
  await expect(row.getByText("Disponível", { exact: true })).toBeVisible();
  await expect(row).toContainText("São Brás");
});
