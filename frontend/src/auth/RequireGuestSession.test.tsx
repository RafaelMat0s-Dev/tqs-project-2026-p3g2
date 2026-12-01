import { render, screen } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router";
import { beforeEach, describe, expect, it } from "vitest";
import { RequireGuestSession } from "./RequireGuestSession";
import { saveSession } from "./session";

function LoginProbe() {
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from;
  return <p>login from={from}</p>;
}

function renderAt(path: string) {
  render(
    <MemoryRouter initialEntries={[path]}>
      <Routes>
        <Route
          path="/privada"
          element={
            <RequireGuestSession>
              <p>conteúdo privado</p>
            </RequireGuestSession>
          }
        />
        <Route path="/login" element={<LoginProbe />} />
      </Routes>
    </MemoryRouter>,
  );
}

beforeEach(() => sessionStorage.clear());

describe("RequireGuestSession", () => {
  it("sem sessão redireciona para /login com a página de origem", () => {
    renderAt("/privada?x=1");

    expect(screen.getByText("login from=/privada?x=1")).toBeInTheDocument();
    expect(screen.queryByText("conteúdo privado")).not.toBeInTheDocument();
  });

  it("com sessão mostra o conteúdo", () => {
    saveSession({ token: "t", guestId: "g", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });

    renderAt("/privada");

    expect(screen.getByText("conteúdo privado")).toBeInTheDocument();
  });
});
