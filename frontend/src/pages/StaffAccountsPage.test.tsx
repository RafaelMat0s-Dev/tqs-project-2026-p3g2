import { screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { callTo, fakeApi, NIDIA, problem, renderAt, RUI, SOFIA } from "../test/fakeApi";

function rows() {
  return within(screen.getByRole("table")).getAllByRole("row").slice(1);
}

async function fillNewAccount(name: string, email: string, role: string, password: string) {
  await userEvent.type(screen.getByLabelText("Nome"), name);
  await userEvent.type(screen.getByLabelText("Email"), email);
  await userEvent.selectOptions(screen.getByLabelText("Papel"), role);
  await userEvent.type(screen.getByLabelText("Palavra-passe inicial"), password);
  await userEvent.click(screen.getByRole("button", { name: "Criar conta" }));
}

describe("StaffAccountsPage", () => {
  it("lista as contas e não deixa a administradora desativar a própria conta", async () => {
    fakeApi({ "GET /api/auth/staff": () => Response.json([NIDIA, SOFIA]) }, SOFIA);
    renderAt("/painel/contas");

    await screen.findByRole("table");
    expect(rows().map((row) => row.textContent)).toEqual([
      "Nídia Tavaresnidia@marazul.testTécnicoAtivaDesativar",
      "Sofia Andradesofia@marazul.testAdministradoraAtiva",
    ]);
    expect(
      screen.queryByRole("button", { name: "Desativar a conta de Sofia Andrade" }),
    ).not.toBeInTheDocument();
  });

  it("desativa uma conta e mostra o novo estado", async () => {
    const fetchMock = fakeApi(
      {
        "GET /api/auth/staff": () => Response.json([NIDIA, SOFIA]),
        "PATCH /api/auth/staff/n1/deactivate": () => Response.json({ ...NIDIA, active: false }),
      },
      SOFIA,
    );
    renderAt("/painel/contas");

    await userEvent.click(await screen.findByRole("button", { name: "Desativar a conta de Nídia Tavares" }));

    expect(await screen.findByText("Conta de Nídia Tavares desativada.")).toBeInTheDocument();
    expect(rows()[0]).toHaveTextContent("Desativada");
    expect(
      new Headers(callTo(fetchMock, "PATCH", "/api/auth/staff/n1/deactivate")?.headers).get("X-XSRF-TOKEN"),
    ).toBe("csrf-token");
  });

  it("avisa quando a desativação falha", async () => {
    fakeApi(
      {
        "GET /api/auth/staff": () => Response.json([NIDIA, SOFIA]),
        "PATCH /api/auth/staff/n1/deactivate": () => problem(500),
      },
      SOFIA,
    );
    renderAt("/painel/contas");

    await userEvent.click(await screen.findByRole("button", { name: "Desativar a conta de Nídia Tavares" }));

    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Não foi possível desativar a conta de Nídia Tavares.",
    );
  });

  it("cria uma conta com o papel escolhido e acrescenta-a à lista", async () => {
    const fetchMock = fakeApi(
      {
        "GET /api/auth/staff": () => Response.json([SOFIA]),
        "POST /api/auth/staff": () => Response.json(RUI, { status: 201 }),
      },
      SOFIA,
    );
    renderAt("/painel/contas");
    await screen.findByRole("table");

    await fillNewAccount("Rui Sampaio", "rui@marazul.test", "Operador", "uma-palavra-passe-segura");

    expect(await screen.findByText("Conta de Rui Sampaio criada.")).toBeInTheDocument();
    expect(rows().map((row) => row.textContent?.slice(0, 11))).toEqual(["Rui Sampaio", "Sofia Andra"]);
    expect(JSON.parse(callTo(fetchMock, "POST", "/api/auth/staff")?.body as string)).toEqual({
      displayName: "Rui Sampaio",
      email: "rui@marazul.test",
      role: "COORDINATOR",
      password: "uma-palavra-passe-segura",
    });
    expect(screen.getByLabelText("Nome")).toHaveValue("");
  });

  it.each([
    [409, undefined, "Já existe uma conta com esse email."],
    [
      400,
      "A palavra-passe deve ter pelo menos 12 caracteres.",
      "A palavra-passe deve ter pelo menos 12 caracteres.",
    ],
    [400, undefined, "Os dados da conta não são válidos."],
    [500, undefined, "Não foi possível criar a conta. Tente novamente dentro de momentos."],
  ])("mostra a mensagem certa quando criar a conta dá %i", async (status, detail, message) => {
    fakeApi(
      {
        "GET /api/auth/staff": () => Response.json([SOFIA]),
        "POST /api/auth/staff": () => problem(status, detail),
      },
      SOFIA,
    );
    renderAt("/painel/contas");
    await screen.findByRole("table");

    await fillNewAccount("Nídia", "nidia@marazul.test", "Técnico", "uma-palavra-passe-segura");

    expect(await screen.findByRole("alert")).toHaveTextContent(message);
    expect(rows()).toHaveLength(1);
  });

  it("avisa quando as contas não carregam", async () => {
    fakeApi({ "GET /api/auth/staff": () => problem(500) }, SOFIA);
    renderAt("/painel/contas");

    expect(await screen.findByRole("alert")).toHaveTextContent("Não foi possível carregar as contas.");
  });

  it("outro perfil não entra na gestão de contas", async () => {
    fakeApi({}, RUI);
    renderAt("/painel/contas");

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(screen.getByRole("alert")).toHaveTextContent("O seu perfil não tem acesso a esta página.");
  });
});
