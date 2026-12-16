import { render, screen } from "@testing-library/react";
import { MemoryRouter } from "react-router";
import { describe, expect, it } from "vitest";
import { relativeReading } from "../pages/FleetPage";
import { formatElapsed } from "../pages/TripPage";
import { DistributionBar, Kpi, KpiGrid, KpiUnavailable } from "./Kpi";

describe("Kpi", () => {
  it("mostra rótulo, valor e ligação opcional", () => {
    render(
      <MemoryRouter>
        <KpiGrid label="Exemplo">
          <Kpi label="Viagens em curso" value={3} to="/painel/viagens" hint="agora" />
        </KpiGrid>
      </MemoryRouter>,
    );

    expect(screen.getByRole("link", { name: "Viagens em curso" })).toHaveAttribute("href", "/painel/viagens");
    expect(screen.getByText("3")).toBeInTheDocument();
    expect(screen.getByText("agora")).toBeInTheDocument();
  });

  it("distingue carregar, falha e carregado", () => {
    const { rerender } = render(<KpiUnavailable state={{ kind: "loading" }} what="a frota" />);
    expect(screen.getByRole("status")).toHaveTextContent("A carregar a frota…");
    rerender(<KpiUnavailable state={{ kind: "failed" }} what="a frota" />);
    expect(screen.getByRole("alert")).toHaveTextContent("Não foi possível carregar a frota.");
    rerender(<KpiUnavailable state={{ kind: "loaded", value: 1 }} what="a frota" />);
    expect(screen.queryByRole("alert")).not.toBeInTheDocument();
  });

  it("a distribuição tem alternativa textual e ignora o total zero", () => {
    const { container, rerender } = render(
      <DistributionBar
        label="Frota: 5 bicicletas"
        slices={[
          { key: "AVAILABLE", label: "Disponíveis", value: 4 },
          { key: "DISABLED", label: "Inativas", value: 1 },
        ]}
      />,
    );
    expect(screen.getByRole("list", { name: "Legenda: Frota: 5 bicicletas" })).toBeInTheDocument();
    expect(screen.getByText(/Disponíveis: 4/)).toBeInTheDocument();
    rerender(
      <DistributionBar label="vazio" slices={[{ key: "AVAILABLE", label: "Disponíveis", value: 0 }]} />,
    );
    expect(container).toBeEmptyDOMElement();
  });
});

describe("formatElapsed", () => {
  it.each([
    [0, "00:00"],
    [59, "00:59"],
    [61, "01:01"],
    [3599, "59:59"],
    [3600, "1:00:00"],
    [3725, "1:02:05"],
    [-5, "00:00"],
  ])("%i s é %s", (seconds, expected) => {
    expect(formatElapsed(seconds)).toBe(expected);
  });
});

describe("relativeReading", () => {
  const now = Date.parse("2026-12-16T12:00:00Z");
  it.each([
    ["2026-12-16T12:00:00Z", "agora mesmo"],
    ["2026-12-16T11:59:30Z", "agora mesmo"],
    ["2026-12-16T11:55:00Z", "há 5 min"],
    ["2026-12-16T09:00:00Z", "há 3 h"],
    ["2026-12-14T12:00:00Z", "há 2 d"],
    ["2026-12-16T12:05:00Z", "agora mesmo"],
  ])("%s é %s", (instant, expected) => {
    expect(relativeReading(instant, now)).toBe(expected);
  });
});
