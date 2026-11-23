/* auctiondetail-app.jsx — S15 경매 상세 (auction-focused, live).
   Reuses Gallery, SellerCard from postdetail-components is not available,
   so we draw a lighter inline version. Builds new auction stats + sparkline + live feed.
*/

const { useState, useEffect, useMemo, useRef } = React;

const ADI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Share: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="18" cy="5" r="3" /><circle cx="6" cy="12" r="3" /><circle cx="18" cy="19" r="3" /><line x1="8.59" y1="13.51" x2="15.42" y2="17.49" /><line x1="15.41" y1="6.51" x2="8.59" y2="10.49" /></svg>,
  More: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="5" r="1.2" fill="currentColor" /><circle cx="12" cy="12" r="1.2" fill="currentColor" /><circle cx="12" cy="19" r="1.2" fill="currentColor" /></svg>,
  Heart: ({ filled, ...p }) => <svg width="22" height="22" viewBox="0 0 24 24" fill={filled ? "currentColor" : "none"} stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M20.84 4.61a5.5 5.5 0 0 0-7.78 0L12 5.67l-1.06-1.06a5.5 5.5 0 0 0-7.78 7.78l1.06 1.06L12 21.23l7.78-7.78 1.06-1.06a5.5 5.5 0 0 0 0-7.78z" /></svg>,
};

function pad2(n) { return n < 10 ? "0" + n : "" + n; }
function countdown(targetISO) {
  const MIN = 60 * 1000, HOUR = 60 * MIN, DAY = 24 * HOUR;
  const diff = new Date(targetISO).getTime() - Date.now();
  if (diff <= 0) return { text: "경매 종료", urgent: false, ended: true };
  const d = Math.floor(diff / DAY);
  const h = Math.floor((diff % DAY) / HOUR);
  const m = Math.floor((diff % HOUR) / MIN);
  const s = Math.floor((diff % MIN) / 1000);
  let text;
  if (d > 0) text = `${d}일 ${pad2(h)}:${pad2(m)}:${pad2(s)}`;
  else text = `${pad2(h)}:${pad2(m)}:${pad2(s)}`;
  return { text, urgent: diff < HOUR, ended: false };
}
function formatPriceWon(n) { return n == null ? "" : n.toLocaleString("ko-KR") + "원"; }
function formatRel(iso) {
  const diff = Date.now() - new Date(iso).getTime();
  const MIN = 60 * 1000, HOUR = 60 * MIN;
  if (diff < MIN) return "방금 전";
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
  return `${Math.floor(diff / HOUR)}시간 전`;
}

function useTick() {
  const [, setN] = useState(0);
  useEffect(() => {
    const id = setInterval(() => setN((n) => n + 1), 1000);
    return () => clearInterval(id);
  }, []);
}

function TopBar({ onBack }) {
  return (
    <header className="topbar">
      <button className="iconbtn" onClick={onBack} aria-label="뒤로"><ADI.Back /></button>
      <div className="topbar__title">경매 상세</div>
      <div className="iconbtn__group">
        <button className="iconbtn" aria-label="공유"><ADI.Share /></button>
        <button className="iconbtn" aria-label="더보기"><ADI.More /></button>
      </div>
    </header>
  );
}

/* ---------- Sparkline (price evolution) ---------- */
function Sparkline({ points, urgent }) {
  if (!points || points.length < 2) return null;
  const w = 440, h = 80;
  const min = Math.min(...points);
  const max = Math.max(...points);
  const range = Math.max(1, max - min);
  const stepX = w / (points.length - 1);
  const ys = points.map((p) => h - ((p - min) / range) * (h - 16) - 8);
  const xs = points.map((_, i) => i * stepX);
  const pathD = points.map((_, i) => `${i === 0 ? "M" : "L"}${xs[i].toFixed(1)} ${ys[i].toFixed(1)}`).join(" ");
  const areaD = `${pathD} L${w} ${h} L0 ${h} Z`;
  const lastX = xs[xs.length - 1], lastY = ys[ys.length - 1];
  const color = urgent ? "var(--color-negative-deep)" : "var(--color-ink)";
  const fill = urgent ? "rgba(184, 104, 104, 0.12)" : "rgba(20, 17, 13, 0.05)";
  return (
    <svg viewBox={`0 0 ${w} ${h}`} preserveAspectRatio="none" className="sparkline__chart" style={{ width: "100%" }}>
      <path d={areaD} fill={fill} />
      <path d={pathD} stroke={color} strokeWidth="2.5" fill="none" strokeLinejoin="round" strokeLinecap="round" />
      <circle cx={lastX} cy={lastY} r="4.5" fill={color} />
      <circle cx={lastX} cy={lastY} r="9" fill={color} opacity="0.18" />
    </svg>
  );
}

/* ---------- Live bid feed (top 5 with timed entry) ---------- */
function LiveBidFeed({ bids, onSeeAll, newestId }) {
  return (
    <section className="bidfeed">
      <div className="bidfeed__head">
        <span className="bidfeed__title">
          <span className="auction-hero__live">LIVE</span>
          입찰 내역
        </span>
        <button className="bidfeed__see" onClick={onSeeAll}>전체 보기 ({bids.length})</button>
      </div>
      {bids.slice(0, 5).map((b) => (
        <div
          key={`${b.rank}-${b.time}`}
          className={`bidfeed__row ${newestId === b.rank ? "bidfeed__row--new" : ""}`}
        >
          <span className={`bidfeed__rank ${b.rank === 1 ? "bidfeed__rank--top" : ""}`}>{b.rank}</span>
          <span className="bidfeed__name">
            {b.isMine ? <strong style={{ color: "var(--color-ink)" }}>나</strong> : b.name}
          </span>
          <span className="bidfeed__price">{formatPriceWon(b.price)}</span>
          <span className="bidfeed__time">{formatRel(b.time)}</span>
        </div>
      ))}
    </section>
  );
}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const basePost = window.getAuctionPost();
  const post = useMemo(() => {
    const p = { ...basePost };
    if (tweaks.timeLeft === "urgent") {
      // 8분 남음
      p.auctionEndAt = new Date(Date.now() + 8 * 60 * 1000).toISOString();
    } else if (tweaks.timeLeft === "ended") {
      p.auctionEndAt = new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString();
    }
    return p;
  }, [tweaks.timeLeft, basePost]);

  useTick();
  const cd = countdown(post.auctionEndAt);

  // Track latest bid id to animate "new" entry. In real app, derived from socket push.
  const [newestId, setNewestId] = useState(null);
  useEffect(() => {
    if (cd.ended) return;
    const id = setInterval(() => {
      // pretend a new bid comes in — flash top row
      setNewestId((n) => 1);
      setTimeout(() => setNewestId(null), 700);
    }, 12000);
    return () => clearInterval(id);
  }, [cd.ended]);

  const [fav, setFav] = useState(false);

  const onBack = () => { window.location.href = "Main.html"; };
  const onBid = () => { window.location.href = "BidModal.html"; };
  const onBuyNow = () => { window.location.href = "BuyNow.html"; };
  const onSeeAllBids = () => { window.location.href = "BidHistory.html"; };

  const bidPoints = window.BIDS_FULL.map((b) => b.price).slice().reverse();
  const top5 = window.BIDS_FULL.slice(0, 5);

  const ended = cd.ended;
  const tradePrice = ended ? post.currentPrice : post.currentPrice;
  const startToCurrentPct = Math.round(((post.currentPrice - post.startPrice) / post.startPrice) * 100);

  return (
    <>
      <div className="shell">
        <TopBar onBack={onBack} />

        {/* Gallery */}
        <div className="gallery">
          <div className="gallery__track">
            <div className="gallery__slide">{window.postThumbSvg(post.thumb)}</div>
          </div>
          {ended && (
            <div className="gallery__status-overlay">
              <span>경매 종료</span>
            </div>
          )}
        </div>

        {/* Seller card */}
        <div className="seller">
          <div className="seller__avatar" style={{ background: window.avatarColor(post.seller.nickname) }}>
            {post.seller.nickname.charAt(0)}
          </div>
          <div className="seller__info">
            <div className="seller__name">{post.seller.nickname}</div>
            <div className="seller__region">{post.regionShort} · 매너 {post.seller.temperature.toFixed(1)}°C</div>
          </div>
          <div className="temperature">
            <div className="temperature__value">{post.seller.temperature.toFixed(1)}°C</div>
          </div>
        </div>

        {/* Hero countdown + live indicator */}
        <section className="auction-hero">
          <div className="auction-hero__countdown">
            <div>
              <div className="auction-hero__cd-label">
                {ended ? "최종 마감" : "마감까지 남은 시간"}
              </div>
              <div className={`auction-hero__cd-time ${cd.urgent ? "auction-hero__cd-time--urgent" : ""}`}>
                {cd.text}
              </div>
            </div>
            {!ended && <span className="auction-hero__live">LIVE</span>}
          </div>

          <div className="auction-stats">
            <div className="auction-stats__cell">
              <div className="auction-stats__value">{post.bidCount}</div>
              <div className="auction-stats__label">입찰</div>
            </div>
            <div className="auction-stats__cell">
              <div className="auction-stats__value">{post.watcherCount}</div>
              <div className="auction-stats__label">관심</div>
            </div>
            <div className="auction-stats__cell">
              <div className="auction-stats__value">{post.viewCount.toLocaleString()}</div>
              <div className="auction-stats__label">조회</div>
            </div>
          </div>
        </section>

        {/* Sparkline */}
        <section className="sparkline">
          <div className="sparkline__head">
            <span className="sparkline__title">입찰가 추이</span>
            <span className="sparkline__delta">
              시작가 대비 +{startToCurrentPct}%
            </span>
          </div>
          <Sparkline points={bidPoints} urgent={cd.urgent} />
        </section>

        {/* Price card */}
        <div className="auction-card" style={{ marginTop: 8 }}>
          <div className="auction-card__grid">
            <div className="price-tile price-tile--accent">
              <div className="price-tile__label">현재가</div>
              <div className="price-tile__value">{formatPriceWon(tradePrice)}</div>
              <div className="price-tile__sub">시작가 {formatPriceWon(post.startPrice)}</div>
            </div>
            <div className="price-tile">
              <div className="price-tile__label">즉시구매가</div>
              <div className="price-tile__value">
                {post.buyNowPrice ? formatPriceWon(post.buyNowPrice) : "—"}
              </div>
              <div className="price-tile__sub">
                {post.buyNowPrice ? `최소 입찰 +${post.minIncrement.toLocaleString()}원` : "즉시구매 없음"}
              </div>
            </div>
          </div>
        </div>

        {/* Body */}
        <div className="detail-section">
          <div className="detail-badges">
            <span className="b-trade b-trade--auction">경매</span>
            {ended
              ? <span className="b-status b-status--completed">낙찰완료</span>
              : <span className="b-status b-status--open">진행중</span>}
            <span style={{ fontSize: 12, color: "var(--color-mute)" }}>· {post.category}</span>
          </div>
          <h1 className="detail-title">{post.title}</h1>
          <p className="detail-description">
            1년 정도 사용한 다이슨 V11 무선청소기입니다. 박스·부속품 모두 보존된 상태로 보내드려요.{"\n\n"}
            구성품: 본체, 배터리, 충전기, 헤드 4종, 보관 거치대, 원래 박스, 사용설명서.
          </p>
        </div>

        {/* Live bid feed */}
        <LiveBidFeed bids={top5} onSeeAll={onSeeAllBids} newestId={newestId} />
      </div>

      {/* Sticky action bar */}
      <div className="action-bar">
        <button
          className={`action-bar__heart ${fav ? "action-bar__heart--active" : ""}`}
          onClick={() => setFav(!fav)}
          aria-label={fav ? "찜 취소" : "찜하기"}
        >
          <ADI.Heart filled={fav} />
        </button>
        <div className="action-bar__divider" />
        <div className="action-bar__pricecol">
          <span className="action-bar__pricelabel">현재가</span>
          <span className="action-bar__price">{formatPriceWon(tradePrice)}</span>
        </div>
        {post.buyNowPrice && !ended && (
          <button className="action-bar__btn action-bar__btn--secondary" onClick={onBuyNow}>
            즉시구매
          </button>
        )}
        <button
          className="action-bar__btn action-bar__btn--primary"
          onClick={onBid}
          disabled={ended}
          aria-disabled={ended}
        >
          {ended ? "종료됨" : "입찰하기"}
        </button>
      </div>

      <AuctionDetailTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function AuctionDetailTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="경매 진행">
        <TweakRadio
          label="남은 시간"
          value={tweaks.timeLeft}
          options={[
            { value: "normal", label: "여유 (2시간)" },
            { value: "urgent", label: "임박 (8분)" },
            { value: "ended", label: "종료" },
          ]}
          onChange={(v) => setTweak("timeLeft", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          1시간 미만 남으면 카운트다운이 빨갛게 펄스합니다. 종료 상태에서는 입찰/즉시구매 버튼이 비활성화됩니다.
          상단 LIVE 표시는 12초마다 새 입찰을 시뮬레이션해서 1위 행이 깜빡입니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
