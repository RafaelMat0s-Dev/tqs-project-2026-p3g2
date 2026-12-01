import { apiFetch } from "./client";

export interface ImportedCode {
  externalRef: string;
  ref: string;
  name: string;
  code: string;
}

export interface ImportResult {
  created: number;
  updated: number;
  occupantsRemoved: number;
  codes: ImportedCode[];
}

export function importStays(fileText: string): Promise<ImportResult> {
  return apiFetch<ImportResult>("/api/stays", {
    method: "POST",
    body: fileText,
  });
}
