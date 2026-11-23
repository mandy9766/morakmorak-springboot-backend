/* noticedetail-app.jsx — S07 공지사항 상세.
   Uses window.{NOTICES, getNoticeById, formatNoticeDate}.
   URL param: ?id=12
*/

const { useState, useMemo, useEffect } = React;

const NDI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Share: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="18" cy="5" r="3" /><circle cx="6" cy="12" r="3" /><circle cx="18" cy="19" r="3" /><line x1="8.59" y1="13.51" x2="15.42" y2="17.49" /><line x1="15.41" y1="6.51" x2="8.59" y2="10.49" /></svg>,
  Right: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6" /></svg>,
  Down: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="6 9 12 15 18 9" /></svg>,
  Up: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="18 15 12 9 6 15" /></svg>,
  Info: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="12" r="10" /><line x1="12" y1="16" x2="12" y2="12" /><line x1="12" y1="8" x2="12.01" y2="8" /></svg>,
  List: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="8" y1="6" x2="21" y2="6" /><line x1="8" y1="12" x2="21" y2="12" /><line x1="8" y1="18" x2="21" y2="18" /><line x1="3" y1="6" x2="3.01" y2="6" /><line x1="3" y1="12" x2="3.01" y2="12" /><line x1="3" y1="18" x2="3.01" y2="18" /></svg>,
  Top: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="19" x2="12" y2="5" /><polyline points="5 12 12 5 19 12" /></svg>,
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

function getQueryId() {
  const params = new URLSearchParams(window.location.search);
  const id = params.get("id");
  if (!id) return null;
  const n = Number(id);
  return Number.isFinite(n) ? n : null;
}

function TopBar({ onBack, onShare }) {
  return (
    <header className="topbar">
      <button className="iconbtn" onClick={onBack} aria-label="목록으로"><NDI.Back /></button>
      <div className="topbar__title">공지사항</div>
      <div className="iconbtn__group">
        <button className="iconbtn" onClick={onShare} aria-label="공유"><NDI.Share /></button>
      </div>
    </header>
  );
}

function Body({ body }) {
  return (
    <div className="notice-detail__body">
      {body.map((block, i) => {
        if (block.type === "h") return <h3 key={i}>{block.text}</h3>;
        if (block.type === "list")
          return <ul key={i}>{block.items.map((it, j) => <li key={j}>{it}</li>)}</ul>;
        if (block.type === "callout")
          return (
            <div key={i} className="notice-detail__callout">
              <NDI.Info />
              <div><strong>안내</strong> · {block.text}</div>
            </div>
          );
        return <p key={i}>{block.text}</p>;
      })}
    </div>
  );
}

function NoticeNav({ prev, next, onGo }) {
  return (
    <div className="notice-nav">
      <a
        href="#"
        className={`notice-nav__row ${prev ? "" : "notice-nav__row--disabled"}`}
        onClick={(e) => { e.preventDefault(); if (prev) onGo(prev); }}
      >
        <span className="notice-nav__direction">이전</span>
        {prev
          ? <span className="notice-nav__title">{prev.title}</span>
          : <span className="notice-nav__placeholder">이전 공지가 없어요</span>}
        <span className="notice-nav__arrow"><NDI.Up /></span>
      </a>
      <a
        href="#"
        className={`notice-nav__row ${next ? "" : "notice-nav__row--disabled"}`}
        onClick={(e) => { e.preventDefault(); if (next) onGo(next); }}
      >
        <span className="notice-nav__direction">다음</span>
        {next
          ? <span className="notice-nav__title">{next.title}</span>
          : <span className="notice-nav__placeholder">다음 공지가 없어요</span>}
        <span className="notice-nav__arrow"><NDI.Down /></span>
      </a>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const queryId = useMemo(getQueryId, []);

  // On mount: if URL has ?id=, sync to tweak (one-shot)
  useEffect(() => {
    if (queryId && queryId !== tweaks.noticeId) setTweak("noticeId", queryId);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const currentId = tweaks.noticeId;
  const notice = useMemo(() => window.getNoticeById(currentId), [currentId]);

  // newest-first ordering for prev/next (chronological neighbors)
  const sorted = useMemo(
    () => [...window.NOTICES].sort((a, b) => +new Date(b.createdAt) - +new Date(a.createdAt)),
    []
  );
  const idx = sorted.findIndex((n) => n.id === notice.id);
  const prev = idx > 0 ? sorted[idx - 1] : null; // newer (above in list)
  const next = idx < sorted.length - 1 ? sorted[idx + 1] : null; // older

  const onBack = () => { window.location.href = "NoticeList.html"; };
  const onShare = () => alert("링크를 복사했어요 (프로토타입)");
  const goNotice = (n) => {
    setTweak("noticeId", n.id);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };
  const goList = () => { window.location.href = "NoticeList.html"; };
  const scrollTop = () => window.scrollTo({ top: 0, behavior: "smooth" });

  const cls = TYPE_CLASS[notice.type] || "b-notice b-notice--general";

  return (
    <>
      <div className="shell shell--notice">
        <TopBar onBack={onBack} onShare={onShare} />

        <article>
          <header className="notice-detail__header">
            <div className="notice-row__badges">
              <span className={cls}>{TYPE_LABEL[notice.type] || "공지"}</span>
              {notice.pinned && <span className="b-notice b-notice--general">상단 고정</span>}
            </div>
            <h1 className="notice-detail__title">{notice.title}</h1>
            <div className="notice-detail__meta">
              <span>{notice.author}</span>
              <span className="notice-row__meta-dot" />
              <span>{window.formatNoticeDate(notice.createdAt)}</span>
              <span className="notice-row__meta-dot" />
              <span>조회 {notice.viewCount.toLocaleString()}</span>
            </div>
          </header>

          <Body body={notice.body} />

          <NoticeNav prev={prev} next={next} onGo={goNotice} />

          <div className="notice-footer-actions">
            <button onClick={goList}><NDI.List /> 목록으로</button>
            <button onClick={scrollTop}><NDI.Top /> 맨 위로</button>
          </div>
        </article>
      </div>

      <NoticeDetailTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function NoticeDetailTweaks({ tweaks, setTweak }) {
  const options = window.NOTICES.map((n) => ({
    value: n.id,
    label: `#${n.id} · ${n.title.length > 20 ? n.title.slice(0, 20) + "…" : n.title}`,
  }));
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="공지">
        <TweakSelect
          label="다른 공지 보기"
          value={tweaks.noticeId}
          options={options}
          onChange={(v) => setTweak("noticeId", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          하단의 이전/다음 카드로도 인접한 공지를 탐색할 수 있어요.
          긴 본문은 헤더(h3), 리스트(ul), 안내(callout) 블록으로 구성됩니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
