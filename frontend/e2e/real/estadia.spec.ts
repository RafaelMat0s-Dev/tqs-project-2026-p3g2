import { expect, test } from "@playwright/test";
import { importedCode, importStay, signInAsGuest, signInAsStaff } from "../journeySteps";
import { adminCredentials, availableBicycle } from "./support";

test("@US-E1-02 @US-E1-03 @US-E6-02 a Sofia importa a estadia e o Duarte reserva após autorização da Leonor", async ({
  page,
  browser,
  baseURL,
}) => {
  test.setTimeout(75_000);
  const { email, password } = adminCredentials();
  await signInAsStaff(page, email, password);
  const today = Date.now();
  const day = 86_400_000;
  await importStay(page, new Date(today - day).toISOString(), new Date(today + day).toISOString(), true);
  const adultCode = await importedCode(page, "Leonor E2E");
  const minorCode = await importedCode(page, "Duarte E2E");
  expect(adultCode).not.toBe(minorCode);

  const guest = await browser.newPage({ baseURL });
  try {
    await signInAsGuest(guest, adultCode);
    await expect(guest.getByRole("button", { name: "Conta de Leonor" })).toBeVisible();
    const authorization = guest.getByRole("switch", { name: "Duarte E2E" });
    await expect(authorization).toHaveAttribute("aria-checked", "false");
    await authorization.click();
    await expect(authorization).toHaveAttribute("aria-checked", "true");
    await guest.reload();
    await expect(authorization).toHaveAttribute("aria-checked", "true");
  } finally {
    await guest.close();
  }
  const minor = await browser.newPage({ baseURL });
  try {
    const { row, code } = await availableBicycle(minor, minorCode);
    await row.getByRole("button", { name: new RegExp(`^Reservar (agora )?a ${code}$`) }).click();
    await minor.getByRole("button", { name: "Confirmar reserva" }).click();
    await expect(minor.getByRole("heading", { name: `${code} reservada` })).toBeVisible();
  } finally {
    await minor.close();
  }
});
