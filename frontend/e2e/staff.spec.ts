import { staffNav } from "./staffNav";
import AxeBuilder from "@axe-core/playwright";
import { expect, type Page } from "@playwright/test";
import { test } from "./mockTest";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa"];

const ACCOUNTS = {
  "sofia@marazul.test": {
    id: "s1",
    email: "sofia@marazul.test",
    displayName: "Sofia Andrade",
    role: "ADMINISTRATOR",
    active: true,
  },
  "rui@marazul.test": {
    id: "r1",
    email: "rui@marazul.test",
    displayName: "Rui Sampaio",
    role: "COORDINATOR",
    active: true,
  },
};
const CONTRACT = {
  version: 1,
  effectiveFrom: "1970-01-01T00:00:00Z",
  unlockFeeCents: 100,
  perMinuteCents: 5,
  depositCents: 2500,
  surchargePerMinuteCents: 10,
  surchargeToleranceMinutes: 5,
  surchargeCapCents: 2500,
  slaCriticalHours: 4,
  slaNormalHours: 24,
  slaPlannedHours: 72,
  minimumBatteryPercentage: 25,
  pickupWindowMinutes: 15,
  minimumAge: 16,
  adultAge: 18,
};
const FLEET = [
  {
    id: "1",
    code: "B-03",
    type: "E_BIKE",
    baseHubCode: "hotel-alvina-mar",
    status: "AVAILABLE",
    batteryPercentage: 80,
    lastReadingAt: null,
  },
  {
    id: "2",
    code: "B-05",
    type: "E_BIKE",
    baseHubCode: "hotel-alvina-mar",
    status: "AVAILABLE",
    batteryPercentage: 20,
    lastReadingAt: null,
  },
  {
    id: "3",
    code: "B-17",
    type: "E_BIKE",
    baseHubCode: "sao-bras",
    status: "MAINTENANCE",
    batteryPercentage: 60,
    lastReadingAt: null,
  },
];

async function fakeBackend(page: Page) {
  let signedIn: (typeof ACCOUNTS)[keyof typeof ACCOUNTS] | undefined;
  const staff = [ACCOUNTS["sofia@marazul.test"]];

  await page.route("**/actuator/health", (route) => route.fulfill({ json: { status: "UP" } }));
  await page.route("**/api/auth/csrf", (route) =>
    route.fulfill({ json: { headerName: "X-XSRF-TOKEN", token: "csrf" } }),
  );
  await page.route("**/api/auth/session", (route) =>
    signedIn ? route.fulfill({ json: signedIn }) : route.fulfill({ status: 401, json: { status: 401 } }),
  );
  await page.route("**/api/auth/login", async (route) => {
    const { email } = route.request().postDataJSON() as { email: keyof typeof ACCOUNTS };
    signedIn = ACCOUNTS[email];
    await (signedIn
      ? route.fulfill({ json: signedIn })
      : route.fulfill({ status: 401, json: { status: 401 } }));
  });
  await page.route("**/api/auth/logout", async (route) => {
    signedIn = undefined;
    await route.fulfill({ status: 204 });
  });
  await page.route("**/api/auth/staff", async (route) => {
    if (route.request().method() === "POST") {
      const body = route.request().postDataJSON() as { email: string; displayName: string; role: string };
      const created = { id: `n${staff.length}`, ...body, active: true };
      staff.push(created as (typeof staff)[number]);
      await route.fulfill({ status: 201, json: created });
      return;
    }
    await route.fulfill({ json: staff });
  });
  await page.route("**/api/contract", (route) => route.fulfill({ json: CONTRACT }));
  await page.route("**/api/vehicles", (route) => route.fulfill({ json: FLEET }));
  await page.route("**/api/vehicles/low-battery-threshold", (route) =>
    route.fulfill({ json: { minimumBatteryPercentage: CONTRACT.minimumBatteryPercentage } }),
  );
  await page.route("**/api/hubs/*/vehicles*", (route) =>
    route.fulfill({ json: [{ id: "v3", code: "B-03", type: "E_BIKE", batteryPercentage: 80 }] }),
  );
}

async function expectAccessible(page: Page) {
  const results = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  expect(results.violations).toEqual([]);
  const overflow = await page.evaluate(
    () => document.documentElement.scrollWidth > document.documentElement.clientWidth,
  );
  expect(overflow).toBe(false);
}

async function wrappedHeaderItems(page: Page) {
  return page.getByRole("banner").evaluate((banner) =>
    [...banner.querySelectorAll<HTMLElement>("a, button")]
      .filter((item) => item.offsetParent !== null)
      .filter((item) => {
        const tops: number[] = [];
        const walker = document.createTreeWalker(item, NodeFilter.SHOW_TEXT);
        for (let node = walker.nextNode(); node !== null; node = walker.nextNode()) {
          if (node.parentElement?.closest(".visually-hidden") || !node.textContent?.trim()) continue;
          const range = document.createRange();
          range.selectNodeContents(node);
          for (const rect of range.getClientRects()) tops.push(rect.top);
        }
        return tops.some((top) => Math.abs(top - tops[0]) > 8);
      })
      .map((item) => item.textContent?.trim()),
  );
}

async function signIn(page: Page, email: string) {
  await page.getByLabel("Email profissional").fill(email);
  await page.getByLabel("Palavra-passe").fill("uma-palavra-passe-segura");
  await page.getByRole("button", { name: "Entrar" }).click();
}

test.beforeEach(async ({ page }) => {
  await fakeBackend(page);
});

test.describe("@US-E1-01 contas de staff com papéis", () => {
  test("a Sofia entra, cria a conta da Nídia e consulta o contrato", async ({ page }) => {
    await page.goto("/");
    await page.getByRole("banner").getByRole("link", { name: "Área reservada" }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();
    await expectAccessible(page);

    await signIn(page, "sofia@marazul.test");

    await expect(page.getByRole("heading", { level: 1, name: "Olá, Sofia" })).toBeVisible();
    await expect(page.locator("#shell-nav")).toContainText("Administradora");
    await expectAccessible(page);

    await (await staffNav(page)).getByRole("link", { name: "Contas de staff" }).click();
    await page.getByLabel("Nome").fill("Nídia Tavares");
    await page.getByLabel("Email", { exact: true }).fill("nidia@marazul.test");
    await page.getByLabel("Papel").selectOption({ label: "Técnico" });
    await page.getByLabel("Palavra-passe inicial").fill("uma-palavra-passe-segura");
    await page.getByRole("button", { name: "Criar conta" }).press("Enter");

    await expect(page.getByText("Conta de Nídia Tavares criada.")).toBeVisible();
    await expect(page.getByRole("row", { name: /Nídia Tavares/ })).toContainText("Técnico");
    await expectAccessible(page);

    await (await staffNav(page)).getByRole("link", { name: "Painel", exact: true }).click();
    await expect(page).toHaveURL(/\/painel$/);
    await expect(page.getByRole("heading", { level: 1, name: "Contas de staff" })).toBeHidden();
    await (await staffNav(page)).getByRole("link", { name: "Contrato", exact: true }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Contrato em vigor" })).toBeVisible();
    await expect(page.getByText("Caução", { exact: true }).locator("xpath=following-sibling::dd")).toHaveText(
      /25,00\s€/,
    );
    await expectAccessible(page);

    await (
      await staffNav(page)
    )
      .locator("xpath=ancestor::aside")
      .getByRole("button", { name: "Sair" })
      .click();
    await expect(
      page.getByRole("heading", { level: 1, name: "Pedale sem pensar na bateria." }),
    ).toBeVisible();
    await expect(page.getByRole("banner").getByRole("link", { name: "Área reservada" })).toHaveAttribute(
      "href",
      "/entrar",
    );
  });

  test("o Rui entra e vê a frota por estado e a bateria abaixo do mínimo", async ({ page }) => {
    await page.goto("/entrar");
    await signIn(page, "rui@marazul.test");

    await expect(page.getByRole("heading", { level: 1, name: "Olá, Rui" })).toBeVisible();
    await expect(page.getByRole("list", { name: "Frota por estado" })).toContainText("2Disponíveis");
    await expect(page.getByRole("list", { name: "Bateria abaixo do mínimo" })).toContainText("B-05");
    await expectAccessible(page);

    await page.goto("/painel/contas");
    await expect(page.getByRole("heading", { level: 1, name: "Sem acesso" })).toBeVisible();
  });

  test("credenciais erradas mostram um erro e não abrem o painel", async ({ page }) => {
    await page.goto("/entrar");
    await signIn(page, "ninguem@marazul.test");

    await expect(page.getByRole("alert")).toHaveText(
      "Email ou palavra-passe errados, ou a conta está desativada.",
    );
    await expectAccessible(page);
  });
});

test.describe("página inicial do negócio", () => {
  test("as secções do menu levam às partes da página e a área reservada à entrada", async ({ page }) => {
    await page.goto("/");
    const menu = page.getByRole("button", { name: "Menu" });
    if (await menu.isVisible()) {
      await menu.click();
    }
    await page.getByRole("navigation", { name: "Principal" }).getByRole("link", { name: "Hubs" }).click();

    await expect(page.getByRole("heading", { level: 2, name: "Escolha onde está." })).toBeInViewport();
    await page.getByRole("link", { name: "Praia da Ribeira" }).click();
    await expect(page.getByLabel("Código pessoal")).toBeVisible();
    await expectAccessible(page);

    await page.goto("/#areas");
    await page.getByRole("link", { name: "Entrar na área da equipa" }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();
  });
});

test.describe("@US-E6-01 a Marta sem sessão começa pela página inicial", () => {
  test("escolhe o hub, entra com o código e vê as bicicletas", async ({ page }) => {
    await page.route("**/api/auth/guest", (route) =>
      route.fulfill({
        json: { token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" },
      }),
    );
    await page.goto("/");

    await page.getByRole("link", { name: "Hotel Alvina Mar" }).click();
    await expect(page.getByRole("heading", { level: 1, name: "Entrar" })).toBeVisible();
    await page.getByLabel("Código pessoal").fill("CODIGO-DE-TESTE");
    await page.getByRole("button", { name: "Entrar" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Bicicletas disponíveis" })).toBeVisible();
    await expect(page.getByRole("list", { name: "Bicicletas disponíveis" })).toContainText("B-03");
  });
});

test.describe("@US-E6-01 jornada do hóspede", () => {
  test.beforeEach(async ({ page }) => {
    await page.addInitScript(() => {
      sessionStorage.setItem(
        "marazul.session",
        JSON.stringify({ token: "t1", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" }),
      );
    });
    await page.route("**/api/auth/guest/session", (route) =>
      route.fulfill({ json: { guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" } }),
    );
    await page.route("**/api/guests/me/stay", (route) =>
      route.fulfill({
        json: {
          me: { id: "marta", adult: true },
          occupants: [
            {
              id: "tiago",
              name: "Tiago",
              minor: true,
              canBeAuthorized: true,
              tooYoung: false,
              authorized: true,
            },
            {
              id: "ines",
              name: "Inês",
              minor: true,
              canBeAuthorized: false,
              tooYoung: true,
              authorized: false,
            },
          ],
        },
      }),
    );
  });

  test("a Marta escolhe o hub na página inicial e vê as bicicletas", async ({ page }) => {
    await page.goto("/");
    await expect(page.getByRole("heading", { level: 1, name: "Olá, Marta" })).toBeVisible();
    await expect(page.getByRole("switch", { name: "Tiago" })).toBeVisible();
    await expectAccessible(page);
    expect(await wrappedHeaderItems(page)).toEqual([]);

    await page.getByLabel("Onde está?").selectOption({ label: "Hotel Alvina Mar" });
    await page.getByRole("button", { name: "Ver bicicletas" }).click();

    await expect(page.getByRole("heading", { level: 1, name: "Bicicletas disponíveis" })).toBeVisible();
    await expect(page.getByText("Hotel Alvina Mar")).toBeVisible();
    await expect(page.getByRole("list", { name: "Bicicletas disponíveis" })).toContainText("B-03");
  });
});
