/* myfavorites-app.jsx — S33 내 찜 목록 (F22) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, ListRow, TradePill, StatusPill, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "AUCTION", label: "경매" },
  { value: "DONATION", label: "나눔" },
  { value: "OPEN", label: "거래 가능" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const items = window.MY_FAVORITES;

  const visible = useMemo(() => {
    if (filter === "ALL") return items;
    if (filter === "OPEN") return items.filter((p) => p.status === "OPEN");
    return items.filter((p) => p.tradeType === filter);
  }, [filter, items]);

  const counts = useMemo(() => {
    return {
      ALL: items.length,
      AUCTION: items.filter(p => p.tradeType === "AUCTION").length,
      DONATION: items.filter(p => p.tradeType === "DONATION").length,
      OPEN: items.filter(p => p.status === "OPEN").length,
    };
  }, [items]);

  const onBack = () => { window.location.href = "MyPage.html"; };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="내 찜 목록" onBack={onBack} />

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map(f => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            icon={<MPI.Heart />}
            title="찜한 글이 없어요"
            desc="마음에 드는 글에 하트를 눌러보세요."
            action="둘러보기"
            actionHref="Main.html"
          />
        ) : visible.map((p) => {
          const auction = p.tradeType === "AUCTION";
          const left = auction
            ? Math.max(0, new Date(p.auctionEndAt).getTime() - Date.now())
            : null;
          const leftLabel = left == null ? null
            : left <= 0 ? "마감됨"
            : left < 3600 * 1000 ? `${Math.floor(left / 60000)}분 남음`
            : left < 86400 * 1000 ? `${Math.floor(left / 3600000)}시간 남음`
            : `${Math.floor(left / 86400000)}일 남음`;
          return (
            <ListRow
              key={p.postId}
              href={`PostDetail.html?id=${p.postId}`}
              thumb={window.sharedThumbSvg(p.thumb)}
              badges={<><TradePill tradeType={p.tradeType} /><StatusPill status={p.status} /></>}
              title={p.title}
              sub={<>
                <span>{p.region}</span>
                <span className="list-row__sub-dot" />
                <span>{window.formatRel(p.createdAt)}</span>
                {leftLabel && p.status === "OPEN" && (<>
                  <span className="list-row__sub-dot" />
                  <span style={{ color: left < 3600000 ? "var(--color-negative-darkest)" : "inherit", fontWeight: left < 3600000 ? 600 : 400 }}>
                    {leftLabel}
                  </span>
                </>)}
              </>}
              right={
                auction ? (
                  <>
                    <div className="list-row__price">{window.formatPriceWon(p.currentPrice)}</div>
                    <div style={{ fontSize: 11, color: "var(--color-mute)" }}>입찰 {p.bidCount}</div>
                  </>
                ) : (
                  <>
                    <div className="list-row__price">신청 {p.applicationCount}명</div>
                    <div style={{ fontSize: 11, color: "var(--color-mute)" }}>나눔</div>
                  </>
                )
              }
              dim={p.status !== "OPEN"}
            />
          );
        })}
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakRadio label="filter" value={filter}
            options={[{value:"ALL",label:"전체"},{value:"AUCTION",label:"경매"},{value:"DONATION",label:"나눔"}]}
            onChange={(v) => { setFilter(v); setTweak("filter", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
