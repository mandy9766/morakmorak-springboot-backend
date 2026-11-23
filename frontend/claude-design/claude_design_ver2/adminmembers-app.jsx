/* adminmembers-app.jsx — S44 회원 관리 목록 (F111) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminAvatar, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "ACTIVE", label: "활성" },
  { value: "SUSPENDED", label: "정지" },
  { value: "WITHDRAWN", label: "탈퇴" },
  { value: "ADMIN", label: "관리자" },
  { value: "REPORTED", label: "신고 누적" },
];

const STATUS_LABEL = {
  ACTIVE: "활성",
  SUSPENDED: "정지",
  WITHDRAWN: "탈퇴",
};

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const PAGE = 8;

  const members = window.ADMIN_MEMBERS;

  const filtered = useMemo(() => {
    let arr = members;
    if (filter === "ADMIN") arr = arr.filter(m => m.role === "ADMIN");
    else if (filter === "REPORTED") arr = arr.filter(m => m.reportCount > 0);
    else if (filter !== "ALL") arr = arr.filter(m => m.status === filter);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(m =>
        m.nickname.toLowerCase().includes(q) ||
        m.email.toLowerCase().includes(q) ||
        String(m.memberId).includes(q)
      );
    }
    return arr;
  }, [filter, search, members]);

  const counts = useMemo(() => ({
    ALL: members.length,
    ACTIVE: members.filter(m => m.status === "ACTIVE").length,
    SUSPENDED: members.filter(m => m.status === "SUSPENDED").length,
    WITHDRAWN: members.filter(m => m.status === "WITHDRAWN").length,
    ADMIN: members.filter(m => m.role === "ADMIN").length,
    REPORTED: members.filter(m => m.reportCount > 0).length,
  }), [members]);

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  return (
    <>
      <AdminShell active="members">
        <AdminTopBar
          breadcrumb="운영"
          title="회원 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
          right={<>
            <button className="adm-btn adm-btn--ghost">CSV 내보내기</button>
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
              <select className="adm-filter__select" defaultValue="recent">
                <option value="recent">최근 가입순</option>
                <option value="trades">거래 많은순</option>
                <option value="temp">매너 온도순</option>
                <option value="reports">신고 많은순</option>
              </select>
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 70 }}>ID</th>
                  <th>회원</th>
                  <th>지역</th>
                  <th style={{ width: 80 }}>상태</th>
                  <th style={{ width: 80 }} className="adm-table__cell--num">매너</th>
                  <th style={{ width: 80 }} className="adm-table__cell--num">거래</th>
                  <th style={{ width: 80 }} className="adm-table__cell--num">신고</th>
                  <th style={{ width: 120 }}>가입일</th>
                  <th style={{ width: 100 }} className="adm-table__cell--actions"> </th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="9"><div className="adm-empty">
                    <div className="adm-empty__icon"><AdmI.EmptyBox /></div>
                    검색 결과가 없어요.
                  </div></td></tr>
                )}
                {visible.map((m) => (
                  <tr key={m.memberId} className="adm-table__clickable"
                      onClick={() => window.location.href = `AdminMemberDetail.html?id=${m.memberId}`}>
                    <td className="adm-table__id">#{m.memberId}</td>
                    <td>
                      <div className="adm-table__row">
                        <AdminAvatar name={m.nickname} />
                        <div style={{ minWidth: 0 }}>
                          <div style={{ fontWeight: 600, fontSize: 13.5, color: "var(--color-ink)", display: "flex", gap: 6, alignItems: "center" }}>
                            {m.nickname}
                            {m.role === "ADMIN" && <AdminPill kind="admin">ADMIN</AdminPill>}
                          </div>
                          <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 1 }}>{m.email}</div>
                        </div>
                      </div>
                    </td>
                    <td style={{ fontSize: 12.5, color: "var(--color-body)" }}>{m.region}</td>
                    <td>
                      <AdminPill kind={m.status.toLowerCase()}>
                        {STATUS_LABEL[m.status]}
                      </AdminPill>
                    </td>
                    <td className="adm-table__cell--num">{m.temperature.toFixed(1)}°</td>
                    <td className="adm-table__cell--num">{m.tradeCount}</td>
                    <td className="adm-table__cell--num" style={{ color: m.reportCount > 3 ? "var(--color-negative-darkest)" : "inherit", fontWeight: m.reportCount > 0 ? 600 : 400 }}>
                      {m.reportCount > 0 ? `⚠ ${m.reportCount}` : "—"}
                    </td>
                    <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatDate(m.joinedAt)}</td>
                    <td className="adm-table__cell--actions">
                      <a href={`AdminMemberDetail.html?id=${m.memberId}`} className="adm-btn adm-btn--ghost adm-btn--sm">상세</a>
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
