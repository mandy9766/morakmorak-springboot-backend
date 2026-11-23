/* main-components.jsx — Layout, list, and overlay components for Main.html.
   Components exposed to window:
     Header, BottomTabBar, SearchBar, FilterRow, TypeTabs,
     SortTabs, DonationCard, AuctionCard, PostCardSkeleton, LoginWall, EmptyState, ErrorState
*/
const { useState, useRef, useEffect } = React;

/* ---------- Inline icon set ---------- */
const I = {
  Bell: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9" /><path d="M13.73 21a2 2 0 0 1-3.46 0" /></svg>,
  User: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" /><circle cx="12" cy="7" r="4" /></svg>,
  Search: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="11" cy="11" r="8" /><line x1="21" y1="21" x2="16.65" y2="16.65" /></svg>,
  X: (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>,
  Caret: (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="6 9 12 15 18 9" /></svg>,
  Heart: ({ filled, ...p }) => <svg width="20" height="20" viewBox="0 0 24 24" fill={filled ? "currentColor" : "none"} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
  Eye: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></svg>,
  Users: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M17 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" /><path d="M23 21v-2a4 4 0 0 0-3-3.87" /><path d="M16 3.13a4 4 0 0 1 0 7.75" /></svg>,
  Gavel: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m14 13-7.5 7.5a2.121 2.121 0 0 1-3-3L11 10" /><path d="m16 16 6-6" /><path d="m8 8 6-6" /><path d="m9 7 8 8" /><path d="m21 11-8-8" /></svg>,
  HeartSmall: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
  Home: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /><polyline points="9 22 9 12 15 12 15 22" /></svg>,
  Chat: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z" /></svg>,
  Plus: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="5" x2="12" y2="19" /><line x1="5" y1="12" x2="19" y2="12" /></svg>,
  UserTab: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" /><circle cx="12" cy="7" r="4" /></svg>,
  Clock: (p) => <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="12" r="10" /><polyline points="12 6 12 12 16 14" /></svg>
};

/* ---------- Status badge label ---------- */
const STATUS_LABEL = {
  OPEN: "거래가능",
  RESERVED: "예약중",
  IN_TRADE: "거래중",
  COMPLETED: "거래완료",
  CANCELED: "취소됨",
  SOLD: "판매완료",
  FAILED: "유찰"
};

function StatusBadge({ status }) {
  const cls = {
    OPEN: "b-status b-status--open",
    RESERVED: "b-status b-status--reserved",
    IN_TRADE: "b-status b-status--in-trade",
    COMPLETED: "b-status b-status--completed",
    SOLD: "b-status b-status--completed",
    CANCELED: "b-status b-status--canceled",
    FAILED: "b-status b-status--canceled"
  }[status] || "b-status b-status--open";
  return <span className={cls}>{STATUS_LABEL[status] || status}</span>;
}

/* ---------- Header ---------- */
function Header({ loggedIn, unreadCount, onLogin, onNotifications, onProfile }) {
  return (
    <header className="app-header">
      <a className="app-header__brand" href="#" onClick={(e) => e.preventDefault()}>
        <span>나눔터</span>
      </a>
      <div className="app-header__actions">
        {loggedIn ?
        <>
            <button className="icon-btn" aria-label="알림" onClick={onNotifications}>
              <I.Bell />
              {unreadCount > 0 && (
            unreadCount > 9 ?
            <span className="icon-btn__badge">9+</span> :
            <span className="icon-btn__badge">{unreadCount}</span>)
            }
            </button>
            <button className="icon-btn" aria-label="마이페이지" onClick={onProfile}><I.User /></button>
          </> :

        <a className="btn-login-mini" href="Login.html">로그인</a>
        }
      </div>
    </header>);

}

/* ---------- SearchBar ---------- */
function SearchBar({ value, onChange, onSubmit }) {
  return (
    <div className="search-input-wrap">
      <span className="search-icon"><I.Search /></span>
      <input
        type="search"
        className="search-input"
        placeholder="찾는 물건을 검색해 보세요"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        onKeyDown={(e) => {if (e.key === "Enter") onSubmit();}}
        enterKeyHint="search" />
      
      {value &&
      <button className="search-clear" aria-label="검색어 지우기" onClick={() => onChange("")}>
          <I.X />
        </button>
      }
    </div>);

}

/* ---------- TypeTabs (전체 / 나눔 / 경매) ---------- */
function TypeTabs({ value, onChange }) {
  const opts = [
  { id: "ALL", label: "전체" },
  { id: "DONATION", label: "나눔" },
  { id: "AUCTION", label: "경매" }];

  return (
    <div className="type-tabs" role="tablist">
      {opts.map((o) =>
      <button
        key={o.id}
        role="tab"
        aria-selected={value === o.id}
        className={`type-tabs__btn ${value === o.id ? "type-tabs__btn--active" : ""}`}
        onClick={() => onChange(o.id)}>
        
          {o.label}
        </button>
      )}
    </div>);

}

/* ---------- FilterChip with dropdown ---------- */
function FilterChip({ label, value, options, onChange }) {
  const [open, setOpen] = useState(false);
  const ref = useRef(null);
  useEffect(() => {
    if (!open) return;
    const close = (e) => {if (!ref.current?.contains(e.target)) setOpen(false);};
    document.addEventListener("mousedown", close);
    return () => document.removeEventListener("mousedown", close);
  }, [open]);

  const active = value && value !== "전체";
  return (
    <div ref={ref} style={{ position: "relative" }}>
      <button
        type="button"
        className={`filter-chip ${active ? "filter-chip--active" : ""}`}
        onClick={() => setOpen((v) => !v)}
        aria-expanded={open}>
        
        <span>{active ? value : label}</span>
        <span className="filter-chip__caret"><I.Caret /></span>
      </button>
      {open &&
      <div className="dropdown" role="menu">
          {options.map((o) =>
        <button
          key={o}
          role="menuitem"
          className={`dropdown__item ${o === value ? "dropdown__item--active" : ""}`}
          onClick={() => {onChange(o);setOpen(false);}}>
          
              <span>{o}</span>
            </button>
        )}
        </div>
      }
    </div>);

}

function FilterRow({ category, region, onCategory, onRegion }) {
  return (
    <div className="filter-row">
      <FilterChip
        label="카테고리"
        value={category}
        options={window.CATEGORIES}
        onChange={onCategory} />
      
      <FilterChip
        label="지역"
        value={region}
        options={window.REGIONS}
        onChange={onRegion} />
      
    </div>);

}

/* ---------- SortTabs ---------- */
function SortTabs({ value, onChange, options }) {
  return (
    <div className="sort-tabs" role="tablist">
      {options.map((o) =>
      <button
        key={o.id}
        role="tab"
        aria-selected={value === o.id}
        className={`sort-tab ${value === o.id ? "sort-tab--active" : ""}`}
        onClick={() => onChange(o.id)}>
        
          {o.label}
        </button>
      )}
    </div>);

}

/* ---------- Post thumbnail ---------- */
function PostThumb({ post }) {
  const unavailable = ["RESERVED", "IN_TRADE", "COMPLETED", "SOLD", "CANCELED", "FAILED"].includes(post.status);
  const overlayText = {
    RESERVED: "예약중",
    IN_TRADE: "거래중",
    COMPLETED: "거래완료",
    SOLD: "판매완료",
    CANCELED: "취소",
    FAILED: "유찰"
  }[post.status];
  return (
    <div className="post-thumb">
      {window.thumbSvg(post.category, post.postId)}
      {unavailable && overlayText &&
      <div className="post-thumb__status">{overlayText}</div>
      }
    </div>);

}

/* ---------- Heart button ---------- */
function HeartButton({ active, onClick }) {
  const [popping, setPopping] = useState(false);
  const handle = (e) => {
    e.preventDefault();
    e.stopPropagation();
    setPopping(true);
    setTimeout(() => setPopping(false), 280);
    onClick();
  };
  return (
    <button
      type="button"
      className={`heart-btn ${active ? "heart-btn--active" : ""} ${popping ? "heart-btn--pop" : ""}`}
      onClick={handle}
      aria-label={active ? "찜 취소" : "찜하기"}>
      
      <I.Heart filled={active} />
    </button>);

}

/* ---------- DonationCard ---------- */
function DonationCard({ post, isFavorite, onToggleFavorite, onOpen }) {
  return (
    <a
      href="#"
      className={`post-card ${post.status !== "OPEN" ? "post-card--unavailable" : ""}`}
      onClick={(e) => {e.preventDefault();onOpen(post);}}>
      
      <PostThumb post={post} />
      <div className="post-body">
        <div className="post-badges">
          <span className="b-trade b-trade--donation">나눔</span>
          <StatusBadge status={post.status} />
        </div>
        <div className="post-title">{post.title}</div>
        <div className="post-meta">
          <span>{post.region}</span>
          <span className="post-meta__dot" />
          <span>{window.formatRelative(post.createdAt)}</span>
        </div>
        <div className="post-stats">
          <span className="post-stats__item"><I.HeartSmall /><span>{post.favoriteCount}</span></span>
          <span className="post-stats__item"><I.Users /><span>신청 {post.applicationCount}</span></span>
          <span className="post-stats__item"><I.Eye /><span>{post.viewCount}</span></span>
        </div>
      </div>
      <HeartButton active={isFavorite} onClick={() => onToggleFavorite(post)} />
    </a>);

}

/* ---------- AuctionCard (with live countdown) ---------- */
function useTick(active) {
  const [, setN] = useState(0);
  useEffect(() => {
    if (!active) return;
    const id = setInterval(() => setN((n) => n + 1), 1000);
    return () => clearInterval(id);
  }, [active]);
}
function AuctionCard({ post, isFavorite, onToggleFavorite, onOpen }) {
  const isLive = post.status === "OPEN" && post.auctionEndAt;
  useTick(isLive);
  const cd = window.formatCountdown(post.auctionEndAt);

  return (
    <a
      href="#"
      className={`post-card ${post.status !== "OPEN" ? "post-card--unavailable" : ""}`}
      onClick={(e) => {e.preventDefault();onOpen(post);}}>
      
      <PostThumb post={post} />
      <div className="post-body">
        <div className="post-badges">
          <span className="b-trade b-trade--auction">경매</span>
          <StatusBadge status={post.status} />
        </div>
        <div className="post-title">{post.title}</div>
        <div className="post-price-row">
          <span className="price-big">{window.formatPrice(post.currentPrice)}</span>
          {post.buyNowPrice &&
          <span className="price-sub">즉시 <strong>{window.formatPrice(post.buyNowPrice)}</strong></span>
          }
        </div>
        <div className="post-meta" style={{ marginTop: 4 }}>
          {isLive &&
          <span className={`countdown ${cd.urgent ? "countdown--urgent" : ""}`}>
              <I.Clock />
              <span>{cd.text}</span>
            </span>
          }
          {!isLive && post.status === "OPEN" && cd.ended &&
          <span className="countdown">종료</span>
          }
          <span>{post.region}</span>
          <span className="post-meta__dot" />
          <span>{window.formatRelative(post.createdAt)}</span>
        </div>
        <div className="post-stats">
          <span className="post-stats__item"><I.HeartSmall /><span>{post.favoriteCount}</span></span>
          <span className="post-stats__item"><I.Gavel /><span>입찰 {post.bidCount}</span></span>
          <span className="post-stats__item"><I.Eye /><span>{post.viewCount}</span></span>
        </div>
      </div>
      <HeartButton active={isFavorite} onClick={() => onToggleFavorite(post)} />
    </a>);

}

/* ---------- Skeleton ---------- */
function PostCardSkeleton() {
  return (
    <div className="skel-card">
      <div className="skel skel--thumb" />
      <div className="skel-body">
        <div className="skel skel--badge" />
        <div className="skel skel--title" />
        <div className="skel skel--meta" />
        <div className="skel skel--stats" />
      </div>
    </div>);

}

/* ---------- Empty / Error states ---------- */
function EmptyState({ msg }) {
  return <div className="empty">{msg || "표시할 게시글이 없어요."}</div>;
}
function ErrorState({ onRetry }) {
  return (
    <div className="errorbox">
      불러오기에 실패했어요.
      <br />
      <button onClick={onRetry}>다시 시도</button>
    </div>);

}

/* ---------- BottomTabBar ---------- */
function BottomTabBar({ active, onTab, loggedIn }) {
  // tabs that require auth: chat, write, profile
  const handle = (key) => () => {
    if (!loggedIn && key !== "home") {
      onTab("__loginwall__", key);
      return;
    }
    onTab(key);
  };
  return (
    <nav className="bottom-bar">
      <button className={`tab-item ${active === "home" ? "tab-item--active" : ""}`} onClick={handle("home")}>
        <I.Home />
        <span>홈</span>
      </button>
      <button className={`tab-item ${active === "chat" ? "tab-item--active" : ""}`} onClick={handle("chat")}>
        <I.Chat />
        <span>채팅</span>
      </button>
      <button className="tab-item" onClick={handle("write")} aria-label="글쓰기">
        <I.Plus />
        <span>글쓰기</span>
      </button>
      <button className={`tab-item ${active === "profile" ? "tab-item--active" : ""}`} onClick={handle("profile")}>
        <I.UserTab />
        <span>마이</span>
      </button>
    </nav>);

}

/* ---------- LoginWall (bottom sheet) ---------- */
function LoginWall({ action, onClose }) {
  const titles = {
    favorite: "찜하려면 로그인이 필요해요",
    write: "글을 쓰려면 로그인이 필요해요",
    chat: "채팅을 보려면 로그인이 필요해요",
    profile: "마이페이지는 로그인 후 이용할 수 있어요"
  };
  const subtitles = {
    favorite: "마음에 드는 물건을 저장하고 알림으로 받아보세요.",
    write: "나눔글이나 경매글을 등록할 수 있어요.",
    chat: "거래 상대와 실시간으로 대화해 보세요.",
    profile: "내 거래 내역과 매너 온도를 한눈에 확인할 수 있어요."
  };
  return (
    <div className="loginwall-backdrop" onClick={onClose}>
      <div className="loginwall" onClick={(e) => e.stopPropagation()}>
        <h3>{titles[action] || "로그인이 필요해요"}</h3>
        <p>{subtitles[action] || ""}</p>
        <div className="loginwall__actions">
          <button className="btn-ghost" onClick={onClose}>다음에</button>
          <a className="btn-submit" href="Login.html?redirect=main" style={{ textDecoration: "none" }}>
            로그인
          </a>
        </div>
      </div>
    </div>);

}

/* expose */
Object.assign(window, {
  Header, SearchBar, TypeTabs, FilterRow, SortTabs,
  DonationCard, AuctionCard, PostCardSkeleton,
  EmptyState, ErrorState, BottomTabBar, LoginWall
});