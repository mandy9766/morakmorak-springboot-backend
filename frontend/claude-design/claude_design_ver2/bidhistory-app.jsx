/* bidhistory-app.jsx — S18 입찰 내역 (full bid log) */

const { useState, useMemo } = React;
const { WriteTopBar, Toast, useToast } = window;

function formatPriceWon(n) { return n == null ? "" : n.toLocaleString("ko-KR") + "원"; }
function formatRel(iso) {
  const diff = Date.now() - new Date(iso).getTime();
  const MIN = 60 * 1000, HOUR = 60 * MIN, DAY = 24 * HOUR;
  if (diff < MIN) return "방금 전";
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 전`;
  return `${Math.floor(diff / DAY)}일 전`;
}

/* Sparkline helper (mini, identical to S15 but smaller) */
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
    </svg>
  );
}

function BidHistRow({ bid, isFirst }) {
  return (
    <div className={`bidhist-row ${bid.isMine ? "bidhist-row--mine" : ""}`}>
      <span className={`bidhist-row__rank ${bid.rank === 1 ? "bidhist-row__rank--top" : ""}`}>{bid.rank}</span>
      <span className="bidhist-row__name">
        {bid.isMine ? <strong>나</strong> : bid.name}
        {bid.isMine && <span className="bidhist-row__mine-tag">내 입찰</span>}
      </span>
      <span className="bidhist-row__price">
        <span>{formatPriceWon(bid.price)}</span>
        {bid.delta > 0 && !isFirst && (
          <span className="bidhist-row__delta">+{bid.delta.toLocaleString()}</span>
        )}
      </span>
      <span className="bidhist-row__time">{formatRel(bid.time)}</span>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const post = window.getAuctionPost();
  const allBids = window.BIDS_FULL;

  const [filter, setFilter] = useState("ALL"); // ALL | MINE
  const [sort, setSort] = useState("RANK"); // RANK | TIME

  const visible = useMemo(() => {
    let arr = filter === "MINE" ? allBids.filter((b) => b.isMine) : allBids;
    if (sort === "TIME") arr = [...arr].sort((a, b) => +new Date(b.time) - +new Date(a.time));
    else arr = [...arr].sort((a, b) => a.rank - b.rank);
    return arr;
  }, [filter, sort, allBids]);

  const myBids = allBids.filter((b) => b.isMine);
  const myTopRank = myBids.length > 0 ? Math.min(...myBids.map((b) => b.rank)) : null;

  const onBack = () => { window.location.href = "AuctionDetail.html"; };

  const points = allBids.map((b) => b.price).slice().reverse();
  const startPrice = post.startPrice;
  const currentPrice = allBids[0]?.price || post.currentPrice;
  const growthPct = Math.round(((currentPrice - startPrice) / startPrice) * 100);
  const uniqueBidders = new Set(allBids.map((b) => b.name)).size;

  return (
    <>
      <div className="shell shell--notice">
        <WriteTopBar title="입찰 내역" onBack={onBack} />

        <div className="bidhist-summary">
          <h1 className="bidhist-summary__title">{post.title}</h1>

          {/* Mini chart */}
          <div className="sparkline" style={{ padding: "12px 0 0" }}>
            <div className="sparkline__head">
              <span className="sparkline__title">입찰가 추이</span>
              <span className="sparkline__delta">시작가 대비 +{growthPct}%</span>
            </div>
            <Sparkline points={points} urgent={false} />
          </div>

          <div className="bidhist-summary__stats">
            <div className="bidhist-summary__stat">
              <div className="bidhist-summary__stat-value">{allBids.length}</div>
              <div className="bidhist-summary__stat-label">총 입찰</div>
            </div>
            <div className="bidhist-summary__stat">
              <div className="bidhist-summary__stat-value">{uniqueBidders}</div>
              <div className="bidhist-summary__stat-label">참여자</div>
            </div>
            <div className="bidhist-summary__stat">
              <div className="bidhist-summary__stat-value">{formatPriceWon(currentPrice).replace("원", "")}</div>
              <div className="bidhist-summary__stat-label">현재가(원)</div>
            </div>
          </div>

          {myTopRank && (
            <div className="bid-success" style={{ marginTop: 16, padding: "10px 12px" }}>
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ marginTop: 1 }}>
                <path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4 4 0 1 0 5 0z" />
              </svg>
              <div>
                내 최고 입찰 순위: <strong>{myTopRank}위</strong>
                {myTopRank === 1 && " · 현재 최고 입찰자예요!"}
              </div>
            </div>
          )}
        </div>

        <div className="bidhist-filter">
          <div className="bidhist-filter__group">
            <button
              className={`bidhist-filter__btn ${filter === "ALL" ? "bidhist-filter__btn--active" : ""}`}
              onClick={() => setFilter("ALL")}
            >전체 {allBids.length}</button>
            <button
              className={`bidhist-filter__btn ${filter === "MINE" ? "bidhist-filter__btn--active" : ""}`}
              onClick={() => setFilter("MINE")}
            >내 입찰 {myBids.length}</button>
          </div>
          <button
            className="bidhist-filter__sort"
            onClick={() => setSort(sort === "RANK" ? "TIME" : "RANK")}
          >
            {sort === "RANK" ? "가격 순" : "최신 순"}
            <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="6 9 12 15 18 9" />
            </svg>
          </button>
        </div>

        {visible.length === 0 ? (
          <div className="bidhist-empty">
            {filter === "MINE" ? "내 입찰 내역이 없어요." : "아직 입찰이 없어요."}
          </div>
        ) : (
          <div>
            {visible.map((b, i) => (
              <BidHistRow key={`${b.rank}-${b.time}`} bid={b} isFirst={sort === "RANK" && i === 0} />
            ))}
          </div>
        )}
      </div>

      <BidHistoryTweaks tweaks={tweaks} setTweak={setTweak} filter={filter} setFilter={setFilter} />
    </>
  );
}

function BidHistoryTweaks({ tweaks, setTweak, filter, setFilter }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="필터 미리보기">
        <TweakRadio
          label="필터"
          value={filter}
          options={[
            { value: "ALL", label: "전체 입찰" },
            { value: "MINE", label: "내 입찰만" },
          ]}
          onChange={(v) => setFilter(v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          내 입찰 행은 카라멜 배경으로 강조되고 '내 입찰' 배지가 붙습니다.
          순위 변동을 보려면 가격 순(기본), 시간 흐름을 보려면 최신 순으로 정렬해주세요.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
