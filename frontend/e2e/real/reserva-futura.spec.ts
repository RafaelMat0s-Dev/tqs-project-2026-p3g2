import { expect, test } from "@playwright/test";
import { todayInLisbon } from "../../src/time/lisbon";
import { availableBicycle } from "./support";

test("@US-E6-03 a Marta cria e cancela a mesma reserva futura", async ({ page }) => {
  test.setTimeout(75_000);
  const { row, code } = await availableBicycle(page);
  await row.getByRole("link", { name: "Reservar para mais tarde" }).click();
  await page.getByLabel("Dia", { exact: true }).fill(todayInLisbon(new Date(Date.now() + 86_400_000)));
  await page.getByLabel("Hora", { exact: true }).fill("10:00");
  await page.getByRole("button", { name: "Confirmar reserva" }).click();
  await expect(page.getByRole("heading", { name: "Reserva confirmada." })).toBeVisible();
  await page.getByRole("link", { name: "Ver as minhas reservas" }).click();
  const booking = page
    .getByRole("list", { name: "As minhas reservas" })
    .getByRole("listitem")
    .filter({ hasText: code });
  await booking.getByRole("button", { name: "Cancelar reserva" }).click();
  await page.getByRole("button", { name: "Sim, cancelar" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Reserva cancelada" })).toBeVisible();
  await page.reload();
  await expect(booking).toHaveCount(0);
});
