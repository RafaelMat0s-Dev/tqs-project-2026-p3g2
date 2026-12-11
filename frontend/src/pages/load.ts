export type Load<T> = { kind: "loading" } | { kind: "loaded"; value: T } | { kind: "failed" };
