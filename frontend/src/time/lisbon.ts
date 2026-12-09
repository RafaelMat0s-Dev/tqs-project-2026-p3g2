const ZONE = "Europe/Lisbon";
const MINUTE_MS = 60_000;
const DAY_PATTERN = /^(\d{4})-(\d{2})-(\d{2})$/;
const TIME_PATTERN = /^(\d{2}):(\d{2})$/;
const CENTS_PER_EURO = 100;

const partsFormat = new Intl.DateTimeFormat("en-GB", {
  timeZone: ZONE,
  hourCycle: "h23",
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  hour: "2-digit",
  minute: "2-digit",
});

function lisbonParts(instant: Date): Record<string, number> {
  const parts: Record<string, number> = {};
  for (const part of partsFormat.formatToParts(instant)) {
    if (part.type !== "literal") {
      parts[part.type] = Number(part.value);
    }
  }
  return parts;
}

function offsetMs(instant: Date): number {
  const parts = lisbonParts(instant);
  const wall = Date.UTC(parts.year, parts.month - 1, parts.day, parts.hour, parts.minute);
  return wall - Math.floor(instant.getTime() / MINUTE_MS) * MINUTE_MS;
}

export function lisbonToUtc(day: string, time: string): string | null {
  const dayMatch = DAY_PATTERN.exec(day);
  const timeMatch = TIME_PATTERN.exec(time);
  if (dayMatch === null || timeMatch === null) {
    return null;
  }
  const wall = Date.UTC(
    Number(dayMatch[1]),
    Number(dayMatch[2]) - 1,
    Number(dayMatch[3]),
    Number(timeMatch[1]),
    Number(timeMatch[2]),
  );
  const first = wall - offsetMs(new Date(wall));
  return new Date(wall - offsetMs(new Date(first))).toISOString();
}

const timeFormat = new Intl.DateTimeFormat("pt-PT", {
  timeZone: ZONE,
  hourCycle: "h23",
  hour: "2-digit",
  minute: "2-digit",
});

export function formatTime(instant: string): string {
  return timeFormat.format(new Date(instant));
}

export function formatDayMonth(instant: string): string {
  const parts = lisbonParts(new Date(instant));
  return `${pad(parts.day)}/${pad(parts.month)}`;
}

export function todayInLisbon(now: Date): string {
  const parts = lisbonParts(now);
  return `${parts.year}-${pad(parts.month)}-${pad(parts.day)}`;
}

export function formatEuros(cents: number): string {
  const euros = Math.floor(cents / CENTS_PER_EURO);
  return `${euros},${pad(cents % CENTS_PER_EURO)} €`;
}

function pad(value: number): string {
  return String(value).padStart(2, "0");
}
