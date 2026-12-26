export function LogoMark({ size = 34 }) {
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" aria-hidden="true">
      <defs>
        <linearGradient id="kb-g" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#8dbbff" />
          <stop offset="1" stopColor="#3976ef" />
        </linearGradient>
      </defs>
      <rect width="64" height="64" rx="17" fill="#101e38" stroke="rgba(77,141,255,.5)" />
      <circle cx="31" cy="33" r="17" fill="none" stroke="url(#kb-g)" strokeWidth="4" />
      <path d="M18 26c8 4 18 4 26 0M18 40c8-4 18-4 26 0" fill="none" stroke="url(#kb-g)" strokeWidth="3" strokeLinecap="round" />
      <circle cx="47" cy="16" r="5.5" fill="url(#kb-g)" />
    </svg>
  );
}

export default function Logo({ size = 34 }) {
  return (
    <span className="logo" aria-label="Krikbuzz Live">
      <LogoMark size={size} />
      <span className="logo-word">
        Krikbuzz<span className="logo-live"><i className="dot pulse" />LIVE</span>
      </span>
    </span>
  );
}
