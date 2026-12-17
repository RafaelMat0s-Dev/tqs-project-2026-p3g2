import { expect, test } from "@playwright/test";
import { signInAsStaff } from "../journeySteps";
import { adminCredentials, createStaff } from "./support";
import { staffNav } from "../staffNav";

test("@US-E1-01 @US-E10-01 @US-E10-02 @US-E10-03 a Sofia cria a conta da Nídia, que fecha o bilhete atribuído pelo Rui", async ({
  page,
  browser,
  request,
  baseURL,
}) => {
  const operator = await createStaff(request, "COORDINATOR", "Rui E2E");
  const technician = { email: "nidia@marazul.test", password: "e2e-local-staff-password" };
  const admin = adminCredentials();
  const adminPage = await browser.newPage({ baseURL });
  try {
    await signInAsStaff(adminPage, admin.email, admin.password);
    await (await staffNav(adminPage)).getByRole("link", { name: "Contas de staff" }).click();
    await adminPage.getByLabel("Nome", { exact: true }).fill("Nídia E2E");
    await adminPage.getByLabel("Email", { exact: true }).fill(technician.email);
    await adminPage.getByLabel("Papel").selectOption({ label: "Técnico" });
    await adminPage.getByLabel("Palavra-passe inicial").fill(technician.password);
    await adminPage.getByRole("button", { name: "Criar conta" }).click();
    await expect(adminPage.getByText("Conta de Nídia E2E criada.")).toBeVisible();
  } finally {
    await adminPage.close();
  }
  await signInAsStaff(page, operator.email, operator.password);
  await (await staffNav(page)).getByRole("link", { name: "Bilhetes de manutenção" }).click();
  const code = "B-17";
  const description = "Travão traseiro não segura";
  await page.getByRole("combobox", { name: "Bicicleta" }).fill(code);
  await page.getByRole("option", { name: /^B-17 ·/ }).click();
  await page.getByRole("radio", { name: /Crítica/ }).check();
  await page.getByRole("textbox", { name: "Descrição da avaria" }).fill(description);
  await page.getByRole("button", { name: "Abrir bilhete" }).click();
  const opened = page
    .getByRole("list", { name: "Bilhetes abertos" })
    .getByRole("listitem")
    .filter({ hasText: description });
  await opened.getByLabel("Técnico", { exact: true }).selectOption({ label: "Nídia E2E" });
  await opened.getByRole("button", { name: "Atribuir" }).click();
  await expect(opened.getByRole("status")).toHaveText("Bilhete da B-17 atribuído a Nídia E2E.");

  const technicianPage = await browser.newPage({ baseURL });
  try {
    await signInAsStaff(technicianPage, technician.email, technician.password);
    await (await staffNav(technicianPage)).getByRole("link", { name: "Os meus bilhetes" }).click();
    const assigned = technicianPage
      .getByRole("list", { name: "Bilhetes atribuídos" })
      .getByRole("listitem")
      .filter({ hasText: description });
    await assigned.getByRole("button", { name: `Fechar bilhete da ${code}` }).click();
    await assigned.getByLabel("O que fez?").fill("Substituído o travão traseiro");
    await assigned.getByRole("button", { name: "Confirmar fecho" }).click();
    await expect(
      technicianPage.getByRole("status").filter({ hasText: `Bilhete da ${code} fechado` }),
    ).toBeVisible();
    await expect(assigned).toHaveCount(0);
  } finally {
    await technicianPage.close();
  }
  await page.goto("/painel/frota");
  await expect(
    page.getByRole("row", { name: /B-17/ }).getByText("Disponível", { exact: true }),
  ).toBeVisible();
});
