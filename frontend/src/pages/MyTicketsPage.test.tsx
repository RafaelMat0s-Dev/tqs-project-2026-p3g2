import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { callTo, fakeApi, NIDIA, problem, renderAt, RUI } from "../test/fakeApi";

const FLEET = [
  {
    id: "v17",
    code: "B-17",
    type: "E_BIKE",
    baseHubCode: "praia-da-ribeira",
    status: "MAINTENANCE",
    batteryPercentage: 80,
    lastReadingAt: null,
  },
  {
    id: "v03",
    code: "B-03",
    type: "CARGO",
    baseHubCode: "sao-bras",
    status: "MAINTENANCE",
    batteryPercentage: null,
    lastReadingAt: null,
  },
];

function ticket(code: string, overrides: object = {}) {
  return {
    id: `t-${code}`,
    vehicleCode: code,
    severity: "NORMAL",
    description: `Descrição de ${code}`,
    openedAt: "2026-12-07T07:42:00Z",
    deadline: "2026-12-08T16:00:00Z",
    state: "OPEN",
    overdue: false,
    ...overrides,
  };
}

const MINE = [
  ticket("B-17", { severity: "CRITICAL", overdue: true, deadline: "2026-12-07T12:00:00Z" }),
  ticket("B-03"),
];

function serve(
  mine: () => Response | Promise<Response> = () => Response.json(MINE),
  fleet: () => Response | Promise<Response> = () => Response.json(FLEET),
  session = NIDIA,
  extra: Record<string, (init: RequestInit) => Response | Promise<Response>> = {},
) {
  const fetchMock = fakeApi({ "GET /api/tickets/mine": mine, "GET /api/vehicles": fleet, ...extra }, session);
  renderAt("/painel/meus-bilhetes");
  return fetchMock;
}

describe("MyTicketsPage", () => {
  it("mostra os bilhetes atribuídos pela ordem recebida, com prazo, descrição e hub", async () => {
    serve();

    expect(await screen.findByRole("heading", { level: 1, name: "Os meus bilhetes" })).toBeInTheDocument();
    expect(
      screen.getByText("Atribuídos pelo operador, do prazo mais curto para o mais longo."),
    ).toBeInTheDocument();
    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (2)" })).toBeInTheDocument();

    const cards = within(screen.getByRole("list", { name: "Bilhetes atribuídos" })).getAllByRole("listitem");
    expect(cards).toHaveLength(2);
    expect(within(cards[0]).getByRole("heading", { name: "B-17" })).toBeInTheDocument();
    expect(cards[0]).toHaveTextContent("Crítica");
    expect(cards[0]).toHaveTextContent("Fora do prazo");
    expect(cards[0]).toHaveTextContent(/Praia da Ribeira · Elétrica/);
    expect(cards[0]).toHaveTextContent(/Prazo: 07\/12 às 12:00/);
    expect(cards[0]).toHaveTextContent("Descrição de B-17");
    expect(within(cards[1]).getByRole("heading", { name: "B-03" })).toBeInTheDocument();
    expect(cards[1]).not.toHaveTextContent("Fora do prazo");
    expect(cards[1]).toHaveTextContent(/São Brás · De carga/);
  });

  it("sem bilhetes atribuídos mostra a mensagem de vazio", async () => {
    serve(() => Response.json([]));

    expect(await screen.findByText("Não tem bilhetes atribuídos.")).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Bilhetes atribuídos (0)" })).toBeInTheDocument();
  });

  it("se a lista falha mostra o erro e «Tentar de novo» volta a pedir", async () => {
    let calls = 0;
    serve(() => (++calls === 1 ? problem(500) : Response.json(MINE)));

    expect(await screen.findByText("Não foi possível carregar os bilhetes.")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: "Tentar de novo" }));

    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (2)" })).toBeInTheDocument();
    expect(calls).toBe(2);
  });

  it("se a frota falha os cartões aparecem sem a linha do hub", async () => {
    serve(undefined, () => problem(500));

    expect(await screen.findByRole("heading", { name: "B-17" })).toBeInTheDocument();
    expect(screen.queryByText(/Praia da Ribeira/)).not.toBeInTheDocument();
    expect(screen.getByText("Descrição de B-17")).toBeInTheDocument();
  });

  it("o coordenador não tem acesso a esta página", async () => {
    const fetchMock = serve(undefined, undefined, RUI);

    expect(await screen.findByRole("heading", { level: 1, name: "Sem acesso" })).toBeInTheDocument();
    expect(fetchMock.mock.calls.map(([url]) => url)).not.toContain("/api/tickets/mine");
  });
});

const CLOSE_B17 = "POST /api/tickets/t-B-17/close";

function closed(code: string, closedOnTime: boolean) {
  return ticket(code, {
    state: "CLOSED",
    closedAt: "2026-12-10T10:15:00Z",
    resolution: "substituído o travão traseiro",
    closedOnTime,
  });
}

function openButton(code: string) {
  return screen.getByRole("button", { name: `Fechar bilhete da ${code}` });
}

async function openForm(code = "B-17") {
  await screen.findByRole("heading", { name: code });
  await userEvent.click(openButton(code));
  return screen.getByRole("textbox", { name: "O que fez?" });
}

describe("MyTicketsPage — fechar o bilhete", () => {
  it("mostra «A carregar os bilhetes…» enquanto espera", async () => {
    serve(() => new Promise<Response>(() => {}));

    expect(await screen.findByText("A carregar os bilhetes…")).toHaveAttribute("role", "status");
  });

  it("«Fechar bilhete da B-17» abre o formulário e põe o foco em «O que fez?»", async () => {
    serve();

    const box = await openForm();

    expect(box).toHaveFocus();
    expect(screen.getByText("Até 500 caracteres.")).toBeInTheDocument();
    expect(box).toHaveAccessibleDescription("Até 500 caracteres.");
    expect(screen.getByRole("button", { name: "Confirmar fecho" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Fechar bilhete da B-17" })).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Fechar bilhete da B-03" })).toBeInTheDocument();
  });

  it("só um formulário aberto de cada vez", async () => {
    serve();

    await openForm("B-17");
    await userEvent.click(openButton("B-03"));

    expect(screen.getAllByRole("textbox", { name: "O que fez?" })).toHaveLength(1);
    expect(screen.getByRole("button", { name: "Fechar bilhete da B-17" })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Fechar bilhete da B-03" })).not.toBeInTheDocument();
  });

  it("«Cancelar» fecha o formulário, apaga o texto e devolve o foco ao botão", async () => {
    serve();

    const box = await openForm();
    await userEvent.type(box, "texto qualquer");
    await userEvent.click(screen.getByRole("button", { name: "Cancelar" }));

    expect(screen.queryByRole("textbox", { name: "O que fez?" })).not.toBeInTheDocument();
    expect(openButton("B-17")).toHaveFocus();
    await userEvent.click(openButton("B-17"));
    expect(screen.getByRole("textbox", { name: "O que fez?" })).toHaveValue("");
  });

  it("confirmar vazio ou só com espaços não envia e mostra «Descreva o que fez.»", async () => {
    const fetchMock = serve();

    const box = await openForm();
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));
    expect(await screen.findByText("Descreva o que fez.")).toBeInTheDocument();
    expect(box).toHaveAttribute("aria-invalid", "true");
    expect(box).toHaveFocus();

    await userEvent.type(box, "   ");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    expect(screen.getByText("Descreva o que fez.")).toBeInTheDocument();
    expect(callTo(fetchMock, "POST", "/api/tickets/t-B-17/close")).toBeUndefined();
  });

  it("fecha no prazo: o cartão sai, o contador desce e aparece a mensagem com o foco", async () => {
    let done = false;
    const fetchMock = serve(() => Response.json(done ? [MINE[1]] : MINE), undefined, NIDIA, {
      [CLOSE_B17]: () => {
        done = true;
        return Response.json(closed("B-17", true));
      },
    });

    const box = await openForm();
    await userEvent.type(box, "substituído o travão traseiro");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    const message = await screen.findByText("Bilhete da B-17 fechado no prazo.");
    expect(message).toHaveAttribute("role", "status");
    await waitFor(() => expect(message).toHaveFocus());
    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (1)" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "B-17" })).not.toBeInTheDocument();
    expect(callTo(fetchMock, "POST", "/api/tickets/t-B-17/close")?.body).toBe(
      JSON.stringify({ resolution: "substituído o travão traseiro" }),
    );
  });

  it("fecha fora do prazo", async () => {
    let done = false;
    serve(() => Response.json(done ? [MINE[1]] : MINE), undefined, NIDIA, {
      [CLOSE_B17]: () => {
        done = true;
        return Response.json(closed("B-17", false));
      },
    });

    await userEvent.type(await openForm(), "feito");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    expect(await screen.findByText("Bilhete da B-17 fechado fora do prazo.")).toBeInTheDocument();
  });

  it("a mensagem de sucesso limpa quando se abre outro formulário", async () => {
    let done = false;
    serve(() => Response.json(done ? [MINE[1]] : MINE), undefined, NIDIA, {
      [CLOSE_B17]: () => {
        done = true;
        return Response.json(closed("B-17", true));
      },
    });

    await userEvent.type(await openForm(), "feito");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));
    await screen.findByText("Bilhete da B-17 fechado no prazo.");
    await userEvent.click(await screen.findByRole("button", { name: "Fechar bilhete da B-03" }));

    expect(screen.queryByText("Bilhete da B-17 fechado no prazo.")).not.toBeInTheDocument();
  });

  it("404: mostra o aviso no topo e recarrega a lista", async () => {
    let gone = false;
    serve(() => Response.json(gone ? [MINE[1]] : MINE), undefined, NIDIA, {
      [CLOSE_B17]: () => {
        gone = true;
        return problem(404);
      },
    });

    await userEvent.type(await openForm(), "feito");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    const notice = await screen.findByText(
      "Este bilhete já não lhe está atribuído ou já foi fechado. A lista foi atualizada.",
    );
    expect(notice).toHaveAttribute("role", "alert");
    await waitFor(() => expect(notice).toHaveFocus());
    expect(await screen.findByRole("heading", { name: "Bilhetes atribuídos (1)" })).toBeInTheDocument();
    expect(screen.queryByRole("heading", { name: "B-17" })).not.toBeInTheDocument();
    expect(
      screen.getByText("Este bilhete já não lhe está atribuído ou já foi fechado. A lista foi atualizada."),
    ).toBeInTheDocument();
  });

  it("outro erro mantém o texto escrito e mostra «Não foi possível fechar o bilhete…»", async () => {
    serve(undefined, undefined, NIDIA, { [CLOSE_B17]: () => problem(500) });

    const box = await openForm();
    await userEvent.type(box, "substituído o travão");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    const alert = await screen.findByText(
      "Não foi possível fechar o bilhete. Tente novamente dentro de momentos.",
    );
    expect(alert).toHaveAttribute("role", "alert");
    expect(screen.getByRole("textbox", { name: "O que fez?" })).toHaveValue("substituído o travão");
    await waitFor(() => expect(screen.getByRole("textbox", { name: "O que fez?" })).toHaveFocus());
  });

  it("um 400 do servidor mostra «Descreva o que fez.»", async () => {
    serve(undefined, undefined, NIDIA, { [CLOSE_B17]: () => problem(400) });

    const box = await openForm();
    await userEvent.type(box, "x");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    expect(await screen.findByText("Descreva o que fez.")).toBeInTheDocument();
    expect(box).toHaveAttribute("aria-invalid", "true");
    await waitFor(() => expect(box).toHaveFocus());
  });

  it("o botão fica desativado enquanto envia (dois cliques, um pedido)", async () => {
    let release: (response: Response) => void = () => {};
    const fetchMock = serve(undefined, undefined, NIDIA, {
      [CLOSE_B17]: () => new Promise<Response>((resolve) => (release = resolve)),
    });

    await userEvent.type(await openForm(), "feito");
    const confirm = screen.getByRole("button", { name: "Confirmar fecho" });
    await userEvent.click(confirm);
    await userEvent.click(confirm);

    expect(confirm).toBeDisabled();
    expect(fetchMock.mock.calls.filter(([url]) => url === "/api/tickets/t-B-17/close")).toHaveLength(1);
    release(Response.json(closed("B-17", true)));
    await screen.findByText("Bilhete da B-17 fechado no prazo.");
  });

  it("enquanto um bilhete está a fechar, os outros «Fechar bilhete» ficam desativados", async () => {
    let release: (response: Response) => void = () => {};
    serve(undefined, undefined, NIDIA, {
      [CLOSE_B17]: () => new Promise<Response>((resolve) => (release = resolve)),
    });

    await userEvent.type(await openForm(), "feito");
    await userEvent.click(screen.getByRole("button", { name: "Confirmar fecho" }));

    expect(openButton("B-03")).toBeDisabled();
    release(Response.json(closed("B-17", true)));
    expect(await screen.findByText("Bilhete da B-17 fechado no prazo.")).toBeInTheDocument();
    await waitFor(() => expect(openButton("B-03")).toBeEnabled());
  });

  it("a caixa aceita no máximo 500 caracteres", async () => {
    serve();

    expect(await openForm()).toHaveAttribute("maxlength", "500");
  });
});
