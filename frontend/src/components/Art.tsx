import { useId } from "react";

export function BrandMark({ className = "brand-mark" }: { className?: string }) {
  const gradient = useId();
  return (
    <svg className={className} viewBox="0 0 32 32" aria-hidden="true" focusable="false">
      <defs>
        <linearGradient id={gradient} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#0a7c86" />
          <stop offset="1" stopColor="#0071e3" />
        </linearGradient>
      </defs>
      <rect width="32" height="32" rx="9" fill={`url(#${gradient})`} />
      <path
        d="M6 19c2.5 0 2.5-2.5 5-2.5s2.5 2.5 5 2.5 2.5-2.5 5-2.5 2.5 2.5 5 2.5"
        fill="none"
        stroke="#fff"
        strokeWidth="2.4"
        strokeLinecap="round"
      />
      <path
        d="M6 24c2.5 0 2.5-2.5 5-2.5s2.5 2.5 5 2.5 2.5-2.5 5-2.5 2.5 2.5 5 2.5"
        fill="none"
        stroke="#fff"
        strokeOpacity="0.55"
        strokeWidth="2.4"
        strokeLinecap="round"
      />
      <circle cx="22" cy="10" r="3.2" fill="#ffd60a" />
    </svg>
  );
}

export function HeroBike() {
  return (
    <svg className="hero-art" viewBox="0 0 640 360" aria-hidden="true" focusable="false">
      <defs>
        <linearGradient id="hero-sky" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#e6f6f5" />
          <stop offset="1" stopColor="#fbfbfd" />
        </linearGradient>
        <linearGradient id="hero-frame" x1="0" y1="0" x2="1" y2="0">
          <stop offset="0" stopColor="#065a63" />
          <stop offset="1" stopColor="#0071e3" />
        </linearGradient>
      </defs>
      <rect x="20" y="20" width="600" height="340" rx="170" fill="url(#hero-sky)" />
      <path d="M20 300c90-40 180-40 300 0s210 40 300 0v60H20z" fill="#d9f2f0" />
      <g fill="none" strokeLinecap="round" strokeLinejoin="round">
        <circle cx="190" cy="250" r="78" stroke="#1d1d1f" strokeWidth="12" />
        <circle cx="190" cy="250" r="8" fill="#1d1d1f" />
        <circle cx="450" cy="250" r="78" stroke="#1d1d1f" strokeWidth="12" />
        <circle cx="450" cy="250" r="8" fill="#1d1d1f" />
        <path
          d="M190 250 290 140h130l30 110M290 140l40 110h-140M330 250l90-110"
          stroke="url(#hero-frame)"
          strokeWidth="14"
        />
        <path d="M420 140l-14-48h44" stroke="#1d1d1f" strokeWidth="12" />
        <path d="M270 112h52" stroke="#1d1d1f" strokeWidth="14" />
        <path d="M290 140l-14-28" stroke="url(#hero-frame)" strokeWidth="12" />
      </g>
      <g transform="rotate(-48 312 178)">
        <rect x="270" y="164" width="92" height="30" rx="9" fill="#1d1d1f" />
        <rect x="276" y="170" width="58" height="18" rx="5" fill="#30d158" />
        <rect x="362" y="172" width="7" height="14" rx="2" fill="#1d1d1f" />
      </g>
    </svg>
  );
}

export function RoleIcon({ kind }: { kind: "operation" | "maintenance" | "client" | "admin" }) {
  const paths = {
    operation: "M4 20V10M10 20V4M16 20v-7M22 20V8",
    maintenance:
      "M14.5 5.5a4.5 4.5 0 0 0-5.9 5.9L3 17l4 4 5.6-5.6a4.5 4.5 0 0 0 5.9-5.9l-2.7 2.7-2.6-.6-.6-2.6z",
    client: "M4 20h16M6 20V9l6-5 6 5v11M10 20v-5h4v5",
    admin: "M12 3l8 3v6c0 4.5-3.4 8.1-8 9-4.6-.9-8-4.5-8-9V6zM9 12l2 2 4-4",
  };
  return (
    <svg className="role-icon" viewBox="0 0 24 24" aria-hidden="true" focusable="false">
      <path
        d={paths[kind]}
        fill="none"
        stroke="currentColor"
        strokeWidth="1.8"
        strokeLinecap="round"
        strokeLinejoin="round"
      />
    </svg>
  );
}
