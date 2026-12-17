const PREFIX = "marazul.destino.";

export function rememberDestination(reservationId: string, destination: string): void {
  try {
    sessionStorage.setItem(PREFIX + reservationId, destination);
  } catch {
    return;
  }
}

export function recallDestination(reservationId: string): string {
  try {
    return sessionStorage.getItem(PREFIX + reservationId) ?? "";
  } catch {
    return "";
  }
}

export function forgetDestination(reservationId: string): void {
  try {
    sessionStorage.removeItem(PREFIX + reservationId);
  } catch {
    return;
  }
}

export function forgetAllDestinations(): void {
  try {
    Object.keys(sessionStorage)
      .filter((key) => key.startsWith(PREFIX))
      .forEach((key) => sessionStorage.removeItem(key));
  } catch {
    return;
  }
}
