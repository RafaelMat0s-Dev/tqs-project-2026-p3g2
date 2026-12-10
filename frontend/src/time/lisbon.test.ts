import { describe, expect, it } from "vitest";
import { formatDayMonth, formatEuros, formatTime, lisbonToUtc, todayInLisbon } from "./lisbon";

describe("lisbonToUtc", () => {
  it.each([
    ["2026-12-05", "10:00", "2026-12-05T10:00:00.000Z"],
    ["2026-07-15", "10:00", "2026-07-15T09:00:00.000Z"],
    ["2026-03-28", "23:30", "2026-03-28T23:30:00.000Z"],
    ["2026-03-29", "00:30", "2026-03-29T00:30:00.000Z"],
    ["2026-03-29", "02:00", "2026-03-29T01:00:00.000Z"],
    ["2026-03-29", "10:00", "2026-03-29T09:00:00.000Z"],
    ["2026-10-24", "23:30", "2026-10-24T22:30:00.000Z"],
    ["2026-10-25", "00:30", "2026-10-24T23:30:00.000Z"],
    ["2026-10-25", "02:00", "2026-10-25T02:00:00.000Z"],
    ["2026-10-25", "10:00", "2026-10-25T10:00:00.000Z"],
  ])("converte %s %s de Lisboa para %s", (day, time, expected) => {
    expect(lisbonToUtc(day, time)).toBe(expected);
  });

  it.each([
    ["", "10:00"],
    ["2026-12-05", ""],
    ["amanhã", "10:00"],
    ["2026-12-05", "dez"],
  ])("devolve null para o dia «%s» e a hora «%s»", (day, time) => {
    expect(lisbonToUtc(day, time)).toBeNull();
  });
});

describe("formatação em Europe/Lisbon", () => {
  it.each([
    ["2026-12-05T10:00:00Z", "10:00", "05/12"],
    ["2026-07-15T09:00:00Z", "10:00", "15/07"],
    ["2026-03-29T00:59:00Z", "00:59", "29/03"],
    ["2026-03-29T01:00:00Z", "02:00", "29/03"],
    ["2026-10-24T23:30:00Z", "00:30", "25/10"],
    ["2026-10-25T01:00:00Z", "01:00", "25/10"],
  ])("formata %s como %s e %s", (instant, time, dayMonth) => {
    expect(formatTime(instant)).toBe(time);
    expect(formatDayMonth(instant)).toBe(dayMonth);
  });
});

describe("todayInLisbon", () => {
  it.each([
    ["2026-12-05T23:30:00Z", "2026-12-05"],
    ["2026-07-15T23:30:00Z", "2026-07-16"],
    ["2026-10-24T22:59:00Z", "2026-10-24"],
    ["2026-10-24T23:00:00Z", "2026-10-25"],
  ])("a %s corresponde ao dia %s", (instant, expected) => {
    expect(todayInLisbon(new Date(instant))).toBe(expected);
  });
});

describe("formatEuros", () => {
  it.each([
    [2500, "25,00 €"],
    [0, "0,00 €"],
    [5, "0,05 €"],
    [100, "1,00 €"],
    [12345, "123,45 €"],
  ])("formata %i cêntimos como %s", (cents, expected) => {
    expect(formatEuros(cents)).toBe(expected);
  });
});
