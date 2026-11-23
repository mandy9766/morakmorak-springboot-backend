/* noticelist-app.jsx — S06 공지사항 목록.
   Uses window.{NOTICES, NOTICE_TYPES, formatNoticeDate}.
*/

const { useState, useMemo } = React;

/* ---------- Icons ---------- */
const NI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Pin: (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="currentColor" {...p}><path d="M12 2l2.39 6.96H22l-6.18 4.49L18.18 21 12 16.51 5.82 21l2.36-7.55L2 8.96h7.61z" /></svg>,
  Search: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="11" cy="11" r="8" /><line x1="21" y1="21" x2="16.65" y2="16.65" /></svg>,
};

const TYPE_LABEL = {
  IMPORTANT: "중요",
  UPDATE: "업데이트",
  EVENT: "이벤트",
  GENERAL: "일반",
};
const TYPE_CLASS = {
  IMPORTANT: "b-notice b-notice--important",
  UPDATE: "b-notice b-notice--update",
  EVENT: "b-notice b-notice--event",
  GENERAL: "b-notice b-notice--general",
};

function TopBar({ onBack, onSearch }) {
  return (
    <header className="topbar">
      <button className="iconbtn" onClick={onBack} aria-label="뒤로 가기"><NI.Back /></button>
      <div className="topbar__title">공지사항</div>
      <div className="iconbtn__group">
        <button className="iconbtn" onClick={onSearch} aria-label="검색"><NI.Search /></button>
      </div>
    </header>
  );
}

function NoticeRow({ notice, onOpen }) {
  const cls = TYPE_CLASS[notice.type] || "b-notice b-notice--general";
  return (
    <a
      href="#"
      className={`notice-row ${notice.pinned ? "notice-row--pinned" : ""}`}
      onClick={(e) => { e.preventDefault(); onOpen(notice); }}
    >
      <div className="notice-row__badges">
        <span className={cls}>{TYPE_LABEL[notice.type] || "공지"}</span>
        {notice.isNew && <span className="b-notice b-notice--new">NEW</span>}
      </div>
      <div className="notice-row__title">{notice.title}</div>
      <div className="notice-row__meta">
        <span>{notice.author}</span>
        <span className="notice-row__meta-dot" />
        <span>{window.formatNoticeDate(notice.createdAt)}</span>
        <span className="notice-row__meta-dot" />
        <span>조회 {notice.viewCount}</span>
      </div>
      {notice.pinned && (
        <span className="notice-row__pin" title="상단 고정">
          <NI.Pin />
        </span>
      )}
    </a>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState("ALL");

  const visible = useMemo(() => {
    const list = filter === "ALL"
      ? window.NOTICES
      : window.NOTICES.filter((n) => n.type === filter);
    // pinned first, then newest
    return [...list].sort((a, b) => {
      if (a.pinned !== b.pinned) return a.pinned ? -1 : 1;
      return +new Date(b.createdAt) - +new Date(a.createdAt);
    });
  }, [filter]);

  const onOpen = (n) => {
    window.location.href = `NoticeDetail.html?id=${n.id}`;
  };
  const onBack = () => { window.location.href = "Main.html"; };
  const onSearch = () => alert("공지 검색 (프로토타입)");

  const isEmpty = tweaks.empty || visible.length === 0;

  return (
    <>
      <div className="shell shell--notice">
        <TopBar onBack={onBack} onSearch={onSearch} />

        <div className="notice-intro">
          <h1 className="notice-intro__title">공지사항</h1>
          <div className="notice-intro__sub">서비스 정책, 업데이트, 이벤트 안내를 확인하세요.</div>
        </div>

        <div className="notice-filter">
          {window.NOTICE_TYPES.map((t) => (
            <button
              key={t.id}
              className={`notice-filter__btn ${filter === t.id ? "notice-filter__btn--active" : ""}`}
              onClick={() => setFilter(t.id)}
            >
              {t.label}
            </button>
          ))}
        </div>

        <div className="notice-list">
          {isEmpty ? (
            <div className="notice-empty">해당 분류의 공지가 아직 없어요.</div>
          ) : (
            visible.map((n) => <NoticeRow key={n.id} notice={n} onOpen={onOpen} />)
          )}
        </div>
      </div>

      <NoticeListTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function NoticeListTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="목록 상태">
        <TweakToggle
          label="빈 목록 표시"
          value={tweaks.empty}
          onChange={(v) => setTweak("empty", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          상단의 중요/업데이트/이벤트/일반 칩으로 분류 필터링을 시도해보세요.
          상단 고정된 공지는 별 아이콘과 옅은 크림 배경으로 강조됩니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
