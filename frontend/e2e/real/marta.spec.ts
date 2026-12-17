import { expect, test } from "@playwright/test";
import { formatCents } from "../../src/api/contract";
import type { TripReturn } from "../../src/api/trips";
import { expectTripInHistory, signInAsGuest } from "../journeySteps";
import { confirmAndUnlock, priceInSummary, searchFromHotel, seedDestinationBikes } from "./support";

test("@US-E7-01 @US-E8-02 @US-E9-01 @US-E9-02 a Marta pesquisa por destino, viaja e confirma a liquidação da caução", async ({
  page,
  request,
}) => {
  test.setTimeout(75_000);
  await seedDestinationBikes(request);
  await signInAsGuest(page, "MARTA-2026");
  const list = await searchFromHotel(page);
  const code = "B-91";
  const eligible = list.getByRole("listitem").filter({ hasText: code });
  const ineligible = list.getByRole("listitem").filter({ hasText: "B-92" });
  await expect(eligible).toContainText("Bateria 80 %");
  await expect(ineligible).toContainText("Bateria 29 %");
  await page.getByLabel("Destino", { exact: true }).selectOption("praia-da-ribeira");
  await expect(page.getByRole("status")).toContainText("precisa de pelo menos 30 %");
  await expect(ineligible).toHaveCount(0);
  await eligible.getByRole("button", { name: /^Reservar (agora )?a B-91$/ }).click();
  const tripPath = await confirmAndUnlock(page);
  const tripId = tripPath.split("/").at(-1);

  await page.getByLabel("Em que hub vai deixar a bicicleta?").selectOption("hotel-alvina-mar");
  const returned = page.waitForResponse(
    (response) =>
      new URL(response.url()).pathname === `/api/trips/${tripId}/return` &&
      response.request().method() === "POST",
  );
  await page.getByRole("button", { name: "Devolver a bicicleta", exact: true }).click();
  const response = await returned;
  expect(response.status()).toBe(200);
  const { chargeCents, settlement } = (await response.json()) as TripReturn;
  if (!settlement) throw new Error("A devolução não devolveu a liquidação da caução.");
  expect(chargeCents).toBeGreaterThan(0);
  expect(settlement).toMatchObject({
    status: "CAPTURED",
    capturedCents: chargeCents,
    releasedCents: settlement.depositCents - chargeCents,
  });
  await expect(page.getByRole("heading", { name: "Viagem terminada" })).toBeVisible();
  const price = priceInSummary(page);
  await expect(price).toHaveText(formatCents(chargeCents));
  const summary = page.getByRole("region", { name: "Encargo da viagem" });
  await expect(
    summary.getByText("Capturado da caução", { exact: true }).locator("xpath=following-sibling::dd[1]"),
  ).toHaveText(formatCents(settlement.capturedCents));
  await expect(
    summary.getByText("Caução libertada", { exact: true }).locator("xpath=following-sibling::dd[1]"),
  ).toHaveText(formatCents(settlement.releasedCents));
  await expectTripInHistory(page, tripPath, code, formatCents(chargeCents));
});
