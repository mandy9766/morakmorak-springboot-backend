/* mypage-shared.jsx — Shared components for S27~S38.
   Exposes window.{ Avatar, TempMeter, TempBadge, StatStrip, MenuRow,
                    PillTabs, EmptyState, ListRow,
                    StatusPill, TradePill, MPI }
*/
const { useState } = React;

/* ---------- Icons ---------- */
const MPI = {
  Back:   (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Caret:  (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6" /></svg>,
  Check:  (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="20 6 9 17 4 12" /></svg>,
  CheckBig:  (p) => <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="20 6 9 17 4 12" /></svg>,
  Thermo: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4 4 0 1 0 5 0z" /></svg>,
  Edit:   (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" /><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" /></svg>,
  Camera: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" /><circle cx="12" cy="13" r="4" /></svg>,
  Heart:  (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
  EmptyBox: (p) => <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z" /><polyline points="3.27 6.96 12 12.01 20.73 6.96" /><line x1="12" y1="22.08" x2="12" y2="12" /></svg>,
  Alert:  (p) => <svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" /><line x1="12" y1="9" x2="12" y2="13" /><line x1="12" y1="17" x2="12.01" y2="17" /></svg>,
  Send:   (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" /></svg>,
  Plus:   (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="5" x2="12" y2="19" /><line x1="5" y1="12" x2="19" y2="12" /></svg>,
};

/* ---------- Avatar ---------- */
/* Render a circular colored avatar with the first character of a name. */
const AVATAR_PALETTES = [
  ["#e8b896", "#2a1a0c"],  // 1
  ["#a8d4e8", "#1a3a4a"],  // 2
  ["#a8d4a8", "#1a3d1d"],  // 3
  ["#f4d99c", "#5a4626"],  // 4
  ["#d8b89a", "#3d2817"],  // 5
  ["#e8a8a8", "#5a2828"],  // 6
];
function avatarColors(seed) {
  const s = typeof seed === "string"
    ? seed.split("").reduce((a, c) => a + c.charCodeAt(0), 0)
    : (seed || 0);
  return AVATAR_PALETTES[s % AVATAR_PALETTES.length];
}
function Avatar({ name, size = "md", paletteIdx, className }) {
  const [bg, ink] = paletteIdx != null
    ? AVATAR_PALETTES[paletteIdx % AVATAR_PALETTES.length]
    : avatarColors(name);
  const initial = (name || "").charAt(0) || "?";
  const cls = size === "lg" ? "profile-hero__avatar profile-hero__avatar--lg" :
              size === "md" ? "profile-hero__avatar" :
              size === "sm" ? "tc-recipient__avatar" :
              size === "xs" ? "thanks-card__avatar" :
              "profile-hero__avatar";
  return (
    <div className={`${cls} ${className || ""}`} style={{ background: bg, color: ink }}>
      {initial}
    </div>
  );
}

/* ---------- Temperature meter ---------- */
function TempMeter({ value, delta, compact }) {
  // 0~99°C → 0~100% on the bar. Marker position.
  const pct = Math.max(0, Math.min(99, value)) / 99 * 100;
  return (
    <div className="temp-meter">
      {!compact && (
        <div className="temp-meter__head">
          <span className="temp-meter__label">매너 온도</span>
          {typeof delta === "number" && delta !== 0 && (
            <span className={`temp-meter__delta ${delta < 0 ? "temp-meter__delta--down" : ""}`}>
              {delta > 0 ? "▲" : "▼"} {Math.abs(delta).toFixed(1)}°C
            </span>
          )}
        </div>
      )}
      <div style={{ display: "flex", alignItems: "baseline", gap: 6 }}>
        <span className="temp-meter__value">{value.toFixed(1)}</span>
        <span className="temp-meter__value-unit">°C</span>
      </div>
      <div className="temp-meter__bar">
        <div className="temp-meter__marker" style={{ left: `${pct}%` }} />
      </div>
      <div className="temp-meter__ticks">
        <span>0°</span>
        <span>36.5°</span>
        <span>99°</span>
      </div>
    </div>
  );
}

/* ---------- Stat strip ---------- */
function StatStrip({ items }) {
  return (
    <div className="stat-strip">
      {items.map((it, i) => (
        <button key={i} className="stat-strip__item" onClick={it.onClick}>
          <div className="stat-strip__value">{it.value}</div>
          <div className="stat-strip__label">{it.label}</div>
        </button>
      ))}
    </div>
  );
}

/* ---------- Menu row ---------- */
function MenuRow({ label, count, badge, danger, href, onClick }) {
  const className = `menu-row ${danger ? "menu-row--danger" : ""}`;
  const inner = (
    <>
      <span className="menu-row__label">{label}</span>
      {badge === "new" && <span className="menu-row__badge">N</span>}
      {count != null && count > 0 && <span className="menu-row__count">{count}</span>}
      <span className="menu-row__caret"><MPI.Caret /></span>
    </>
  );
  if (href) {
    return <a className={className} href={href}>{inner}</a>;
  }
  return <button className={className} onClick={onClick} type="button">{inner}</button>;
}

/* ---------- Pill tabs ---------- */
function PillTabs({ value, onChange, options }) {
  return (
    <div className="pill-tabs">
      {options.map((o) => (
        <button
          key={o.value}
          className={`pill-tabs__btn ${value === o.value ? "pill-tabs__btn--active" : ""}`}
          onClick={() => onChange(o.value)}
          type="button"
        >
          <span>{o.label}</span>
          {o.count != null && <span className="pill-tabs__count">{o.count}</span>}
        </button>
      ))}
    </div>
  );
}

/* ---------- Status pills ---------- */
const STATUS_TONE = {
  WINNING: ["pill-status--winning", "최고 입찰 중"],
  OUTBID:  ["pill-status--outbid", "다른 입찰자 우세"],
  WON:     ["pill-status--won", "낙찰"],
  LOST:    ["pill-status--lost", "유찰"],
  PAID:    ["pill-status--paid", "결제 완료"],
  FAILED:  ["pill-status--failed", "결제 실패"],
  CANCELED:["pill-status--canceled", "취소됨"],
  COMPLETED:["pill-status--completed", "거래 완료"],
  IN_TRADE:["pill-status--in-trade", "거래 진행"],
  OPEN:    ["pill-status--open", "거래 가능"],
  RESERVED:["pill-status--reserved", "예약중"],
};
function StatusPill({ status, label }) {
  const [cls, defaultLabel] = STATUS_TONE[status] || ["pill-status--lost", status];
  return <span className={`pill-status ${cls}`}>{label ?? defaultLabel}</span>;
}
function TradePill({ tradeType }) {
  return tradeType === "DONATION"
    ? <span className="pill-trade pill-trade--donation">나눔</span>
    : <span className="pill-trade pill-trade--auction">경매</span>;
}

/* ---------- Generic list row ---------- */
function ListRow({ thumb, badges, title, sub, right, href, onClick, dim, overlay }) {
  const props = {
    className: `list-row ${dim ? "list-row--dim" : ""}`,
  };
  if (href) props.href = href; else props.onClick = onClick;
  const Tag = href ? "a" : "div";
  return (
    <Tag {...props}>
      <div className="list-row__thumb">
        {thumb}
        {overlay && <div className="list-row__thumb-overlay">{overlay}</div>}
      </div>
      <div className="list-row__body">
        {badges && <div className="list-row__head">{badges}</div>}
        <div className="list-row__title">{title}</div>
        {sub && <div className="list-row__sub">{sub}</div>}
      </div>
      {right && <div className="list-row__right">{right}</div>}
    </Tag>
  );
}

/* ---------- Empty state ---------- */
function EmptyState({ icon, title, desc, action, actionHref, onAction }) {
  return (
    <div className="mp-empty">
      <div className="mp-empty__icon">{icon || <MPI.EmptyBox />}</div>
      <div className="mp-empty__title">{title}</div>
      {desc && <div className="mp-empty__desc">{desc}</div>}
      {action && (
        actionHref
          ? <a className="mp-empty__btn" href={actionHref}>{action}</a>
          : <button className="mp-empty__btn" onClick={onAction}>{action}</button>
      )}
    </div>
  );
}

Object.assign(window, {
  Avatar, TempMeter, StatStrip, MenuRow, PillTabs,
  StatusPill, TradePill, ListRow, EmptyState, MPI,
});
