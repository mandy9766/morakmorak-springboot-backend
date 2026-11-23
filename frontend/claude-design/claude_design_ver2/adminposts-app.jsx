/* adminposts-app.jsx — S46+S47 게시글 관리 + HIDDEN 처리 (F114, F115) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "OPEN", label: "거래 가능" },
  { value: "RESERVED", label: "예약중" },
  { value: "COMPLETED", label: "완료" },
  { value: "HIDDEN", label: "숨김" },
  { value: "REPORTED", label: "신고 누적" },
];

const STATUS_LABEL = {
  OPEN: "거래 가능", RESERVED: "예약중", COMPLETED: "완료",
  HIDDEN: "숨김", CANCELED: "취소", IN_TRADE: "거래중",
};

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const PAGE = 8;
  const [showHideModal, setShowHideModal] = useState(tweaks.showHideModal);
  const [targetPost, setTargetPost] = useState(null);
  const [hideReason, setHideReason] = useState("");
  const [postsState, setPostsState] = useState(window.ADMIN_POSTS);

  React.useEffect(() => {
    setShowHideModal(tweaks.showHideModal);
    if (tweaks.showHideModal && !targetPost) setTargetPost(postsState[0]);
  }, [tweaks.showHideModal]);

  const filtered = useMemo(() => {
    let arr = postsState;
    if (filter === "REPORTED") arr = arr.filter(p => p.reportCount > 0);
    else if (filter !== "ALL") arr = arr.filter(p => p.status === filter);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(p => p.title.toLowerCase().includes(q) || p.author.toLowerCase().includes(q) || String(p.postId).includes(q));
    }
    return arr;
  }, [filter, search, postsState]);

  const counts = useMemo(() => ({
    ALL: postsState.length,
    OPEN: postsState.filter(p => p.status === "OPEN").length,
    RESERVED: postsState.filter(p => p.status === "RESERVED").length,
    COMPLETED: postsState.filter(p => p.status === "COMPLETED").length,
    HIDDEN: postsState.filter(p => p.status === "HIDDEN").length,
    REPORTED: postsState.filter(p => p.reportCount > 0).length,
  }), [postsState]);

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  const openHide = (p) => {
    setTargetPost(p);
    setHideReason("");
    setShowHideModal(true); setTweak("showHideModal", true);
  };
  const closeHide = () => { setShowHideModal(false); setTweak("showHideModal", false); };
  const confirmHide = () => {
    if (!targetPost) return;
    const next = postsState.map(p => p.postId === targetPost.postId
      ? { ...p, status: "HIDDEN", hiddenReason: hideReason || "관리자 처리" }
      : p);
    setPostsState(next);
    closeHide();
  };
  const restorePost = (p) => {
    setPostsState(postsState.map(x => x.postId === p.postId ? { ...x, status: "OPEN", hiddenReason: null } : x));
  };

  return (
    <>
      <AdminShell active="posts">
        <AdminTopBar
          breadcrumb="운영"
          title="게시글 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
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
                <option>전체 유형</option>
                <option>경매</option>
                <option>나눔</option>
              </select>
              <select className="adm-filter__select">
                <option>최근 등록순</option>
                <option>조회 많은순</option>
                <option>신고 많은순</option>
              </select>
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 70 }}>ID</th>
                  <th>게시글</th>
                  <th style={{ width: 60 }}>유형</th>
                  <th style={{ width: 100 }}>작성자</th>
                  <th style={{ width: 90 }}>상태</th>
                  <th style={{ width: 80 }} className="adm-table__cell--num">조회</th>
                  <th style={{ width: 70 }} className="adm-table__cell--num">신고</th>
                  <th style={{ width: 120 }}>등록일</th>
                  <th style={{ width: 130 }} className="adm-table__cell--actions"> </th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="9"><div className="adm-empty">결과가 없어요.</div></td></tr>
                )}
                {visible.map((p) => (
                  <tr key={p.postId}>
                    <td className="adm-table__id">#{p.postId}</td>
                    <td>
                      <div className="adm-table__row">
                        <div className="adm-table__thumb">{window.admThumbSvg(p.thumb)}</div>
                        <div style={{ minWidth: 0 }}>
                          <a href="#" className="adm-table__title-link" style={{ display: "block", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", maxWidth: 320 }}>
                            {p.title}
                          </a>
                          <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 1 }}>
                            {p.region}
                            {p.tradeType === "AUCTION" && p.currentPrice ? ` · ${window.admFormatPrice(p.currentPrice)}` : ""}
                          </div>
                        </div>
                      </div>
                    </td>
                    <td>
                      <span style={{ fontSize: 11, fontWeight: 700, padding: "2px 7px", borderRadius: 9999,
                        background: p.tradeType === "AUCTION" ? "var(--color-ink)" : "var(--color-primary)",
                        color: p.tradeType === "AUCTION" ? "#fff" : "var(--color-on-primary)" }}>
                        {p.tradeType === "AUCTION" ? "경매" : "나눔"}
                      </span>
                    </td>
                    <td style={{ fontSize: 12.5 }}>{p.author}</td>
                    <td><AdminPill kind={p.status.toLowerCase()}>{STATUS_LABEL[p.status] || p.status}</AdminPill></td>
                    <td className="adm-table__cell--num">{p.viewCount.toLocaleString()}</td>
                    <td className="adm-table__cell--num" style={{ color: p.reportCount > 0 ? "var(--color-negative-darkest)" : "inherit", fontWeight: p.reportCount > 0 ? 600 : 400 }}>
                      {p.reportCount > 0 ? `⚠ ${p.reportCount}` : "—"}
                    </td>
                    <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatDate(p.createdAt)}</td>
                    <td className="adm-table__cell--actions">
                      {p.status === "HIDDEN" ? (
                        <button className="adm-btn adm-btn--accent adm-btn--sm" onClick={() => restorePost(p)}>복구</button>
                      ) : (
                        <button className="adm-btn adm-btn--danger adm-btn--sm" onClick={() => openHide(p)}>숨김</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>

            <AdminPagi total={filtered.length} page={page} pageSize={PAGE} onPage={setPage} />
          </div>
        </div>
      </AdminShell>

      {showHideModal && targetPost && (
        <div className="adm-modal-backdrop" onClick={closeHide}>
          <div className="adm-modal" onClick={(e) => e.stopPropagation()}>
            <div className="adm-modal__head">
              <div className="adm-modal__title">게시글 숨김 처리 — S47</div>
              <button className="adm-modal__close" onClick={closeHide}><AdmI.X /></button>
            </div>
            <div className="adm-modal__body">
              <div style={{ display: "flex", gap: 12, marginBottom: 14, padding: 10, background: "var(--color-canvas-soft)", borderRadius: 10 }}>
                <div style={{ width: 48, height: 48, borderRadius: 8, overflow: "hidden", flexShrink: 0 }}>
                  {window.admThumbSvg(targetPost.thumb)}
                </div>
                <div style={{ minWidth: 0 }}>
                  <div style={{ fontSize: 13, fontWeight: 600, color: "var(--color-ink)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{targetPost.title}</div>
                  <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 2 }}>
                    #{targetPost.postId} · {targetPost.author}
                  </div>
                </div>
              </div>

              <div style={{ marginBottom: 12 }}>
                숨김 처리하면 일반 사용자에게 노출되지 않아요. 작성자에게 알림과 사유가 전달됩니다.
              </div>

              <label style={{ display: "block", fontSize: 12, fontWeight: 600, marginBottom: 6 }}>숨김 사유 (필수)</label>
              <select
                value={hideReason}
                onChange={(e) => setHideReason(e.target.value)}
                style={{ width: "100%", height: 36, padding: "0 10px", borderRadius: 8, border: "1px solid #e0ded9", fontSize: 13, marginBottom: 8 }}
              >
                <option value="">사유를 선택하세요</option>
                <option>광고·홍보·도배</option>
                <option>금지·불법 거래</option>
                <option>허위·과장 정보</option>
                <option>부적절한 내용</option>
                <option>사기 의심</option>
                <option>기타 (상세 입력)</option>
              </select>
              <textarea
                rows={3}
                placeholder="작성자에게 전달될 추가 메모 (선택)"
                style={{ width: "100%", border: "1px solid #e0ded9", borderRadius: 8, padding: 10, fontFamily: "var(--font-body)", fontSize: 13, resize: "vertical" }}
              />
            </div>
            <div className="adm-modal__foot">
              <button className="adm-btn adm-btn--ghost" onClick={closeHide}>취소</button>
              <button className="adm-btn adm-btn--danger" onClick={confirmHide} disabled={!hideReason}>
                숨김 처리
              </button>
            </div>
          </div>
        </div>
      )}

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakSelect label="filter" value={filter}
            options={FILTERS.map(f => ({value:f.value,label:f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); setPage(1); }} />
        </TweakSection>
        <TweakSection label="S47 숨김 처리 모달">
          <TweakToggle label="모달 표시" value={showHideModal}
            onChange={(v) => {
              setShowHideModal(v);
              setTweak("showHideModal", v);
              if (v) setTargetPost(postsState[0]);
            }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
