/* adminpayments-app.jsx — S51 결제 내역 관리 (F63, F120) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdminPagi, AdminPill, AdmI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "PAID", label: "성공" },
  { value: "FAILED", label: "실패" },
  { value: "CANCELED", label: "취소" },
];

const METHOD_LABEL = { CARD: "신용카드", BANK: "계좌이체", EASY: "간편결제" };
const STATUS_LABEL = { PAID: "성공", FAILED: "실패", CANCELED: "취소" };

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(1);
  const PAGE = 10;

  const payments = window.ADMIN_PAYMENTS;

  const filtered = useMemo(() => {
    let arr = payments;
    if (filter !== "ALL") arr = arr.filter(p => p.status === filter);
    if (search.trim()) {
      const q = search.trim().toLowerCase();
      arr = arr.filter(p =>
        p.paymentId.toLowerCase().includes(q) ||
        p.title.toLowerCase().includes(q) ||
        p.buyer.toLowerCase().includes(q) ||
        p.seller.toLowerCase().includes(q)
      );
    }
    return arr.slice().sort((a, b) => +new Date(b.paidAt) - +new Date(a.paidAt));
  }, [filter, search, payments]);

  const counts = useMemo(() => ({
    ALL: payments.length,
    PAID: payments.filter(p => p.status === "PAID").length,
    FAILED: payments.filter(p => p.status === "FAILED").length,
    CANCELED: payments.filter(p => p.status === "CANCELED").length,
  }), [payments]);

  const totalPaid = payments.filter(p => p.status === "PAID").reduce((s, p) => s + p.amount, 0);
  const totalFailed = payments.filter(p => p.status === "FAILED").reduce((s, p) => s + p.amount, 0);
  const successRate = Math.round(counts.PAID / Math.max(1, counts.PAID + counts.FAILED) * 100);

  const start = (page - 1) * PAGE;
  const visible = filtered.slice(start, start + PAGE);

  return (
    <>
      <AdminShell active="payments">
        <AdminTopBar
          breadcrumb="운영"
          title="결제 내역 관리"
          search={search}
          onSearch={(v) => { setSearch(v); setPage(1); }}
          right={<>
            <button className="adm-btn adm-btn--ghost">CSV 내보내기</button>
            <button className="adm-btn adm-btn--ghost">월별 정산</button>
          </>}
        />

        <div className="adm-content">
          <div style={{ marginBottom: 12, display: "flex", gap: 12 }}>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">누적 결제액</div>
              <div className="kpi-tile__value">{window.admFormatPrice(totalPaid)}</div>
              <div className="kpi-tile__sub">성공 결제 합계</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">결제 성공률</div>
              <div className="kpi-tile__value">{successRate}%</div>
              <div className="kpi-tile__sub">PAID / (PAID + FAILED)</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">실패 결제액</div>
              <div className="kpi-tile__value" style={{ color: "var(--color-negative-darkest)" }}>
                {window.admFormatPrice(totalFailed)}
              </div>
              <div className="kpi-tile__sub">재시도 필요</div>
            </div>
            <div className="kpi-tile" style={{ flex: 1 }}>
              <div className="kpi-tile__label">취소 결제</div>
              <div className="kpi-tile__value">{counts.CANCELED}건</div>
              <div className="kpi-tile__sub">환불 완료</div>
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
                <option>전체 결제수단</option>
                <option>신용카드</option>
                <option>계좌이체</option>
                <option>간편결제</option>
              </select>
              <input type="date" className="adm-filter__select" defaultValue="2026-05-01" />
              <span style={{ color: "var(--color-mute)", fontSize: 12 }}>~</span>
              <input type="date" className="adm-filter__select" defaultValue="2026-05-27" />
            </div>

            <table className="adm-table">
              <thead>
                <tr>
                  <th style={{ width: 170 }}>결제 ID</th>
                  <th>거래</th>
                  <th style={{ width: 100 }}>구매자</th>
                  <th style={{ width: 100 }}>판매자</th>
                  <th style={{ width: 90 }}>수단</th>
                  <th style={{ width: 80 }}>상태</th>
                  <th style={{ width: 120 }} className="adm-table__cell--num">금액</th>
                  <th style={{ width: 140 }}>결제 시각</th>
                </tr>
              </thead>
              <tbody>
                {visible.length === 0 && (
                  <tr><td colSpan="8"><div className="adm-empty">결과가 없어요.</div></td></tr>
                )}
                {visible.map((p) => (
                  <tr key={p.paymentId} className="adm-table__clickable">
                    <td className="adm-table__id">{p.paymentId}</td>
                    <td>
                      <div style={{ fontSize: 13, fontWeight: 500 }}>{p.title}</div>
                      {p.failReason && (
                        <div style={{ fontSize: 11, color: "var(--color-negative-darkest)", marginTop: 2 }}>
                          {p.failReason}
                        </div>
                      )}
                    </td>
                    <td style={{ fontSize: 12.5 }}>{p.buyer}</td>
                    <td style={{ fontSize: 12.5 }}>{p.seller}</td>
                    <td style={{ fontSize: 12, color: "var(--color-body)" }}>{METHOD_LABEL[p.method] || p.method}</td>
                    <td><AdminPill kind={p.status.toLowerCase()}>{STATUS_LABEL[p.status]}</AdminPill></td>
                    <td className="adm-table__cell--num" style={{
                      fontWeight: 700,
                      color: p.status === "PAID" ? "var(--color-ink)"
                        : p.status === "FAILED" ? "var(--color-negative-darkest)"
                        : "var(--color-mute)",
                      textDecoration: p.status === "CANCELED" ? "line-through" : "none",
                    }}>
                      {window.admFormatPrice(p.amount)}
                    </td>
                    <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatDateTime(p.paidAt)}</td>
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
