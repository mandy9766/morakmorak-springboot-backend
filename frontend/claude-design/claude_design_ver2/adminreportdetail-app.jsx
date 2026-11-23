/* adminreportdetail-app.jsx — S49 신고 상세/처리 (F117, F118, F103) */
const { useState } = React;
const { AdminShell, AdminTopBar, AdminAvatar, AdminPill, AdmI } = window;

const STATUS_LABEL = { PENDING: "대기", ACCEPTED: "승인", REJECTED: "반려" };

const POST_ACTIONS = [
  { id: "HIDE_POST", label: "게시글 숨김 처리", desc: "일반 사용자에게 노출 차단" },
  { id: "SUSPEND_USER_7", label: "작성자 7일 정지", desc: "단기 이용 제한" },
  { id: "SUSPEND_USER_30", label: "작성자 30일 정지", desc: "재발 시 영구 정지 사전 경고" },
  { id: "WARN", label: "주의 안내만 전달", desc: "정지 없이 안내 메시지" },
];

const REJECT_REASONS = [
  { id: "NOT_VIOLATION", label: "정책 위반 아님" },
  { id: "INSUFFICIENT", label: "근거 부족" },
  { id: "DUPLICATE", label: "중복 신고" },
  { id: "ALREADY_HANDLED", label: "이미 처리됨" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const reports = window.ADMIN_REPORTS;
  const params = new URLSearchParams(window.location.search);
  const initial = reports.find(r => r.reportId === params.get("id")) || reports[1]; // PENDING by default

  const [report, setReport] = useState(initial);
  const [resolveAction, setResolveAction] = useState(tweaks.resolveAction || "");
  const [resolveNote, setResolveNote] = useState("");
  const [rejectReason, setRejectReason] = useState("");
  const [mode, setMode] = useState("accept"); // accept | reject

  const onAccept = () => {
    setReport({ ...report, status: "ACCEPTED", resolvedAt: new Date().toISOString(), resolveNote });
  };
  const onReject = () => {
    setReport({ ...report, status: "REJECTED", resolvedAt: new Date().toISOString(), resolveNote: rejectReason });
  };

  return (
    <>
      <AdminShell active="reports">
        <AdminTopBar
          breadcrumb={<>안전 · <a href="AdminReports.html" style={{ color: "var(--color-body)", textDecoration: "none" }}>신고 관리</a></>}
          title={`신고 처리 — ${report.reportId}`}
          right={<>
            <a href="AdminReports.html" className="adm-btn adm-btn--ghost"><AdmI.ArrowL /> 목록으로</a>
          </>}
        />

        <div className="adm-content">
          <div className="adm-detail">
            <div className="adm-detail__main">
              {/* Status banner */}
              <div className="adm-card" style={{
                borderLeft: `4px solid ${report.status === "PENDING" ? "#b8975c"
                  : report.status === "ACCEPTED" ? "var(--color-positive-deep)"
                  : "var(--color-negative-darkest)"}`,
                background: report.status === "PENDING" ? "#fbf4e3"
                  : report.status === "ACCEPTED" ? "#eaf5ea"
                  : "#f9eaea",
              }}>
                <div style={{ padding: "14px 18px", display: "flex", alignItems: "center", justifyContent: "space-between" }}>
                  <div>
                    <div style={{ fontSize: 12.5, color: "var(--color-mute)", marginBottom: 2 }}>처리 상태</div>
                    <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                      <AdminPill kind={report.status.toLowerCase()}>{STATUS_LABEL[report.status]}</AdminPill>
                      <span style={{ fontWeight: 600, fontSize: 14 }}>
                        {report.status === "PENDING"
                          ? "검토가 필요한 신고입니다."
                          : report.status === "ACCEPTED"
                            ? `${window.admFormatDateTime(report.resolvedAt)} 승인 처리됨`
                            : `${window.admFormatDateTime(report.resolvedAt)} 반려 처리됨`}
                      </span>
                    </div>
                  </div>
                  <div style={{ fontSize: 12, color: "var(--color-mute)" }}>
                    접수 {window.admFormatDateTime(report.createdAt)}
                  </div>
                </div>
              </div>

              {/* Report content */}
              <div className="adm-card">
                <div className="adm-card__head">
                  <span className="adm-card__title">신고 내용</span>
                </div>
                <dl className="adm-keyval">
                  <dt>신고 ID</dt><dd>{report.reportId}</dd>
                  <dt>대상 유형</dt><dd><AdminPill kind="admin">{report.targetType}</AdminPill></dd>
                  <dt>신고 대상</dt><dd style={{ fontWeight: 700 }}>{report.target}</dd>
                  <dt>신고자</dt><dd>{report.reporter}</dd>
                  <dt>사유</dt><dd>{report.reasonLabel} <span style={{ color: "var(--color-mute)", fontWeight: 400 }}>({report.reason})</span></dd>
                  <dt>상세 설명</dt>
                  <dd style={{ background: "var(--color-canvas-soft)", padding: 12, borderRadius: 8, lineHeight: "20px" }}>
                    {report.detail || "—"}
                  </dd>
                </dl>
              </div>

              {/* Resolution form */}
              {report.status === "PENDING" && (
                <div className="adm-card">
                  <div className="adm-card__head">
                    <span className="adm-card__title">처리 결정</span>
                  </div>
                  <div style={{ padding: "16px 20px 20px" }}>
                    <div style={{ display: "flex", gap: 8, marginBottom: 18 }}>
                      <button
                        className={`adm-chip ${mode === "accept" ? "adm-chip--active" : ""}`}
                        onClick={() => setMode("accept")}
                        style={{ flex: 1, height: 36, fontSize: 13 }}>
                        ✓ 신고 승인 + 후속조치
                      </button>
                      <button
                        className={`adm-chip ${mode === "reject" ? "adm-chip--active" : ""}`}
                        onClick={() => setMode("reject")}
                        style={{ flex: 1, height: 36, fontSize: 13 }}>
                        ✕ 신고 반려
                      </button>
                    </div>

                    {mode === "accept" ? (
                      <>
                        <label style={{ display: "block", fontSize: 12, fontWeight: 600, color: "var(--color-body)", marginBottom: 8 }}>
                          후속 조치 (F103)
                        </label>
                        <div style={{ display: "flex", flexDirection: "column", gap: 8, marginBottom: 14 }}>
                          {POST_ACTIONS.map((a) => (
                            <label key={a.id}
                              onClick={() => { setResolveAction(a.id); setTweak("resolveAction", a.id); }}
                              className={`rp-reason ${resolveAction === a.id ? "rp-reason--active" : ""}`}
                              style={{ padding: 12 }}>
                              <span className="rp-reason__radio" />
                              <div>
                                <div className="rp-reason__label">{a.label}</div>
                                <div className="rp-reason__desc">{a.desc}</div>
                              </div>
                            </label>
                          ))}
                        </div>
                        <label style={{ display: "block", fontSize: 12, fontWeight: 600, color: "var(--color-body)", marginBottom: 6 }}>
                          내부 메모 (감사 로그용)
                        </label>
                        <textarea
                          rows={3} value={resolveNote}
                          onChange={(e) => setResolveNote(e.target.value)}
                          placeholder="처리 근거와 추가 메모를 남겨주세요"
                          style={{ width: "100%", border: "1px solid #e0ded9", borderRadius: 8, padding: 10, fontFamily: "var(--font-body)", fontSize: 13, resize: "vertical" }}
                        />
                        <div style={{ marginTop: 18, display: "flex", justifyContent: "flex-end", gap: 8 }}>
                          <button className="adm-btn adm-btn--ghost">미리보기</button>
                          <button className="adm-btn adm-btn--danger" disabled={!resolveAction} onClick={onAccept}>
                            신고 승인 처리
                          </button>
                        </div>
                      </>
                    ) : (
                      <>
                        <label style={{ display: "block", fontSize: 12, fontWeight: 600, color: "var(--color-body)", marginBottom: 8 }}>
                          반려 사유
                        </label>
                        <div style={{ display: "flex", flexDirection: "column", gap: 8, marginBottom: 14 }}>
                          {REJECT_REASONS.map((r) => (
                            <label key={r.id}
                              onClick={() => setRejectReason(r.label)}
                              className={`rp-reason ${rejectReason === r.label ? "rp-reason--active" : ""}`}
                              style={{ padding: 12 }}>
                              <span className="rp-reason__radio" />
                              <div className="rp-reason__label">{r.label}</div>
                            </label>
                          ))}
                        </div>
                        <div style={{ marginTop: 6, display: "flex", justifyContent: "flex-end", gap: 8 }}>
                          <button className="adm-btn adm-btn--primary" disabled={!rejectReason} onClick={onReject}>
                            반려 처리
                          </button>
                        </div>
                      </>
                    )}
                  </div>
                </div>
              )}

              {report.status !== "PENDING" && report.resolveNote && (
                <div className="adm-card">
                  <div className="adm-card__head">
                    <span className="adm-card__title">처리 결과</span>
                  </div>
                  <div style={{ padding: 16, fontSize: 13.5, lineHeight: "20px", color: "var(--color-body)" }}>
                    {report.resolveNote}
                  </div>
                </div>
              )}
            </div>

            {/* Side: history / linked */}
            <aside className="adm-detail__side">
              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">신고자 정보</span></div>
                <div style={{ padding: "14px 18px 18px", display: "flex", gap: 12, alignItems: "center" }}>
                  <AdminAvatar name={report.reporter} />
                  <div>
                    <div style={{ fontWeight: 700, fontSize: 13.5 }}>{report.reporter}</div>
                    <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 2 }}>일반 회원 · 신고 누적 0건</div>
                  </div>
                </div>
              </div>

              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">동일 대상 신고 이력</span></div>
                <div style={{ padding: "10px 0" }}>
                  {window.ADMIN_REPORTS.filter(r => r.target === report.target && r.reportId !== report.reportId).slice(0, 4).map((r) => (
                    <div key={r.reportId} style={{
                      padding: "10px 18px",
                      borderTop: "1px solid #f3f1ed",
                      display: "flex", alignItems: "center", justifyContent: "space-between",
                    }}>
                      <div>
                        <div style={{ fontSize: 12.5, fontWeight: 600 }}>{r.reasonLabel}</div>
                        <div style={{ fontSize: 11, color: "var(--color-mute)" }}>{window.admFormatRel(r.createdAt)}</div>
                      </div>
                      <AdminPill kind={r.status.toLowerCase()}>{STATUS_LABEL[r.status]}</AdminPill>
                    </div>
                  ))}
                  {window.ADMIN_REPORTS.filter(r => r.target === report.target && r.reportId !== report.reportId).length === 0 && (
                    <div style={{ padding: 16, fontSize: 12.5, color: "var(--color-mute)", textAlign: "center" }}>
                      이전 신고 없음
                    </div>
                  )}
                </div>
              </div>
            </aside>
          </div>
        </div>
      </AdminShell>

      <TweaksPanel title="Tweaks">
        <TweakSection label="대상 신고">
          <TweakSelect label="reportId" value={report.reportId}
            options={reports.map(r => ({value: r.reportId, label: `${r.reportId} (${STATUS_LABEL[r.status]})`}))}
            onChange={(v) => setReport(reports.find(r => r.reportId === v))} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
