import { expect } from "@playwright/test";
import { openStayAndReadCode, signInAsGuest } from "./journeySteps";
import { mockStaffSession, test } from "./mockTest";

test("@US-E1-02 @US-E1-03 o código que a Sofia recebe na importação permite à Leonor entrar", async ({
  page,
  context,
}) => {
  await mockStaffSession(page, {
    id: "sofia",
    email: "sofia@marazul.test",
    displayName: "Sofia",
    role: "ADMINISTRATOR",
    active: true,
  });
  let issuedCode = "";
  await page.route("**/api/stays", (route) => {
    expect(route.request().method()).toBe("POST");
    expect(route.request().postDataJSON()).toMatchObject({
      stays: [{ externalRef: "e2e-stay", occupants: [{ name: "Leonor E2E" }] }],
    });
    issuedCode = "LEONOR-CODIGO-E2E";
    return route.fulfill({
      json: {
        created: 1,
        updated: 0,
        removedOccupants: 0,
        codes: [{ externalRef: "e2e-stay", name: "Leonor E2E", code: issuedCode }],
      },
    });
  });
  await page.goto("/painel");
  const code = await openStayAndReadCode(page, "2026-12-14T15:00:00Z", "2026-12-18T11:00:00Z");

  const guest = await context.newPage();
  await guest.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { token: "csrf", headerName: "X-XSRF-TOKEN" } }),
  );
  await guest.route("**/api/auth/guest", (route) => {
    expect(route.request().postDataJSON()).toEqual({ code: issuedCode });
    return route.fulfill({
      json: { token: "leonor", guestId: "leonor", name: "Leonor E2E", expiresAt: "2999-01-01T00:00:00Z" },
    });
  });
  await guest.route("**/api/guests/me/stay", (route) =>
    route.fulfill({ json: { me: { id: "leonor", adult: true }, occupants: [] } }),
  );
  await signInAsGuest(guest, code);
  await expect(guest.getByRole("button", { name: "Conta de Leonor" })).toBeVisible();
  await expect(guest.getByRole("heading", { name: "A minha estadia" })).toBeVisible();
});
