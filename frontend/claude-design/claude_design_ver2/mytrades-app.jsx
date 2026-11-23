/* mytrades-app.jsx — S34 내 거래 내역 (F04) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, ListRow, TradePill, StatusPill, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "DONATION", label: "나눔" },
  { value: "AUCTION", label: "경매" },
  { value: "buyer", label: "구매·신청" },
  { value: "seller", label: "판매·나눔글" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const trades = window.MY_TRADES;

  const visible = useMemo(() => {
    if (filter === "ALL") return trades;
    if (filter === "AUCTION" || filter === "DONATION") return trades.filter(t => t.tradeType === filter);
    return trades.filter(t => t.role === filter);
  }, [filter, trades]);

  const counts = useMemo(() => ({
    ALL: trades.length,
    DONATION: trades.filter(t => t.tradeType === "DONATION").length,
    AUCTION: trades.filter(t => t.tradeType === "AUCTION").length,
    buyer: trades.filter(t => t.role === "buyer").length,
    seller: trades.filter(t => t.role === "seller").length,
  }), [trades]);

  const onBack = () => { window.location.href = "MyPage.html"; };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="내 거래 내역" onBack={onBack} />

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map(f => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            icon={<MPI.EmptyBox />}
            title="거래 내역이 없어요"
            desc="첫 번째 거래를 시작해 보세요."
            action="둘러보기"
            actionHref="Main.html"
          />
        ) : visible.map((t) => (
          <ListRow
            key={t.tradeId}
            href={`PostDetail.html?id=${t.tradeId}`}
            thumb={window.sharedThumbSvg(t.thumb)}
            badges={<>
              <TradePill tradeType={t.tradeType} />
              <span className="pill-role">{t.role === "buyer" ? "구매" : "판매"}</span>
              <StatusPill status={t.status} />
            </>}
            title={t.title}
            sub={<>
              <span>{t.counterpart}</span>
              <span className="list-row__sub-dot" />
              <span>{t.counterpartRegion}</span>
              <span className="list-row__sub-dot" />
              <span>{window.formatDate(t.completedAt)}</span>
            </>}
            right={
              t.tradeType === "AUCTION" ? (
                <>
                  <div className="list-row__price">{window.formatPriceWon(t.finalAmount)}</div>
                  {t.tempDelta > 0 && t.status === "COMPLETED" && (
                    <div style={{ fontSize: 11, fontWeight: 700, color: "var(--color-positive-deep)" }}>
                      +{t.tempDelta.toFixed(1)}°C
                    </div>
                  )}
                </>
              ) : (
                <>
                  <div className="list-row__price list-row__price--mute">무료 나눔</div>
                  {t.tempDelta > 0 && t.status === "COMPLETED" && (
                    <div style={{ fontSize: 11, fontWeight: 700, color: "var(--color-positive-deep)" }}>
                      +{t.tempDelta.toFixed(1)}°C
                    </div>
                  )}
                </>
              )
            }
            dim={t.status === "CANCELED"}
          />
        ))}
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
