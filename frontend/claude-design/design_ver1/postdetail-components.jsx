/* postdetail-components.jsx — Components for S05 Post Detail.
   Uses window.{getPostDetail, BIDDERS, formatPriceWon, formatAbsTime, formatCountdownLong, thumbBigSvg, formatRelative}
   Exposes: TopBar, Gallery, SellerCard, AuctionPriceCard, DonationStrip, BidList, ActionBar, MoreSheet
*/

const { useState, useRef, useEffect } = React;

/* ---------- Icons ---------- */
const DI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Share: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="18" cy="5" r="3" /><circle cx="6" cy="12" r="3" /><circle cx="18" cy="19" r="3" /><line x1="8.59" y1="13.51" x2="15.42" y2="17.49" /><line x1="15.41" y1="6.51" x2="8.59" y2="10.49" /></svg>,
  More: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="5" r="1.2" fill="currentColor" /><circle cx="12" cy="12" r="1.2" fill="currentColor" /><circle cx="12" cy="19" r="1.2" fill="currentColor" /></svg>,
  Home: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" /><polyline points="9 22 9 12 15 12 15 22" /></svg>,
  Heart: ({ filled, ...p }) => <svg width="22" height="22" viewBox="0 0 24 24" fill={filled ? "currentColor" : "none"} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
  Eye: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" /></svg>,
  HeartSmall: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
  Clock: (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="12" r="10" /><polyline points="12 6 12 12 16 14" /></svg>,
  Gavel: (p) => <svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m14 13-7.5 7.5a2.121 2.121 0 0 1-3-3L11 10" /><path d="m16 16 6-6" /><path d="m8 8 6-6" /><path d="m9 7 8 8" /><path d="m21 11-8-8" /></svg>,
  Left: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Right: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6" /></svg>,
};

const STATUS_LABEL = {
  OPEN: "거래가능",
  RESERVED: "예약중",
  IN_TRADE: "거래중",
  COMPLETED: "거래완료",
  SOLD: "낙찰완료",
  CANCELED: "취소됨",
  FAILED: "유찰",
};
const STATUS_GALLERY_OVERLAY = {
  RESERVED: "예약중",
  IN_TRADE: "거래중",
  COMPLETED: "거래완료",
  SOLD: "낙찰완료",
  CANCELED: "취소된 글",
  FAILED: "유찰",
};

function StatusBadge({ status }) {
  const cls = {
    OPEN: "b-status b-status--open",
    RESERVED: "b-status b-status--reserved",
    IN_TRADE: "b-status b-status--in-trade",
    COMPLETED: "b-status b-status--completed",
    SOLD: "b-status b-status--completed",
    CANCELED: "b-status b-status--canceled",
    FAILED: "b-status b-status--canceled",
  }[status] || "b-status b-status--open";
  return <span className={cls}>{STATUS_LABEL[status] || status}</span>;
}

/* ---------- Top bar ---------- */
function TopBar({ title, transparent, onBack, onShare, onMore, onHome }) {
  return (
    <header className={`topbar ${transparent ? "topbar--overlay" : ""}`}>
      <button className="iconbtn" onClick={onBack} aria-label="뒤로 가기"><DI.Back /></button>
      <div className="topbar__title">{transparent ? "" : title}</div>
      <div className="iconbtn__group">
        {onHome && <button className="iconbtn" onClick={onHome} aria-label="홈"><DI.Home /></button>}
        <button className="iconbtn" onClick={onShare} aria-label="공유"><DI.Share /></button>
        <button className="iconbtn" onClick={onMore} aria-label="더보기"><DI.More /></button>
      </div>
    </header>
  );
}

/* ---------- Gallery ---------- */
function Gallery({ images, status }) {
  const [idx, setIdx] = useState(0);
  const startX = useRef(null);
  const total = images.length;
  const overlay = STATUS_GALLERY_OVERLAY[status];

  function onTouchStart(e) {
    startX.current = e.touches[0].clientX;
  }
  function onTouchEnd(e) {
    if (startX.current == null) return;
    const dx = e.changedTouches[0].clientX - startX.current;
    if (dx > 36 && idx > 0) setIdx(idx - 1);
    else if (dx < -36 && idx < total - 1) setIdx(idx + 1);
    startX.current = null;
  }

  return (
    <div className="gallery" onTouchStart={onTouchStart} onTouchEnd={onTouchEnd}>
      <div className="gallery__track" style={{ transform: `translateX(-${idx * 100}%)` }}>
        {images.map((img, i) => (
          <div className="gallery__slide" key={i}>
            {window.thumbBigSvg(img.palette, img.variant, i)}
          </div>
        ))}
      </div>

      {overlay && (
        <div className="gallery__status-overlay">
          <span>{overlay}</span>
        </div>
      )}

      {total > 1 && (
        <>
          <button
            className="gallery__arrow gallery__arrow--left"
            onClick={() => setIdx((i) => Math.max(0, i - 1))}
            disabled={idx === 0}
            aria-label="이전 이미지"
          ><DI.Left /></button>
          <button
            className="gallery__arrow gallery__arrow--right"
            onClick={() => setIdx((i) => Math.min(total - 1, i + 1))}
            disabled={idx === total - 1}
            aria-label="다음 이미지"
          ><DI.Right /></button>
          <div className="gallery__indicator">{idx + 1} / {total}</div>
          <div className="gallery__dots">
            {images.map((_, i) => (
              <div key={i} className={`gallery__dot ${i === idx ? "gallery__dot--active" : ""}`} />
            ))}
          </div>
        </>
      )}
    </div>
  );
}

/* ---------- Seller card ---------- */
function SellerCard({ seller }) {
  const t = seller.temperature;
  // map 0~99 onto bar width; default starts at 36.5
  const widthPct = Math.max(8, Math.min(100, ((t - 25) / (75 - 25)) * 100));
  const valueClass =
    t >= 50 ? "temperature__value--hot" :
    t >= 40 ? "temperature__value--warm" :
    t >= 36 ? "" : "temperature__value--cold";
  const initial = seller.nickname.charAt(0);
  return (
    <div className="seller">
      <div className="seller__avatar">{initial}</div>
      <div className="seller__info">
        <div className="seller__name">{seller.nickname}</div>
        <div className="seller__region">{seller.regionShort} · 거래 {seller.tradeCount}회</div>
      </div>
      <div className="temperature">
        <div className={`temperature__value ${valueClass}`}>{t.toFixed(1)}°C</div>
        <div className="temperature__bar"><div className="temperature__bar-fill" style={{ width: widthPct + "%" }} /></div>
        <div className="temperature__label">매너 온도</div>
      </div>
    </div>
  );
}

/* ---------- Description + meta ---------- */
function DetailBody({ post }) {
  const tradeBadgeCls = post.tradeType === "DONATION" ? "b-trade b-trade--donation" : "b-trade b-trade--auction";
  return (
    <div className="detail-section">
      <div className="detail-badges">
        <span className={tradeBadgeCls}>{post.tradeType === "DONATION" ? "나눔" : "경매"}</span>
        <StatusBadge status={post.status} />
        <span style={{ fontSize: 12, color: "var(--color-mute)" }}>· {post.category}</span>
      </div>
      <h1 className="detail-title">{post.title}</h1>
      <div className="detail-meta">
        <span>{post.region}</span>
        <span className="detail-meta__dot" />
        <span>{window.formatRelative(post.createdAt)}</span>
      </div>
      <p className="detail-description">{post.description}</p>
      <div className="detail-stats">
        <span className="detail-stats__item"><DI.Eye /><span>조회 {post.viewCount}</span></span>
        <span className="detail-stats__item"><DI.HeartSmall /><span>관심 {post.favoriteCount}</span></span>
        {post.tradeType === "AUCTION" && (
          <span className="detail-stats__item"><DI.Gavel /><span>입찰 {post.bidCount}</span></span>
        )}
      </div>
    </div>
  );
}

/* ---------- Live tick hook ---------- */
function useTick(active) {
  const [, setN] = useState(0);
  useEffect(() => {
    if (!active) return;
    const id = setInterval(() => setN((n) => n + 1), 1000);
    return () => clearInterval(id);
  }, [active]);
}

/* ---------- Auction price card ---------- */
function AuctionPriceCard({ post }) {
  const isLive = post.status === "OPEN" && post.auctionEndAt;
  useTick(isLive);
  const cd = window.formatCountdownLong(post.auctionEndAt);
  return (
    <div className="auction-card">
      <div className="auction-card__countdown-row">
        <span className={`auction-card__countdown ${cd.urgent ? "auction-card__countdown--urgent" : ""}`}>
          <DI.Clock />
          <span>{cd.text}</span>
        </span>
        <span className="auction-card__end">마감 {window.formatAbsTime(post.auctionEndAt)}</span>
      </div>
      <div className="auction-card__grid">
        <div className="price-tile price-tile--accent">
          <div className="price-tile__label">현재가</div>
          <div className="price-tile__value">{window.formatPriceWon(post.currentPrice)}</div>
          <div className="price-tile__sub">시작가 {window.formatPriceWon(post.startPrice)}</div>
        </div>
        <div className="price-tile">
          <div className="price-tile__label">즉시구매</div>
          <div className="price-tile__value">
            {post.buyNowPrice ? window.formatPriceWon(post.buyNowPrice) : "—"}
          </div>
          <div className="price-tile__sub">
            {post.buyNowPrice ? `최소 입찰 +${post.minBidIncrement.toLocaleString()}원` : "즉시구매 없음"}
          </div>
        </div>
      </div>
    </div>
  );
}

/* ---------- Donation strip ---------- */
function DonationStrip({ post, onSeeApplicants }) {
  return (
    <div className="donation-strip">
      <div className="donation-strip__text">
        <span className="donation-strip__label">신청 현황</span>
        <span className="donation-strip__count">
          현재 <strong>{post.applicationCount}명</strong>이 신청했어요
        </span>
      </div>
      <button className="donation-strip__link" onClick={onSeeApplicants}>대기열 보기</button>
    </div>
  );
}

/* ---------- Bid list ---------- */
function BidList({ bidders, onSeeAll }) {
  const top = bidders.slice(0, 3);
  return (
    <div className="bid-list detail-section" style={{ padding: "16px 0" }}>
      <div className="bid-list__header">
        <span className="bid-list__title">입찰 내역</span>
        <button className="bid-list__see" onClick={onSeeAll}>전체 보기 ({bidders.length})</button>
      </div>
      {top.map((b) => (
        <div key={b.rank} className={`bid-row ${b.rank === 1 ? "bid-row--top" : ""}`}>
          <span className="bid-row__rank">{b.rank}</span>
          <span className="bid-row__name">{b.name}</span>
          <span className="bid-row__price">{window.formatPriceWon(b.price)}</span>
          <span className="bid-row__time">{window.formatRelative(b.time)}</span>
        </div>
      ))}
    </div>
  );
}

/* ---------- Action bar ---------- */
function ActionBar({ post, perspective, isFavorite, onToggleFavorite, onPrimary, onSecondary, onChat }) {
  const isAuction = post.tradeType === "AUCTION";
  const ended = isAuction && post.status === "OPEN" &&
    new Date(post.auctionEndAt).getTime() <= Date.now();
  const closed = ["COMPLETED", "SOLD", "CANCELED", "FAILED"].includes(post.status) || ended;

  if (perspective === "owner") {
    return (
      <div className="action-bar action-bar--owner">
        <button className="action-bar__heart" onClick={onSecondary} aria-label="수정">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" /><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" /></svg>
        </button>
        <button className="action-bar__btn action-bar__btn--secondary" onClick={onChat}>
          채팅 {(post.tradeType === "DONATION" ? post.applicationCount : post.bidCount) || 0}
        </button>
        <button className="action-bar__btn action-bar__btn--ink" onClick={onPrimary}>
          {isAuction ? "낙찰자 선택" : "신청자 선택"}
        </button>
      </div>
    );
  }

  // Buyer / visitor perspective
  const heartCls = `action-bar__heart ${isFavorite ? "action-bar__heart--active" : ""}`;
  return (
    <div className="action-bar">
      <button className={heartCls} onClick={onToggleFavorite} aria-label={isFavorite ? "찜 취소" : "찜하기"}>
        <DI.Heart filled={isFavorite} />
      </button>
      <div className="action-bar__divider" />
      {isAuction ? (
        <>
          <div className="action-bar__pricecol">
            <span className="action-bar__pricelabel">현재가</span>
            <span className="action-bar__price">{window.formatPriceWon(post.currentPrice)}</span>
          </div>
          {!closed && post.buyNowPrice && (
            <button className="action-bar__btn action-bar__btn--secondary" onClick={onSecondary}>
              즉시구매
            </button>
          )}
          <button
            className="action-bar__btn action-bar__btn--primary"
            onClick={onPrimary}
            aria-disabled={closed}
            disabled={closed}
          >
            {closed ? "종료됨" : "입찰하기"}
          </button>
        </>
      ) : (
        <button
          className="action-bar__btn action-bar__btn--primary"
          onClick={onPrimary}
          aria-disabled={closed}
          disabled={closed}
          style={{ flex: 1 }}
        >
          {closed ? "마감된 나눔" : "나눔 신청하기"}
        </button>
      )}
    </div>
  );
}

/* ---------- More sheet ---------- */
function MoreSheet({ perspective, onClose, onAction }) {
  const items = perspective === "owner"
    ? [
        { id: "edit", label: "게시글 수정" },
        { id: "sold-out", label: "거래완료로 변경" },
        { id: "delete", label: "삭제하기", danger: true },
      ]
    : [
        { id: "report", label: "신고하기", danger: true },
        { id: "hide", label: "이 게시글 숨기기" },
        { id: "copy-link", label: "링크 복사" },
      ];
  return (
    <div className="menu-backdrop" onClick={onClose}>
      <div className="menu-sheet" onClick={(e) => e.stopPropagation()}>
        <div className="menu-handle" />
        {items.map((it) => (
          <button
            key={it.id}
            className={`menu-item ${it.danger ? "menu-item--danger" : ""}`}
            onClick={() => { onAction(it.id); onClose(); }}
          >
            {it.label}
          </button>
        ))}
      </div>
    </div>
  );
}

/* expose */
Object.assign(window, {
  TopBar, Gallery, SellerCard, DetailBody,
  AuctionPriceCard, DonationStrip, BidList, ActionBar, MoreSheet,
});
