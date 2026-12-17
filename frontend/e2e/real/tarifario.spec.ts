import { expect, test } from "@playwright/test";
import { todayInLisbon } from "../../src/time/lisbon";
import { signInAsStaff } from "../journeySteps";
import { adminCredentials } from "./support";
import { staffNav } from "../staffNav";

test("@US-E2-01 a Sofia publica um novo tarifário e confirma a versão sem substituir a que está em vigor", async ({
  page,
}) => {
  const { email, password } = adminCredentials();
  await signInAsStaff(page, email, password);
  await (await staffNav(page)).getByRole("link", { name: "Contrato", exact: true }).click();
  const form = page.getByRole("form", { name: "Publicar nova versão" });
  await expect(form.getByLabel("Preço por minuto (€)")).toHaveValue("0,05");
  await form.getByLabel("Preço por minuto (€)").fill("0,08");
  await form
    .getByLabel("Entra em vigor (hora de Lisboa)")
    .fill(`${todayInLisbon(new Date(Date.now() + 2 * 86_400_000))}T10:00`);
  await form.getByRole("button", { name: "Publicar nova versão" }).click();
  await expect(page.getByRole("status")).toContainText("Versão 2 publicada.");
  await page.reload();
  await expect(form.getByLabel("Preço por minuto (€)")).toHaveValue("0,05");
  await page.getByRole("link", { name: "Voltar ao painel" }).click();
  await (await staffNav(page)).getByRole("link", { name: "Regras de uso", exact: true }).click();
  const history = page.getByRole("list", { name: "Versões do contrato" });
  await expect(history).toContainText("Versão 2");
  await expect(history).toContainText(/Preço por minuto: 0,05\s*€ para 0,08\s*€/);
  await expect(history).toContainText("Versão 1");
});
