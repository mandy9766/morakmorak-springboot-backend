/* adminnotices-app.jsx — S52 공지사항 관리 목록 (F121) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "PUBLISHED", label: "게시중" },
  { value: "DRAFT", label: "작성중" },
  { value: "PINNED", label: "상단고정" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [search, setSearch] = useState("");
  const [notices, setNotices] = useState(window.ADMIN_NOTICES);
  const [page, setPage] = useState(1);
  const PAGE = 10;

  const filtered = useMemo(() => {
    let arr = notices;
    if (filter === "PUBLISHED") arr = arr.filter(n => n.published);
    else if (filter === "DRAFT") arr = arr.filter(n => !n.published);
    else if (filter === "PINNED") arr = arr.filter(n => n.pinned);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(n => n.title.toLowerCase().includes(q));
    }
    return arr.slice().sort((a, b) => (b.pinned - a.pinned) || (+new Date(b.updatedAt) - +new Date(a.updatedAt)));
  }, [filter, search, notices]);

  const counts = useMemo(() => ({
    ALL: notices.length,
    PUBLISHED: notices.filter(n => n.published).length,
    DRAFT: notices.filter(n => !n.published).length,
    PINNED: notices.filter(n => n.pinned).length,
  }), [notices]);

  const togglePin = (id) => setNotices(notices.map(n => n.noticeId === id ? { ...n, pinned: !n.pinned } : n));
  const togglePublished = (id) => setNotices(notices.map(n => n.noticeId === id ? { ...n, published: !n.published } : n));
  const deleteNotice = (id) => {
    if (confirm("이 공지를 삭제할까요? 삭제 후 복구할 수 없어요.")) {
      setNotices(notices.filter(n => n.noticeId !== id));
    }
  };

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  return (
    <>
      <AdminShell active="notices">
        <AdminTopBar
          breadcrumb="안전"
          title="공지사항 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
          right={<>
            <a href="AdminNoticeEdit.html" className="adm-btn adm-btn--primary">
              <AdmI.Plus /> 새 공지 작성
            </a>
          </>}
        />

        <div className="adm-content">
          <div className="adm-card">
            <div className="adm-filter">
              {FILTERS.map((f) => (
                <button key={f.value}
                  className={`adm-chip ${filter === f.value ? "adm-chip--active" : ""}`}
                  onClick={() => { setFilter(f.value); setTweak("filter", f.value); setPage(1); }}>
                  {f.label} <span className="adm-chip__count">{counts[f.value]}</span>
                </button>
              ))}
              <div className="adm-filter__spacer" />
              <select className="adm-filter__select">
                <option>최근 수정순</option>
                <option>조회 많은순</option>
              </select>
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 60 }}>ID</th>
                  <th style={{ width: 40 }}> </th>
                  <th>제목</th>
                  <th style={{ width: 90 }}>상태</th>
                  <th style={{ width: 90 }} className="adm-table__cell--num">조회</th>
                  <th style={{ width: 130 }}>최근 수정</th>
                  <th style={{ width: 200 }} className="adm-table__cell--actions"> </th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="7"><div className="adm-empty">공지가 없어요.</div></td></tr>
                )}
                {visible.map((n) => (
                  <tr key={n.noticeId}>
                    <td className="adm-table__id">#{n.noticeId}</td>
                    <td>
                      <button
                        onClick={() => togglePin(n.noticeId)}
                        title={n.pinned ? "고정 해제" : "상단 고정"}
                        style={{
                          background: "transparent", border: 0, cursor: "pointer",
                          color: n.pinned ? "var(--color-primary-neutral)" : "var(--color-mute)",
                          fontSize: 16,
                        }}>
                        {n.pinned ? "📌" : "○"}
                      </button>
                    </td>
                    <td>
                      <a href={`AdminNoticeEdit.html?id=${n.noticeId}`} className="adm-table__title-link" style={{ fontWeight: n.pinned ? 700 : 500 }}>
                        {n.title}
                      </a>
                      <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 2, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", maxWidth: 480 }}>
                        {n.body}
                      </div>
                    </td>
                    <td>
                      {n.published
                        ? <AdminPill kind="paid">게시중</AdminPill>
                        : <AdminPill kind="canceled">작성중</AdminPill>}
                    </td>
                    <td className="adm-table__cell--num">{n.viewCount.toLocaleString()}</td>
                    <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatDateTime(n.updatedAt)}</td>
                    <td className="adm-table__cell--actions">
                      <button
                        onClick={() => togglePublished(n.noticeId)}
                        className="adm-btn adm-btn--ghost adm-btn--sm">
                        {n.published ? "비공개" : "게시"}
                      </button>
                      <a href={`AdminNoticeEdit.html?id=${n.noticeId}`} className="adm-btn adm-btn--ghost adm-btn--sm">수정</a>
                      <button onClick={() => deleteNotice(n.noticeId)} className="adm-btn adm-btn--ghost adm-btn--sm" style={{ color: "var(--color-negative-darkest)" }}>
                        삭제
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            <AdminPagi total={filtered.length} page={page} pageSize={PAGE} onPage={setPage} />
          </div>
        </div>
      </AdminShell>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakSelect label="filter" value={filter}
            options={FILTERS.map(f => ({value:f.value,label:f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); setPage(1); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
