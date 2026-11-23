/* admindashboard-app.jsx — S43 관리자 대시보드 (F110) */
const { AdminShell, AdminTopBar, AdminPill, AdmI } = window;

function Sparkline({ data, color = "var(--color-ink)", fill = "rgba(20,17,13,0.06)" }) {
  if (!data || data.length < 2) return null;
  const W = 280, H = 70, P = 4;
  const min = Math.min(...data);
  const max = Math.max(...data);
  const range = Math.max(1, max - min);
  const step = (W - 2 * P) / (data.length - 1);
  const pts = data.map((v, i) => [P + i * step, H - P - ((v - min) / range) * (H - 2 * P)]);
  const path = pts.map(([x, y], i) => `${i === 0 ? "M" : "L"}${x.toFixed(1)} ${y.toFixed(1)}`).join(" ");
  const area = `${path} L${pts.at(-1)[0]} ${H - P} L${pts[0][0]} ${H - P} Z`;
  return (
    <svg viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="none" style={{ width: "100%", height: 70, marginTop: 6 }}>
      <path d={area} fill={fill} />
      <path d={path} stroke={color} strokeWidth="2" fill="none" strokeLinejoin="round" strokeLinecap="round" />
    </svg>
  );
}

function KpiTile({ label, value, sub, delta, icon, accent, danger }) {
  const Icon = icon;
  const tone = delta == null ? null : delta >= 0 ? "" : "kpi-tile__delta--down";
  return (
    <div className={`kpi-tile ${accent ? "kpi-tile--accent" : ""} ${danger ? "kpi-tile--danger" : ""}`}>
      <div className="kpi-tile__label">{label}</div>
      <div className="kpi-tile__value">{value}</div>
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
        <span className="kpi-tile__sub">{sub}</span>
        {delta != null && (
          <span className={`kpi-tile__delta ${tone}`}>
            {delta >= 0 ? "▲" : "▼"} {Math.abs(delta)}{typeof delta === "number" && delta % 1 === 0 ? "" : ""}
            {label.includes("결제") ? "%" : ""}
          </span>
        )}
      </div>
      {Icon && <div className="kpi-tile__icon"><Icon /></div>}
    </div>
  );
}

function App() {
  const k = window.ADMIN_KPI;
  const trend = window.TREND;
  const recent = window.RECENT_ACTIVITY;

  const pendingReports = window.ADMIN_REPORTS.filter(r => r.status === "PENDING");
  const activeAuctions = window.ADMIN_AUCTIONS.filter(a => a.status === "OPEN").slice(0, 5);
  const recentPayments = window.ADMIN_PAYMENTS.slice(0, 5);

  return (
    <>
      <AdminShell active="dashboard">
        <AdminTopBar
          breadcrumb="운영"
          title="대시보드"
          right={<>
            <span style={{ fontSize: 12, color: "var(--color-mute)" }}>
              마지막 업데이트 {window.admFormatRel(Date.now() - 60000)}
            </span>
            <button className="adm-btn adm-btn--ghost">새로고침</button>
          </>}
        />
        <div className="adm-content">
          <div className="kpi-grid">
            <KpiTile label="전체 회원" value={k.totalMembers.toLocaleString()}
              sub={`오늘 +${k.newMembersToday}명 가입`} delta={k.membersDelta} icon={AdmI.User} />
            <KpiTile label="누적 게시글" value={k.totalPosts.toLocaleString()}
              sub="오늘 등록 84건" delta={k.postsDelta} icon={AdmI.Post} />
            <KpiTile label="진행중 경매" value={k.activeAuctions}
              sub="실시간 입찰 가능" delta={k.auctionsDelta} icon={AdmI.Auction} accent />
            <KpiTile label="신고 대기" value={k.pendingReports}
              sub="24시간 내 처리 필요" delta={k.reportsDelta} icon={AdmI.Report} danger />
            <KpiTile label="오늘 결제" value={window.admFormatPrice(k.paymentToday)}
              sub="결제 성공률 96.4%" delta={k.paymentDelta} icon={AdmI.Payment} />
          </div>

          <div className="dash-grid" style={{ marginBottom: 16 }}>
            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">최근 14일 신규 가입자</span>
                <span className="adm-card__sub">
                  평균 {Math.round(trend.reduce((s, t) => s + t.members, 0) / trend.length)}명/일
                </span>
              </div>
              <div style={{ padding: "14px 18px 18px" }}>
                <Sparkline data={trend.map(t => t.members)} color="var(--color-ink)" fill="rgba(20,17,13,0.06)" />
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 10.5, color: "var(--color-mute)", marginTop: 4 }}>
                  <span>{trend[0].date.toLocaleDateString("ko-KR", { month: "numeric", day: "numeric" })}</span>
                  <span>오늘</span>
                </div>
              </div>
            </div>

            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">최근 14일 게시글 등록</span>
                <span className="adm-card__sub">
                  평균 {Math.round(trend.reduce((s, t) => s + t.posts, 0) / trend.length)}건/일
                </span>
              </div>
              <div style={{ padding: "14px 18px 18px" }}>
                <Sparkline data={trend.map(t => t.posts)} color="var(--color-primary-neutral)" fill="rgba(232,184,150,0.15)" />
                <div style={{ display: "flex", justifyContent: "space-between", fontSize: 10.5, color: "var(--color-mute)", marginTop: 4 }}>
                  <span>{trend[0].date.toLocaleDateString("ko-KR", { month: "numeric", day: "numeric" })}</span>
                  <span>오늘</span>
                </div>
              </div>
            </div>
          </div>

          <div className="dash-grid">
            {/* Pending reports */}
            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">처리 대기 중인 신고 ({pendingReports.length})</span>
                <a href="AdminReports.html" className="adm-card__sub" style={{ marginLeft: "auto", color: "var(--color-ink)", textDecoration: "none" }}>전체 보기 →</a>
              </div>
              <table className="adm-table">
                <tbody>
                  {pendingReports.slice(0, 4).map((r) => (
                    <tr key={r.reportId} className="adm-table__clickable" onClick={() => window.location.href = `AdminReportDetail.html?id=${r.reportId}`}>
                      <td><AdminPill kind="pending">대기</AdminPill></td>
                      <td>
                        <div style={{ fontWeight: 600, fontSize: 13 }}>{r.reasonLabel}</div>
                        <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 1 }}>
                          {r.targetType} · {r.target}
                        </div>
                      </td>
                      <td style={{ textAlign: "right", fontSize: 11.5, color: "var(--color-mute)" }}>
                        {window.admFormatRel(r.createdAt)}
                      </td>
                    </tr>
                  ))}
                  {pendingReports.length === 0 && (
                    <tr><td colSpan="3"><div className="adm-empty">신고 대기 없음</div></td></tr>
                  )}
                </tbody>
              </table>
            </div>

            {/* Active auctions */}
            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">실시간 진행 경매 ({activeAuctions.length})</span>
                <a href="AdminAuctions.html" className="adm-card__sub" style={{ marginLeft: "auto", color: "var(--color-ink)", textDecoration: "none" }}>전체 보기 →</a>
              </div>
              <table className="adm-table">
                <tbody>
                  {activeAuctions.map((a) => (
                    <tr key={a.postId} className="adm-table__clickable">
                      <td style={{ width: "55%" }}>
                        <div style={{ fontWeight: 600, fontSize: 13 }}>{a.title}</div>
                        <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 1 }}>{a.seller} · 입찰 {a.bidCount}</div>
                      </td>
                      <td className="adm-table__cell--num">{window.admFormatPrice(a.currentPrice)}</td>
                      <td style={{ textAlign: "right", fontSize: 11.5, color: "var(--color-mute)" }}>
                        {window.admFormatRel(a.endAt).replace("전", "후")} 마감
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>

          <div className="dash-grid" style={{ marginTop: 16 }}>
            {/* Recent payments */}
            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">최근 결제</span>
                <a href="AdminPayments.html" className="adm-card__sub" style={{ marginLeft: "auto", color: "var(--color-ink)", textDecoration: "none" }}>전체 보기 →</a>
              </div>
              <table className="adm-table">
                <tbody>
                  {recentPayments.map((p) => (
                    <tr key={p.paymentId}>
                      <td className="adm-table__id">{p.paymentId}</td>
                      <td style={{ fontSize: 12.5 }}>{p.buyer} → {p.seller}</td>
                      <td className="adm-table__cell--num">{window.admFormatPrice(p.amount)}</td>
                      <td>
                        <AdminPill kind={p.status.toLowerCase()}>
                          {p.status === "PAID" ? "성공" : p.status === "FAILED" ? "실패" : "취소"}
                        </AdminPill>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {/* Activity */}
            <div className="adm-card">
              <div className="adm-card__head">
                <span className="adm-card__title">최근 운영 활동</span>
              </div>
              <div style={{ padding: "8px 4px 12px" }}>
                {recent.map((r) => (
                  <div key={r.id} style={{
                    display: "flex", alignItems: "center", gap: 12, padding: "10px 18px",
                    borderTop: "1px solid #f3f1ed",
                  }}>
                    <div style={{
                      width: 6, height: 6, borderRadius: "50%",
                      background: r.kind === "report" ? "var(--color-negative-deep)"
                        : r.kind === "member" ? "#5a4626"
                        : r.kind === "payment" ? "var(--color-positive-deep)"
                        : "var(--color-primary-neutral)",
                      flexShrink: 0,
                    }} />
                    <span style={{ fontSize: 12.5, flex: 1 }}>{r.text}</span>
                    <span style={{ fontSize: 11.5, color: "var(--color-mute)" }}>{window.admFormatRel(r.at)}</span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        </div>
      </AdminShell>
      <TweaksPanel title="Tweaks" />
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
