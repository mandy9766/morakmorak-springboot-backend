/* adminmemberdetail-app.jsx — S45 회원 상세/정지 처리 (F112, F113) */
const { useState } = React;
const { AdminShell, AdminTopBar, AdminAvatar, AdminPill, AdmI } = window;

const STATUS_LABEL = { ACTIVE: "활성", SUSPENDED: "정지", WITHDRAWN: "탈퇴" };

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [member, setMember] = useState(window.ADMIN_MEMBERS[5]); // 특가판매왕 (SUSPENDED) default
  const [showModal, setShowModal] = useState(tweaks.showSuspendModal);
  const [modalKind, setModalKind] = useState(member.status === "SUSPENDED" ? "unsuspend" : "suspend");
  const [suspendDays, setSuspendDays] = useState(7);
  const [suspendReason, setSuspendReason] = useState("");

  React.useEffect(() => { setShowModal(tweaks.showSuspendModal); }, [tweaks.showSuspendModal]);

  const memberPosts = window.ADMIN_POSTS.filter(p => p.author === member.nickname);
  const memberReports = window.ADMIN_REPORTS.filter(r => r.target === member.nickname);

  const openSuspend = () => {
    setModalKind(member.status === "SUSPENDED" ? "unsuspend" : "suspend");
    setShowModal(true); setTweak("showSuspendModal", true);
  };
  const closeModal = () => { setShowModal(false); setTweak("showSuspendModal", false); };
  const confirmAction = () => {
    setMember({
      ...member,
      status: modalKind === "suspend" ? "SUSPENDED" : "ACTIVE",
      suspendedReason: modalKind === "suspend" ? suspendReason : null,
    });
    closeModal();
  };

  return (
    <>
      <AdminShell active="members">
        <AdminTopBar
          breadcrumb={<>운영 · <a href="AdminMembers.html" style={{ color: "var(--color-body)", textDecoration: "none" }}>회원 관리</a></>}
          title={`회원 #${member.memberId}`}
          right={<>
            <a href="AdminMembers.html" className="adm-btn adm-btn--ghost">
              <AdmI.ArrowL /> 목록으로
            </a>
            {member.status === "ACTIVE" ? (
              <button className="adm-btn adm-btn--danger" onClick={openSuspend}>계정 정지</button>
            ) : member.status === "SUSPENDED" ? (
              <button className="adm-btn adm-btn--accent" onClick={openSuspend}>정지 해제</button>
            ) : null}
          </>}
        />

        <div className="adm-content">
          <div className="adm-detail">
            <div className="adm-detail__main">
              {/* Profile card */}
              <div className="adm-card">
                <div style={{ padding: "20px 24px", display: "flex", alignItems: "center", gap: 18 }}>
                  <AdminAvatar name={member.nickname} lg />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ display: "flex", alignItems: "center", gap: 8, marginBottom: 4 }}>
                      <h2 style={{ fontSize: 18, fontWeight: 700, color: "var(--color-ink)", margin: 0 }}>{member.nickname}</h2>
                      <AdminPill kind={member.status.toLowerCase()}>{STATUS_LABEL[member.status]}</AdminPill>
                      {member.role === "ADMIN" && <AdminPill kind="admin">ADMIN</AdminPill>}
                    </div>
                    <div style={{ fontSize: 12.5, color: "var(--color-mute)" }}>
                      {member.email} · {member.region} · 회원번호 #{member.memberId}
                    </div>
                  </div>
                  <div style={{ textAlign: "right" }}>
                    <div style={{ fontFamily: "var(--font-display)", fontWeight: 900, fontSize: 26, letterSpacing: "-0.02em" }}>
                      {member.temperature.toFixed(1)}°
                    </div>
                    <div style={{ fontSize: 11, color: "var(--color-mute)" }}>매너 온도</div>
                  </div>
                </div>

                {member.status === "SUSPENDED" && member.suspendedReason && (
                  <div style={{
                    margin: "0 24px 20px",
                    padding: "12px 14px",
                    background: "#f9eaea",
                    borderRadius: 10,
                    fontSize: 12.5, color: "var(--color-negative-darkest)",
                  }}>
                    <strong>정지 사유:</strong> {member.suspendedReason}<br />
                    <strong>해제 예정:</strong> {window.admFormatDate(member.suspendedUntil)}
                  </div>
                )}

                <dl className="adm-keyval" style={{ borderTop: "1px solid #f0eeea" }}>
                  <dt>가입일</dt><dd>{window.admFormatDateTime(member.joinedAt)}</dd>
                  <dt>완료 거래</dt><dd>{member.tradeCount}회</dd>
                  <dt>신고 누적</dt>
                  <dd style={{ color: member.reportCount > 3 ? "var(--color-negative-darkest)" : "inherit", fontWeight: member.reportCount > 0 ? 700 : 400 }}>
                    {member.reportCount}건 {member.reportCount > 3 && "⚠"}
                  </dd>
                  <dt>역할</dt><dd>{member.role}</dd>
                </dl>
              </div>

              {/* Member posts */}
              <div className="adm-card">
                <div className="adm-card__head">
                  <span className="adm-card__title">등록 게시글 ({memberPosts.length})</span>
                </div>
                {memberPosts.length === 0 ? (
                  <div className="adm-empty">게시글이 없어요.</div>
                ) : (
                  <table className="adm-table">
                    <tbody>
                      {memberPosts.map((p) => (
                        <tr key={p.postId} className="adm-table__clickable">
                          <td className="adm-table__id">#{p.postId}</td>
                          <td><a href="#" className="adm-table__title-link">{p.title}</a></td>
                          <td><AdminPill kind={p.status.toLowerCase()}>{p.status}</AdminPill></td>
                          <td className="adm-table__cell--num">조회 {p.viewCount}</td>
                          <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatRel(p.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                )}
              </div>

              {/* Reports against member */}
              {memberReports.length > 0 && (
                <div className="adm-card">
                  <div className="adm-card__head">
                    <span className="adm-card__title">이 회원에 대한 신고 ({memberReports.length})</span>
                  </div>
                  <table className="adm-table">
                    <tbody>
                      {memberReports.map((r) => (
                        <tr key={r.reportId}>
                          <td className="adm-table__id">{r.reportId}</td>
                          <td>{r.reasonLabel}</td>
                          <td>{r.reporter}</td>
                          <td><AdminPill kind={r.status.toLowerCase()}>{r.status}</AdminPill></td>
                          <td style={{ fontSize: 12, color: "var(--color-mute)" }}>{window.admFormatRel(r.createdAt)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>

            {/* Side: actions */}
            <aside className="adm-detail__side">
              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">계정 조치</span></div>
                <div style={{ padding: "14px 18px 18px", display: "flex", flexDirection: "column", gap: 8 }}>
                  {member.status === "ACTIVE" && (
                    <button className="adm-btn adm-btn--danger" onClick={openSuspend} style={{ width: "100%" }}>
                      계정 정지 처리
                    </button>
                  )}
                  {member.status === "SUSPENDED" && (
                    <button className="adm-btn adm-btn--accent" onClick={openSuspend} style={{ width: "100%" }}>
                      정지 해제
                    </button>
                  )}
                  <button className="adm-btn adm-btn--ghost" style={{ width: "100%" }}>비밀번호 초기화 메일</button>
                  <button className="adm-btn adm-btn--ghost" style={{ width: "100%" }}>활동 로그 보기</button>
                </div>
              </div>

              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">최근 결제</span></div>
                <div style={{ padding: "14px 18px 18px" }}>
                  <div style={{ fontSize: 12.5, color: "var(--color-mute)" }}>이 회원과 연관된 결제 내역이 없어요.</div>
                </div>
              </div>

              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">관리자 메모</span></div>
                <div style={{ padding: "12px 16px 16px" }}>
                  <textarea
                    rows={4}
                    placeholder="내부 메모 (다른 관리자에게만 보임)"
                    style={{
                      width: "100%", border: "1px solid #e0ded9", borderRadius: 8,
                      padding: 10, fontFamily: "var(--font-body)", fontSize: 13, resize: "vertical",
                    }}
                  />
                  <button className="adm-btn adm-btn--ghost adm-btn--sm" style={{ marginTop: 8 }}>저장</button>
                </div>
              </div>
            </aside>
          </div>
        </div>
      </AdminShell>

      {showModal && (
        <div className="adm-modal-backdrop" onClick={closeModal}>
          <div className="adm-modal" onClick={(e) => e.stopPropagation()}>
            <div className="adm-modal__head">
              <div className="adm-modal__title">
                {modalKind === "suspend" ? "계정 정지 처리" : "정지 해제"}
              </div>
              <button className="adm-modal__close" onClick={closeModal}><AdmI.X /></button>
            </div>
            <div className="adm-modal__body">
              {modalKind === "suspend" ? (
                <>
                  <div style={{ marginBottom: 14 }}>
                    <strong>{member.nickname}</strong>님의 계정을 정지 처리합니다.
                    정지 기간 동안 로그인 및 게시글 작성이 제한돼요.
                  </div>
                  <label style={{ display: "block", fontSize: 12, fontWeight: 600, marginBottom: 6 }}>정지 기간</label>
                  <div style={{ display: "flex", gap: 6, marginBottom: 14 }}>
                    {[3, 7, 14, 30, 90].map((d) => (
                      <button key={d} type="button"
                        onClick={() => setSuspendDays(d)}
                        className={`adm-chip ${suspendDays === d ? "adm-chip--active" : ""}`}>
                        {d}일
                      </button>
                    ))}
                  </div>
                  <label style={{ display: "block", fontSize: 12, fontWeight: 600, marginBottom: 6 }}>정지 사유 (감사 로그에 기록)</label>
                  <textarea
                    rows={3}
                    value={suspendReason}
                    onChange={(e) => setSuspendReason(e.target.value)}
                    placeholder="예) 광고/스팸 반복 게시 — 신고 7건 누적"
                    style={{ width: "100%", border: "1px solid #e0ded9", borderRadius: 8, padding: 10, fontFamily: "var(--font-body)", fontSize: 13, resize: "vertical" }}
                  />
                </>
              ) : (
                <>
                  <strong>{member.nickname}</strong>님의 계정 정지를 해제합니다.
                  즉시 로그인 및 게시글 작성이 가능해져요.
                </>
              )}
            </div>
            <div className="adm-modal__foot">
              <button className="adm-btn adm-btn--ghost" onClick={closeModal}>취소</button>
              <button
                className={`adm-btn ${modalKind === "suspend" ? "adm-btn--danger" : "adm-btn--primary"}`}
                onClick={confirmAction}
                disabled={modalKind === "suspend" && suspendReason.trim().length < 3}
              >
                {modalKind === "suspend" ? `${suspendDays}일 정지` : "정지 해제"}
              </button>
            </div>
          </div>
        </div>
      )}

      <TweaksPanel title="Tweaks">
        <TweakSection label="처리 모달">
          <TweakToggle label="modal 표시" value={showModal}
            onChange={(v) => { setShowModal(v); setTweak("showSuspendModal", v); }} />
        </TweakSection>
        <TweakSection label="회원 상태 시뮬레이션">
          <TweakRadio label="status" value={member.status}
            options={[{value:"ACTIVE",label:"활성"},{value:"SUSPENDED",label:"정지"}]}
            onChange={(v) => setMember({...member, status: v, suspendedReason: v === "SUSPENDED" ? "광고/스팸 반복 게시" : null})} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
