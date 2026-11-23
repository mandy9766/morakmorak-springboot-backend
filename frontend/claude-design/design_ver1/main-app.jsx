/* main-app.jsx — Main screen composition + Tweaks panel.
   Reads: window.{DONATION_POSTS, AUCTION_POSTS, CATEGORIES, REGIONS}
   Uses: window.{Header, SearchBar, TypeTabs, FilterRow, SortTabs,
                 DonationCard, AuctionCard, PostCardSkeleton,
                 EmptyState, ErrorState, BottomTabBar, LoginWall}
*/
const { useState, useEffect, useMemo, useCallback } = React;

const DONATION_SORTS = [
  { id: "LATEST", label: "최신순" },
  { id: "VIEW_COUNT", label: "조회 많은" },
  { id: "FAVORITE", label: "찜 많은" },
];
const AUCTION_SORTS = [
  { id: "LATEST", label: "최신순" },
  { id: "END_TIME", label: "마감 임박" },
  { id: "VIEW_COUNT", label: "조회 많은" },
  { id: "FAVORITE", label: "찜 많은" },
];

function applyFilters(posts, { keyword, category, region }) {
  return posts.filter((p) => {
    if (keyword && !p.title.toLowerCase().includes(keyword.toLowerCase())) return false;
    if (category && category !== "전체" && p.category !== category) return false;
    if (region && region !== "전체" && p.region !== region) return false;
    return true;
  });
}

function sortPosts(posts, sort, type) {
  const arr = [...posts];
  switch (sort) {
    case "LATEST":
      return arr.sort((a, b) => +new Date(b.createdAt) - +new Date(a.createdAt));
    case "VIEW_COUNT":
      return arr.sort((a, b) => b.viewCount - a.viewCount);
    case "FAVORITE":
      return arr.sort((a, b) => b.favoriteCount - a.favoriteCount);
    case "END_TIME":
      if (type !== "AUCTION") return arr;
      return arr.sort((a, b) => {
        const ax = a.status === "OPEN" ? +new Date(a.auctionEndAt) : Infinity;
        const bx = b.status === "OPEN" ? +new Date(b.auctionEndAt) : Infinity;
        return ax - bx;
      });
    default:
      return arr;
  }
}

/* ---------- Donation section ---------- */
function DonationSection({ posts, loadState, favorites, onToggleFavorite, onOpen, onRetry }) {
  const [sort, setSort] = useState("LATEST");
  const [page, setPage] = useState(0);
  const pageSize = 4;

  useEffect(() => { setPage(0); }, [sort, posts.length]);

  const sorted = useMemo(() => sortPosts(posts, sort, "DONATION"), [posts, sort]);
  const visible = sorted.slice(0, (page + 1) * pageSize);
  const hasMore = sorted.length > visible.length;

  return (
    <section className="section">
      <div className="section-head">
        <h2 className="section-title">
          나눔
          <span className="section-title__count">{sorted.length}건</span>
        </h2>
      </div>
      <SortTabs value={sort} onChange={setSort} options={DONATION_SORTS} />

      {loadState === "loading" && (
        <div className="post-list">
          {Array.from({ length: 3 }).map((_, i) => <PostCardSkeleton key={i} />)}
        </div>
      )}
      {loadState === "error" && <ErrorState onRetry={onRetry} />}
      {loadState === "loaded" && sorted.length === 0 && (
        <EmptyState msg="조건에 맞는 나눔글이 없어요." />
      )}
      {loadState === "loaded" && sorted.length > 0 && (
        <>
          <div className="post-list">
            {visible.map((p) => (
              <DonationCard
                key={p.postId}
                post={p}
                isFavorite={favorites.has(p.postId)}
                onToggleFavorite={onToggleFavorite}
                onOpen={onOpen}
              />
            ))}
          </div>
          {hasMore && (
            <button className="load-more" onClick={() => setPage((p) => p + 1)}>
              나눔 더보기 ({sorted.length - visible.length}건)
            </button>
          )}
        </>
      )}
    </section>
  );
}

/* ---------- Auction section ---------- */
function AuctionSection({ posts, loadState, favorites, onToggleFavorite, onOpen, onRetry }) {
  const [sort, setSort] = useState("END_TIME");
  const [page, setPage] = useState(0);
  const pageSize = 4;

  useEffect(() => { setPage(0); }, [sort, posts.length]);

  const sorted = useMemo(() => sortPosts(posts, sort, "AUCTION"), [posts, sort]);
  const visible = sorted.slice(0, (page + 1) * pageSize);
  const hasMore = sorted.length > visible.length;

  return (
    <section className="section">
      <div className="section-head">
        <h2 className="section-title">
          경매
          <span className="section-title__count">{sorted.length}건</span>
        </h2>
      </div>
      <SortTabs value={sort} onChange={setSort} options={AUCTION_SORTS} />

      {loadState === "loading" && (
        <div className="post-list">
          {Array.from({ length: 3 }).map((_, i) => <PostCardSkeleton key={i} />)}
        </div>
      )}
      {loadState === "error" && <ErrorState onRetry={onRetry} />}
      {loadState === "loaded" && sorted.length === 0 && (
        <EmptyState msg="조건에 맞는 경매글이 없어요." />
      )}
      {loadState === "loaded" && sorted.length > 0 && (
        <>
          <div className="post-list">
            {visible.map((p) => (
              <AuctionCard
                key={p.postId}
                post={p}
                isFavorite={favorites.has(p.postId)}
                onToggleFavorite={onToggleFavorite}
                onOpen={onOpen}
              />
            ))}
          </div>
          {hasMore && (
            <button className="load-more" onClick={() => setPage((p) => p + 1)}>
              경매 더보기 ({sorted.length - visible.length}건)
            </button>
          )}
        </>
      )}
    </section>
  );
}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);

  // URL-synced filters (lightweight; we won't really mutate history in the prototype)
  const initial = useMemo(() => {
    const params = new URLSearchParams(window.location.search);
    return {
      keyword: params.get("keyword") || "",
      category: params.get("category") || "전체",
      region: params.get("region") || "전체",
    };
  }, []);
  const [keyword, setKeyword] = useState(initial.keyword);
  const [category, setCategory] = useState(initial.category);
  const [region, setRegion] = useState(initial.region);

  // type filter is driven by Tweaks for the demo
  const typeFilter = tweaks.typeFilter;
  const loadState = tweaks.loadState;
  const loggedIn = !!tweaks.loggedIn;

  // bottom tab + login wall
  const [activeTab, setActiveTab] = useState("home");
  const [loginWall, setLoginWall] = useState(null); // 'favorite' | 'write' | 'chat' | 'profile' | null

  // favorites (local — prototype only)
  const [favorites, setFavorites] = useState(() => new Set());

  const onToggleFavorite = useCallback((post) => {
    if (!loggedIn) { setLoginWall("favorite"); return; }
    setFavorites((prev) => {
      const next = new Set(prev);
      if (next.has(post.postId)) next.delete(post.postId);
      else next.add(post.postId);
      return next;
    });
  }, [loggedIn]);

  const onOpen = useCallback((post) => {
    // In the real app, router.push(`/posts/${post.postId}`)
    alert(`게시글 상세로 이동: #${post.postId}\n${post.title}`);
  }, []);

  const onTab = useCallback((key, intended) => {
    if (key === "__loginwall__") { setLoginWall(intended); return; }
    setActiveTab(key);
    if (key !== "home") alert(`'${key}' 화면으로 이동 (프로토타입)`);
  }, []);

  // Apply filters
  const filterArgs = { keyword, category, region };
  const donationPosts = useMemo(
    () => (typeFilter === "AUCTION" ? [] : applyFilters(window.DONATION_POSTS, filterArgs)),
    [typeFilter, keyword, category, region]
  );
  const auctionPosts = useMemo(
    () => (typeFilter === "DONATION" ? [] : applyFilters(window.AUCTION_POSTS, filterArgs)),
    [typeFilter, keyword, category, region]
  );

  const showDonation = typeFilter !== "AUCTION";
  const showAuction = typeFilter !== "DONATION";

  return (
    <>
      <div className="shell">
        <Header
          loggedIn={loggedIn}
          unreadCount={tweaks.unreadCount}
          onLogin={() => (window.location.href = "Login.html")}
          onNotifications={() => alert("알림 목록으로 이동 (프로토타입)")}
          onProfile={() => alert("마이페이지로 이동 (프로토타입)")}
        />

        <div className="search-bar">
          <SearchBar value={keyword} onChange={setKeyword} onSubmit={() => {}} />
          <TypeTabs value={typeFilter} onChange={(v) => setTweak("typeFilter", v)} />
        </div>
        <FilterRow
          category={category}
          region={region}
          onCategory={setCategory}
          onRegion={setRegion}
        />

        {showDonation && (
          <DonationSection
            posts={donationPosts}
            loadState={loadState}
            favorites={favorites}
            onToggleFavorite={onToggleFavorite}
            onOpen={onOpen}
            onRetry={() => setTweak("loadState", "loaded")}
          />
        )}
        {showAuction && (
          <AuctionSection
            posts={auctionPosts}
            loadState={loadState}
            favorites={favorites}
            onToggleFavorite={onToggleFavorite}
            onOpen={onOpen}
            onRetry={() => setTweak("loadState", "loaded")}
          />
        )}

        <BottomTabBar active={activeTab} onTab={onTab} loggedIn={loggedIn} />
      </div>

      {loginWall && <LoginWall action={loginWall} onClose={() => setLoginWall(null)} />}

      <MainTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

/* ---------- Tweaks ---------- */
function MainTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="세션">
        <TweakToggle
          label="로그인 상태"
          value={tweaks.loggedIn}
          onChange={(v) => setTweak("loggedIn", v)}
        />
        <TweakSlider
          label="안 읽은 알림"
          value={tweaks.unreadCount}
          min={0} max={12} step={1}
          onChange={(v) => setTweak("unreadCount", v)}
        />
      </TweakSection>

      <TweakSection label="필터">
        <TweakRadio
          label="거래 방식"
          value={tweaks.typeFilter}
          options={[
            { value: "ALL", label: "전체" },
            { value: "DONATION", label: "나눔" },
            { value: "AUCTION", label: "경매" },
          ]}
          onChange={(v) => setTweak("typeFilter", v)}
        />
      </TweakSection>

      <TweakSection label="목록 상태">
        <TweakRadio
          label="로드 상태"
          value={tweaks.loadState}
          options={[
            { value: "loaded", label: "로드 완료" },
            { value: "loading", label: "로딩 (스켈레톤)" },
            { value: "error", label: "에러" },
          ]}
          onChange={(v) => setTweak("loadState", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          비로그인 상태에서 ♡, 글쓰기, 채팅, 마이 탭을 누르면 로그인 시트가 떠요.
          경매 카드의 카운트다운은 매초 갱신되고, 1시간 미만이면 빨간색으로 강조됩니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
