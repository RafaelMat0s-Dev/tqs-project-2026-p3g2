import { expect, test } from "@playwright/test";
import { closeTripAsOperator, expectTripInHistory, signInAsStaff } from "../journeySteps";
import { createStaff, priceInSummary, unlockBicycle } from "./support";

test("@US-E8-03 @US-E9-02 o Rui encerra a viagem e a Marta vê o encargo", async ({
  page,
  browser,
  request,
  baseURL,
}) => {
  test.setTimeout(75_000);
  const operator = await createStaff(request, "COORDINATOR", "Rui E2E");
  const { code, tripPath } = await unlockBicycle(page);
  const staffPage = await browser.newPage({ baseURL });
  try {
    await signInAsStaff(staffPage, operator.email, operator.password);
    await closeTripAsOperator(staffPage, code);
  } finally {
    await staffPage.close();
  }
  await page.reload();
  await expect(page.getByRole("region", { name: "Encargo da viagem" })).toContainText(
    "encerrada pelo operador",
  );
  const price = priceInSummary(page);
  await expect(price).toHaveText(/\d+[,.]\d{2}\s*€/);
  await expectTripInHistory(page, tripPath, code, await price.innerText());
});
