/* adminauctions-app.jsx — S50 경매 관리 목록 (F119) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "OPEN", label: "진행중" },
  { value: "SOLD", label: "완료(낙찰)" },
  { value: "FAILED", label: "유찰" },
  { value: "CANCELED", label: "취소" },
];

const STATUS_LABEL = { OPEN: "진행중", SOLD: "낙찰", FAILED: "유찰", CANCELED: "취소" };

function endRel(iso) {
  const diff = new Date(iso).getTime() - Date.now();
  if (diff <= 0) return `${window.admFormatDate(iso)} 마감`;
  const MIN = 60000, HOUR = 60 * MIN, DAY = 24 * HOUR;
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 후 마감`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 후 마감`;
  return `${Math.floor(diff / DAY)}일 후 마감`;
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const PAGE = 8;

  const auctions = window.ADMIN_AUCTIONS;

  const filtered = useMemo(() => {
    let arr = auctions;
    if (filter !== "ALL") arr = arr.filter(a => a.status === filter);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(a => a.title.toLowerCase().includes(q) || a.seller.toLowerCase().includes(q));
    }
    return arr;
  }, [filter, search, auctions]);

  const counts = useMemo(() => ({
    ALL: auctions.length,
    OPEN: auctions.filter(a => a.status === "OPEN").length,
    SOLD: auctions.filter(a => a.status === "SOLD").length,
    FAILED: auctions.filter(a => a.status === "FAILED").length,
    CANCELED: auctions.filter(a => a.status === "CANCELED").length,
  }), [auctions]);

  const totalVolume = auctions.filter(a => a.status === "SOLD").reduce((s, a) => s + a.currentPrice, 0);

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  return (
    <>
      <AdminShell active="auctions">
        <AdminTopBar
          breadcrumb="운영"
          title="경매 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
          right={<button className="adm-btn adm-btn--ghost">CSV 내보내기</button>}
        />

        <div className="adm-content">
          <div style={{ marginBottom: 12, display: "flex", gap: 12 }}>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">진행중 경매</div>
              <div className="kpi-tile__value">{counts.OPEN}</div>
              <div className="kpi-tile__sub">실시간 입찰 가능</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">누적 낙찰</div>
              <div className="kpi-tile__value">{counts.SOLD}</div>
              <div className="kpi-tile__sub">전체 기간</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">누적 거래 금액</div>
              <div className="kpi-tile__value">{window.admFormatPrice(totalVolume)}</div>
              <div className="kpi-tile__sub">낙찰 기준</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">유찰률</div>
              <div className="kpi-tile__value">
                {Math.round(counts.FAILED / Math.max(1, counts.SOLD + counts.FAILED) * 100)}%
              </div>
              <div className="kpi-tile__sub">유찰 / (유찰 + 낙찰)</div>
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
              <select className="adm-filter__select">
                <option>최근 등록순</option>
                <option>마감 임박순</option>
                <option>입찰 많은순</option>
                <option>거래액 큰순</option>
              </select>
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 80 }}>경매 ID</th>
                  <th>경매</th>
                  <th style={{ width: 110 }}>판매자</th>
                  <th style={{ width: 90 }}>상태</th>
                  <th style={{ width: 110 }} className="adm-table__cell--num">현재가</th>
                  <th style={{ width: 70 }} className="adm-table__cell--num">입찰</th>
                  <th style={{ width: 140 }}>마감</th>
                  <th style={{ width: 90 }} className="adm-table__cell--actions"> </th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="8"><div className="adm-empty">결과가 없어요.</div></td></tr>
                )}
                {visible.map((a) => {
                  const isOpen = a.status === "OPEN";
                  const urgent = isOpen && (new Date(a.endAt).getTime() - Date.now()) < 3600000;
                  return (
                    <tr key={a.postId} className="adm-table__clickable">
                      <td className="adm-table__id">#{a.postId}</td>
                      <td>
                        <a href="#" className="adm-table__title-link">{a.title}</a>
                        <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 1 }}>
                          시작가 {window.admFormatPrice(a.startPrice)}
                          {a.failReason && <> · <span style={{ color: "var(--color-negative-darkest)" }}>{a.failReason}</span></>}
                        </div>
                      </td>
                      <td style={{ fontSize: 12.5 }}>{a.seller}</td>
                      <td><AdminPill kind={a.status.toLowerCase()}>{STATUS_LABEL[a.status]}</AdminPill></td>
                      <td className="adm-table__cell--num" style={{ fontWeight: 600 }}>
                        {a.currentPrice ? window.admFormatPrice(a.currentPrice) : "—"}
                      </td>
                      <td className="adm-table__cell--num">{a.bidCount}</td>
                      <td style={{ fontSize: 12, color: urgent ? "var(--color-negative-darkest)" : "var(--color-mute)", fontWeight: urgent ? 700 : 400 }}>
                        {endRel(a.endAt)}
                      </td>
                      <td className="adm-table__cell--actions">
                        <a href="#" className="adm-btn adm-btn--ghost adm-btn--sm">상세</a>
                      </td>
                    </tr>
                  );
                })}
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
