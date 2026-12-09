import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useState } from "react";
import { describe, expect, it, vi } from "vitest";
import { VehicleCombobox, type VehicleChoice } from "./VehicleCombobox";

const CHOICES: VehicleChoice[] = [
  { value: "B-04", label: "B-04 · São Brás · Em uso", keys: ["B-04", "São Brás"] },
  { value: "B-17", label: "B-17 · Hotel Alvina Mar · Disponível", keys: ["B-17", "Hotel Alvina Mar"] },
  { value: "B-117", label: "B-117 · Praia da Ribeira · Disponível", keys: ["B-117", "Praia da Ribeira"] },
];

function Harness({ onChange }: { onChange: (value: string) => void }) {
  const [value, setValue] = useState("");
  return (
    <VehicleCombobox
      choices={CHOICES}
      value={value}
      onChange={(next) => {
        setValue(next);
        onChange(next);
      }}
    />
  );
}

function setup() {
  const onChange = vi.fn();
  render(<Harness onChange={onChange} />);
  return { onChange, input: screen.getByRole("combobox", { name: "Bicicleta" }) };
}

function shownOptions() {
  return screen.queryAllByRole("option").map((option) => option.textContent);
}

describe("VehicleCombobox", () => {
  it("começa fechado e abre a lista por baixo ao clicar no campo", async () => {
    const { input } = setup();
    expect(input).toHaveAttribute("aria-expanded", "false");
    expect(screen.queryByRole("listbox")).not.toBeInTheDocument();

    await userEvent.click(input);

    expect(input).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("listbox", { name: "Bicicletas" })).toBeInTheDocument();
    expect(shownOptions()).toHaveLength(3);
  });

  it("o botão da seta abre e fecha a lista", async () => {
    const { input } = setup();
    const toggle = screen.getByRole("button", { name: "Mostrar bicicletas" });

    await userEvent.click(toggle);
    expect(input).toHaveAttribute("aria-expanded", "true");
    expect(input).toHaveFocus();

    await userEvent.click(toggle);
    expect(input).toHaveAttribute("aria-expanded", "false");
  });

  it("chegar ao campo com Tab não abre a lista", async () => {
    const { input } = setup();

    await userEvent.tab();

    expect(input).toHaveFocus();
    expect(input).toHaveAttribute("aria-expanded", "false");
  });

  it("só com o teclado: Tab e depois a seta para baixo abre a lista na primeira opção", async () => {
    const { input } = setup();
    await userEvent.tab();

    await userEvent.keyboard("{ArrowDown}");

    expect(input).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("option", { name: /^B-04/ })).toHaveAttribute("aria-selected", "true");
  });

  it("Alt e seta para baixo abre a lista sem escolher nenhuma opção ativa", async () => {
    const { input } = setup();
    await userEvent.tab();

    await userEvent.keyboard("{Alt>}{ArrowDown}{/Alt}");

    expect(input).toHaveAttribute("aria-expanded", "true");
    expect(input).not.toHaveAttribute("aria-activedescendant");
  });

  it("escrever filtra a lista pelas chaves, sem escolher nenhuma bicicleta", async () => {
    const { input, onChange } = setup();

    await userEvent.type(input, "ribeira");

    expect(shownOptions()).toEqual(["B-117 · Praia da Ribeira · Disponível"]);
    expect(screen.getByText("1 bicicleta encontrada")).toBeInTheDocument();
    expect(onChange).not.toHaveBeenCalled();
  });

  it("as setas percorrem as opções e o Enter escolhe e fecha a lista", async () => {
    const { input, onChange } = setup();

    await userEvent.type(input, "{ArrowDown}");
    expect(input).toHaveAttribute("aria-expanded", "true");
    expect(screen.getByRole("option", { name: /^B-04/ })).toHaveAttribute("aria-selected", "true");
    expect(input).toHaveAttribute("aria-activedescendant", screen.getByRole("option", { name: /^B-04/ }).id);

    await userEvent.type(input, "{ArrowDown}{ArrowDown}{ArrowUp}");
    expect(screen.getByRole("option", { name: /^B-17/ })).toHaveAttribute("aria-selected", "true");

    await userEvent.type(input, "{Enter}");
    expect(onChange).toHaveBeenLastCalledWith("B-17");
    expect(input).toHaveValue("B-17 · Hotel Alvina Mar · Disponível");
    expect(input).toHaveAttribute("aria-expanded", "false");
  });

  it("a seta para cima a partir da primeira opção vai para a última", async () => {
    const { input } = setup();

    await userEvent.type(input, "{ArrowDown}{ArrowUp}");

    expect(screen.getByRole("option", { name: /^B-117/ })).toHaveAttribute("aria-selected", "true");
  });

  it("clicar numa opção escolhe-a", async () => {
    const { input, onChange } = setup();

    await userEvent.click(input);
    await userEvent.click(screen.getByRole("option", { name: /^B-04/ }));

    expect(onChange).toHaveBeenLastCalledWith("B-04");
    expect(input).toHaveValue("B-04 · São Brás · Em uso");
    expect(input).toHaveFocus();
  });

  it("depois de escolher, abrir a lista mostra todas as bicicletas outra vez", async () => {
    const { input } = setup();
    await userEvent.type(input, "17{ArrowDown}{Enter}");

    await userEvent.click(input);

    expect(shownOptions()).toHaveLength(3);
  });

  it("voltar a escrever depois de escolher anula a escolha", async () => {
    const { input, onChange } = setup();
    await userEvent.type(input, "{ArrowDown}{Enter}");

    await userEvent.type(input, "x");

    expect(onChange).toHaveBeenLastCalledWith("");
  });

  it("o Escape fecha a lista e um segundo Escape limpa o campo e a escolha", async () => {
    const { input, onChange } = setup();
    await userEvent.type(input, "{ArrowDown}{Enter}");
    await userEvent.click(input);

    await userEvent.keyboard("{Escape}");
    expect(input).toHaveAttribute("aria-expanded", "false");
    expect(input).toHaveValue("B-04 · São Brás · Em uso");

    await userEvent.keyboard("{Escape}");
    expect(input).toHaveValue("");
    expect(onChange).toHaveBeenLastCalledWith("");
  });

  it("sem resultados não mostra a lista e diz que não encontrou nenhuma", async () => {
    const { input } = setup();

    await userEvent.type(input, "B-999");

    expect(screen.queryByRole("listbox")).not.toBeInTheDocument();
    expect(input).toHaveAttribute("aria-expanded", "false");
    expect(screen.getByText("Nenhuma bicicleta encontrada")).toBeInTheDocument();
  });

  it("sair do campo fecha a lista", async () => {
    const { input } = setup();
    await userEvent.click(input);

    await userEvent.tab();

    expect(input).toHaveAttribute("aria-expanded", "false");
  });

  it("o Enter com a lista fechada não é apanhado pelo campo, para o formulário poder ser enviado", async () => {
    const onSubmit = vi.fn((event: React.FormEvent) => event.preventDefault());
    render(
      <form onSubmit={onSubmit}>
        <VehicleCombobox choices={CHOICES} value="" onChange={() => undefined} />
      </form>,
    );

    await userEvent.type(screen.getByRole("combobox", { name: "Bicicleta" }), "{Enter}");

    expect(onSubmit).toHaveBeenCalled();
  });

  it("mostra o erro ligado ao campo", () => {
    render(
      <VehicleCombobox
        choices={CHOICES}
        value=""
        onChange={() => undefined}
        error="Escolha uma bicicleta da lista."
      />,
    );
    const input = screen.getByRole("combobox", { name: "Bicicleta" });

    expect(input).toHaveAttribute("aria-invalid", "true");
    expect(input).toHaveAccessibleDescription(/Escolha uma bicicleta da lista\./);
  });
});
