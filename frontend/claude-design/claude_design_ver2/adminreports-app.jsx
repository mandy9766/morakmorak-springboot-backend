/* adminreports-app.jsx — S48 신고 관리 목록 (F116) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "PENDING", label: "처리 대기" },
  { value: "ACCEPTED", label: "승인" },
  { value: "REJECTED", label: "반려" },
  { value: "ALL", label: "전체" },
];

const TYPE_FILTERS = [
  { value: "ALL", label: "전체 유형" },
  { value: "POST", label: "게시글" },
  { value: "USER", label: "유저" },
  { value: "CHAT", label: "채팅" },
];

const STATUS_LABEL = { PENDING: "대기", ACCEPTED: "승인", REJECTED: "반려" };

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "PENDING");
  const [typeFilter, setTypeFilter] = useState("ALL");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const PAGE = 10;

  const reports = window.ADMIN_REPORTS;

  const filtered = useMemo(() => {
    let arr = reports;
    if (filter !== "ALL") arr = arr.filter(r => r.status === filter);
    if (typeFilter !== "ALL") arr = arr.filter(r => r.targetType === typeFilter);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(r =>
        r.target.toLowerCase().includes(q) ||
        r.reporter.toLowerCase().includes(q) ||
        r.reportId.toLowerCase().includes(q)
      );
    }
    return arr.slice().sort((a, b) => +new Date(b.createdAt) - +new Date(a.createdAt));
  }, [filter, typeFilter, search, reports]);

  const counts = useMemo(() => ({
    PENDING: reports.filter(r => r.status === "PENDING").length,
    ACCEPTED: reports.filter(r => r.status === "ACCEPTED").length,
    REJECTED: reports.filter(r => r.status === "REJECTED").length,
    ALL: reports.length,
  }), [reports]);

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  return (
    <>
      <AdminShell active="reports">
        <AdminTopBar
          breadcrumb="안전"
          title="신고 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
          right={<>
            <a href="AdminPosts.html" className="adm-btn adm-btn--ghost">게시글 관리</a>
          </>}
        />

        <div className="adm-content">
          <div style={{ marginBottom: 12, display: "flex", gap: 12 }}>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">처리 대기</div>
              <div className="kpi-tile__value">{counts.PENDING}</div>
              <div className="kpi-tile__sub">24시간 내 처리 필요</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">이번 주 승인</div>
              <div className="kpi-tile__value">{counts.ACCEPTED}</div>
              <div className="kpi-tile__sub">신고 사실로 확인</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">이번 주 반려</div>
              <div className="kpi-tile__value">{counts.REJECTED}</div>
              <div className="kpi-tile__sub">근거 부족·정상 게시</div>
            </div>
          </div>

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
              <select className="adm-filter__select" value={typeFilter} onChange={(e) => { setTypeFilter(e.target.value); setPage(1); }}>
                {TYPE_FILTERS.map(f => <option key={f.value} value={f.value}>{f.label}</option>)}
              </select>
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 150 }}>신고 ID</th>
                  <th style={{ width: 80 }}>대상</th>
                  <th>신고 대상 / 사유</th>
                  <th style={{ width: 110 }}>신고자</th>
                  <th style={{ width: 80 }}>상태</th>
                  <th style={{ width: 110 }}>접수</th>
                  <th style={{ width: 80 }} className="adm-table__cell--actions"> </th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="7"><div className="adm-empty">신고가 없어요.</div></td></tr>
                )}
                {visible.map((r) => (
                  <tr key={r.reportId} className="adm-table__clickable"
                      onClick={() => window.location.href = `AdminReportDetail.html?id=${r.reportId}`}>
                    <td className="adm-table__id">{r.reportId}</td>
                    <td>
                      <span style={{
                        fontSize: 11, padding: "3px 8px", borderRadius: 9999,
                        background: r.targetType === "POST" ? "#d8ecd8"
                          : r.targetType === "USER" ? "#cfdbe8"
                          : "#fbe9bd",
                        color: r.targetType === "POST" ? "var(--color-positive-deep)"
                          : r.targetType === "USER" ? "#1a3a4a"
                          : "#5a4626",
                        fontWeight: 700,
                      }}>{r.targetType}</span>
                    </td>
                    <td>
                      <div style={{ fontWeight: 600, fontSize: 13, color: "var(--color-ink)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", maxWidth: 360 }}>
                        {r.target}
                      </div>
                      <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 2 }}>
                        {r.reasonLabel}
                      </div>
                    </td>
                    <td style={{ fontSize: 12.5 }}>{r.reporter}</td>
                    <td><AdminPill kind={r.status.toLowerCase()}>{STATUS_LABEL[r.status]}</AdminPill></td>
                    <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatRel(r.createdAt)}</td>
                    <td className="adm-table__cell--actions">
                      <a href={`AdminReportDetail.html?id=${r.reportId}`} className="adm-btn adm-btn--ghost adm-btn--sm">처리</a>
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
