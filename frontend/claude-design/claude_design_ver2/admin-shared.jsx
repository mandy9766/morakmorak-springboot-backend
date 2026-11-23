/* admin-shared.jsx — Sidebar, top bar, table primitives.
   Exposes window.{ AdminShell, AdminTopBar, AdmIcon, AdminAvatar, AdminPagi,
                    AdminPill, AdmI }
*/
const { useState } = React;

const AdmI = {
  Dashboard: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><rect x="3" y="3" width="7" height="9" rx="1.5"/><rect x="14" y="3" width="7" height="5" rx="1.5"/><rect x="14" y="12" width="7" height="9" rx="1.5"/><rect x="3" y="16" width="7" height="5" rx="1.5"/></svg>,
  User:      (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>,
  Post:      (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><rect x="3" y="3" width="18" height="18" rx="2"/><line x1="3" y1="9" x2="21" y2="9"/></svg>,
  Report:    (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="4" y1="22" x2="4" y2="15"/><path d="M4 15a5 5 0 0 1 5-5h6a5 5 0 0 1 0 10H9"/></svg>,
  Auction:   (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m14 12-8.5 8.5a2.12 2.12 0 0 1-3-3L11 9"/><path d="m15 13 6-6"/><path d="m9 7 6-6"/><path d="m21 7-6 6"/></svg>,
  Payment:   (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><rect x="2" y="6" width="20" height="12" rx="2"/><line x1="2" y1="11" x2="22" y2="11"/></svg>,
  Notice:    (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M3 11l18-5v12L3 14z"/><path d="M11.6 16.8a3 3 0 1 1-5.8-1.6"/></svg>,
  Search:    (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>,
  X:         (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="18" y1="6" x2="6" y2="18"/><line x1="6" y1="6" x2="18" y2="18"/></svg>,
  Caret:     (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6"/></svg>,
  ArrowL:    (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="19" y1="12" x2="5" y2="12"/><polyline points="12 19 5 12 12 5"/></svg>,
  Up:        (p) => <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="18 15 12 9 6 15"/></svg>,
  Down:      (p) => <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="6 9 12 15 18 9"/></svg>,
  EmptyBox:  (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M21 16V8a2 2 0 0 0-1-1.73l-7-4a2 2 0 0 0-2 0l-7 4A2 2 0 0 0 3 8v8a2 2 0 0 0 1 1.73l7 4a2 2 0 0 0 2 0l7-4A2 2 0 0 0 21 16z"/></svg>,
  Plus:      (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="5" x2="12" y2="19"/><line x1="5" y1="12" x2="19" y2="12"/></svg>,
  Trash:     (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="3 6 5 6 21 6"/><path d="M19 6l-2 14a2 2 0 0 1-2 2H9a2 2 0 0 1-2-2L5 6"/></svg>,
};

const NAV_ITEMS = [
  { id: "dashboard", label: "대시보드", href: "AdminDashboard.html", icon: "Dashboard", group: "운영" },
  { id: "members",   label: "회원 관리", href: "AdminMembers.html",   icon: "User",      group: "운영" },
  { id: "posts",     label: "게시글 관리", href: "AdminPosts.html",  icon: "Post",      group: "운영" },
  { id: "auctions",  label: "경매 관리", href: "AdminAuctions.html",  icon: "Auction",   group: "운영" },
  { id: "payments",  label: "결제 관리", href: "AdminPayments.html",  icon: "Payment",   group: "운영" },
  { id: "reports",   label: "신고 관리", href: "AdminReports.html",   icon: "Report",    group: "안전" },
  { id: "notices",   label: "공지사항",   href: "AdminNotices.html",   icon: "Notice",    group: "안전" },
];

function AdminShell({ active, children }) {
  const groups = {};
  for (const it of NAV_ITEMS) {
    if (!groups[it.group]) groups[it.group] = [];
    groups[it.group].push(it);
  }
  // Pending reports badge from ADMIN_REPORTS
  const pendingReports = (window.ADMIN_REPORTS || []).filter(r => r.status === "PENDING").length;

  return (
    <div className="adm-shell">
      <aside className="adm-side">
        <div className="adm-side__brand">
          <div className="adm-side__brand-mark">경</div>
          <span>경매나눔</span>
          <span className="adm-side__brand-tag">ADMIN</span>
        </div>
        {Object.entries(groups).map(([g, items]) => (
          <div key={g}>
            <div className="adm-side__section">{g}</div>
            <nav className="adm-nav">
              {items.map((it) => {
                const Icon = AdmI[it.icon];
                const isActive = active === it.id;
                const badge = it.id === "reports" && pendingReports > 0 ? pendingReports : null;
                return (
                  <a key={it.id} href={it.href}
                    className={`adm-nav__item ${isActive ? "adm-nav__item--active" : ""}`}>
                    <Icon className="adm-nav__icon" />
                    <span>{it.label}</span>
                    {badge && <span className="adm-nav__badge">{badge}</span>}
                  </a>
                );
              })}
            </nav>
          </div>
        ))}
        <div className="adm-side__foot">
          <div className="adm-side__avatar">A</div>
          <div style={{ minWidth: 0 }}>
            <div className="adm-side__user-name">관리자</div>
            <div className="adm-side__user-role">admin@gyeongmae.kr</div>
          </div>
        </div>
      </aside>
      <main className="adm-main">{children}</main>
    </div>
  );
}

function AdminTopBar({ breadcrumb, title, search, onSearch, right }) {
  return (
    <header className="adm-topbar">
      <div>
        {breadcrumb && <div className="adm-topbar__bread">{breadcrumb}</div>}
        <h1 className="adm-topbar__title">{title}</h1>
      </div>
      <div className="adm-topbar__right">
        {search != null && (
          <div className="adm-topbar__search">
            <AdmI.Search />
            <input
              type="text"
              value={search}
              onChange={(e) => onSearch(e.target.value)}
              placeholder="검색 (닉네임, 제목, ID...)"
            />
          </div>
        )}
        {right}
      </div>
    </header>
  );
}

function AdminPagi({ total, page, pageSize, onPage }) {
  const totalPages = Math.max(1, Math.ceil(total / pageSize));
  const pages = Array.from({ length: totalPages }, (_, i) => i + 1);
  const start = (page - 1) * pageSize + 1;
  const end = Math.min(total, page * pageSize);
  return (
    <div className="adm-pagi">
      <span>총 {total.toLocaleString()}건 중 <strong style={{ color: "var(--color-ink)" }}>{start}–{end}</strong></span>
      <div className="adm-pagi__ctrls">
        <button className="adm-pagi__btn" disabled={page <= 1} onClick={() => onPage(page - 1)}>←</button>
        {pages.slice(0, 5).map((p) => (
          <button key={p}
            className={`adm-pagi__btn ${p === page ? "adm-pagi__btn--active" : ""}`}
            onClick={() => onPage(p)}>
            {p}
          </button>
        ))}
        {totalPages > 5 && <span style={{ alignSelf: "center", padding: "0 4px" }}>…</span>}
        <button className="adm-pagi__btn" disabled={page >= totalPages} onClick={() => onPage(page + 1)}>→</button>
      </div>
    </div>
  );
}

function AdminAvatar({ name, lg, paletteIdx }) {
  const palettes = [
    ["#e8b896", "#2a1a0c"],
    ["#a8d4e8", "#1a3a4a"],
    ["#a8d4a8", "#1a3d1d"],
    ["#f4d99c", "#5a4626"],
    ["#d8b89a", "#3d2817"],
    ["#e8a8a8", "#5a2828"],
  ];
  const s = paletteIdx != null ? paletteIdx :
    (name || "").split("").reduce((a, c) => a + c.charCodeAt(0), 0);
  const [bg, ink] = palettes[s % palettes.length];
  return (
    <div className={`adm-avatar ${lg ? "adm-avatar--lg" : ""}`} style={{ background: bg, color: ink }}>
      {(name || "?").charAt(0)}
    </div>
  );
}

function AdminPill({ kind, children }) {
  return <span className={`adm-pill adm-pill--${kind}`}>{children}</span>;
}

Object.assign(window, { AdminShell, AdminTopBar, AdminPagi, AdminAvatar, AdminPill, AdmI });
