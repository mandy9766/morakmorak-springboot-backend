/* mybids-app.jsx — S35 내 입찰 내역 (F42, F50) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, ListRow, StatusPill, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "WINNING", label: "최고 입찰 중" },
  { value: "OUTBID", label: "다른 입찰자 우세" },
  { value: "WON", label: "낙찰" },
  { value: "LOST", label: "유찰" },
];

function relUntil(iso) {
  const diff = new Date(iso).getTime() - Date.now();
  if (diff <= 0) return "마감됨";
  const MIN = 60000, HOUR = 60 * MIN, DAY = 24 * HOUR;
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 남음`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 남음`;
  return `${Math.floor(diff / DAY)}일 남음`;
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const bids = window.MY_BIDS;

  const visible = useMemo(() => {
    return filter === "ALL" ? bids : bids.filter(b => b.status === filter);
  }, [filter, bids]);

  const counts = useMemo(() => ({
    ALL: bids.length,
    WINNING: bids.filter(b => b.status === "WINNING").length,
    OUTBID: bids.filter(b => b.status === "OUTBID").length,
    WON: bids.filter(b => b.status === "WON").length,
    LOST: bids.filter(b => b.status === "LOST").length,
  }), [bids]);

  const onBack = () => { window.location.href = "MyPage.html"; };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="내 입찰 내역" onBack={onBack} />

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map(f => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            title="입찰 내역이 없어요"
            desc="진행 중인 경매에서 첫 입찰을 시작해 보세요."
            action="경매 보기"
            actionHref="Main.html?type=auction"
          />
        ) : visible.map((b) => {
          const active = b.status === "WINNING" || b.status === "OUTBID";
          return (
            <ListRow
              key={b.bidId}
              href={`AuctionDetail.html?id=${b.postId}`}
              thumb={window.sharedThumbSvg(b.thumb)}
              badges={<>
                <span className="pill-trade pill-trade--auction">경매</span>
                <StatusPill status={b.status} />
              </>}
              title={b.title}
              sub={<>
                <span>{b.region}</span>
                <span className="list-row__sub-dot" />
                <span>입찰 {b.bidCount}회</span>
                <span className="list-row__sub-dot" />
                <span style={{
                  color: active && (new Date(b.auctionEndAt).getTime() - Date.now()) < 3600000
                    ? "var(--color-negative-darkest)" : "inherit",
                  fontWeight: active && (new Date(b.auctionEndAt).getTime() - Date.now()) < 3600000 ? 600 : 400,
                }}>
                  {active ? relUntil(b.auctionEndAt) : window.formatDate(b.auctionEndAt) + " 마감"}
                </span>
              </>}
              right={
                <>
                  <div style={{ fontSize: 11, color: "var(--color-mute)" }}>내 입찰</div>
                  <div className="list-row__price">{window.formatPriceWon(b.myBid)}</div>
                  {b.status === "OUTBID" && (
                    <div style={{ fontSize: 11, color: "var(--color-warning-content)", fontWeight: 600 }}>
                      현재 {window.formatPriceWon(b.currentPrice)}
                    </div>
                  )}
                </>
              }
              dim={b.status === "LOST"}
            />
          );
        })}
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakSelect label="filter" value={filter}
            options={FILTERS.map(f => ({value:f.value,label:f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
