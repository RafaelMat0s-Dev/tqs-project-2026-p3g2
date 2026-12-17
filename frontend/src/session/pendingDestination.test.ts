import { beforeEach, describe, expect, it } from "vitest";
import { clearSession, saveSession } from "../auth/session";
import { forgetDestination, recallDestination, rememberDestination } from "./pendingDestination";

beforeEach(() => sessionStorage.clear());

describe("pendingDestination", () => {
  it("guarda e devolve o destino da reserva certa", () => {
    rememberDestination("r1", "sao-bras");

    expect(recallDestination("r1")).toBe("sao-bras");
    expect(recallDestination("r2")).toBe("");
  });

  it("esquece um destino", () => {
    rememberDestination("r1", "sao-bras");
    forgetDestination("r1");

    expect(recallDestination("r1")).toBe("");
  });

  it("terminar a sessão limpa todos os destinos", () => {
    saveSession({ token: "t", guestId: "marta", name: "Marta", expiresAt: "2999-01-01T00:00:00Z" });
    rememberDestination("r1", "sao-bras");
    rememberDestination("r2", "praia");
    clearSession();

    expect(recallDestination("r1")).toBe("");
    expect(recallDestination("r2")).toBe("");
  });
});
