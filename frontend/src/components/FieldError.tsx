import type { ReactNode } from "react";

export function FieldError({ id, children }: { id: string; children: ReactNode }) {
  return (
    <p id={id} className="field-error">
      <svg aria-hidden="true" viewBox="0 0 16 16" width="16" height="16">
        <circle cx="8" cy="8" r="7" fill="currentColor" />
        <path d="M8 4v5" stroke="#fff" strokeWidth="2" strokeLinecap="round" />
        <circle cx="8" cy="11.75" r="1.1" fill="#fff" />
      </svg>
      {children}
    </p>
  );
}
