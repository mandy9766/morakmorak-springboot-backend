/* myposts-app.jsx — S32 내 게시글 목록 (상태별 조회) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, ListRow, TradePill, StatusPill, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "OPEN", label: "거래 가능" },
  { value: "RESERVED", label: "예약중" },
  { value: "COMPLETED", label: "거래 완료" },
  { value: "CANCELED", label: "취소" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const posts = window.MY_POSTS;

  const visible = useMemo(() => {
    return filter === "ALL" ? posts : posts.filter((p) => p.status === filter);
  }, [filter, posts]);

  const counts = useMemo(() => {
    const c = { ALL: posts.length };
    for (const f of FILTERS) if (f.value !== "ALL") c[f.value] = posts.filter((p) => p.status === f.value).length;
    return c;
  }, [posts]);

  const onBack = () => { window.location.href = "MyPage.html"; };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="내 게시글" onBack={onBack} rightSlot={
          <a href="TradeType.html" style={{ color: "var(--color-ink)", textDecoration: "none", fontSize: 13, fontWeight: 600 }}>+ 새 글</a>
        } />

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map((f) => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            icon={<MPI.EmptyBox />}
            title="게시글이 없어요"
            desc="첫 번째 글을 등록해 보세요."
            action="글쓰기"
            actionHref="TradeType.html"
          />
        ) : visible.map((p) => (
          <ListRow
            key={p.postId}
            href={`PostDetail.html?id=${p.postId}`}
            thumb={window.sharedThumbSvg(p.thumb)}
            badges={<><TradePill tradeType={p.tradeType} /><StatusPill status={p.status} /></>}
            title={p.title}
            sub={<>
              <span>{window.formatRel(p.createdAt)}</span>
              <span className="list-row__sub-dot" />
              <span>조회 {p.viewCount}</span>
              <span className="list-row__sub-dot" />
              <span>찜 {p.favoriteCount}</span>
            </>}
            right={
              p.tradeType === "AUCTION" ? (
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
            dim={p.status === "COMPLETED" || p.status === "CANCELED"}
          />
        ))}
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakSelect label="filter" value={filter}
            options={FILTERS.map(f => ({value: f.value, label: f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
