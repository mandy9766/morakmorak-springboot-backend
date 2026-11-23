/* adminnoticeedit-app.jsx — S53 공지사항 등록/수정 (F106, F107) */
const { useState, useMemo } = React;
const { AdminShell, AdminTopBar, AdmI } = window;

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const params = new URLSearchParams(window.location.search);
  const editingId = params.get("id");
  const editing = editingId ? window.ADMIN_NOTICES.find(n => String(n.noticeId) === editingId) : null;
  const mode = editing ? "edit" : (tweaks.mode || "create");
  React.useEffect(() => { setTweak("mode", mode); }, []);

  const [title, setTitle] = useState(editing ? editing.title : "");
  const [body, setBody] = useState(editing ? editing.body : "");
  const [pinned, setPinned] = useState(editing ? editing.pinned : false);
  const [published, setPublished] = useState(editing ? editing.published : true);
  const [saving, setSaving] = useState(false);
  const [previewMode, setPreviewMode] = useState(false);

  const canSave = title.trim().length >= 2 && body.trim().length >= 10;

  const onSave = (status) => {
    setSaving(true);
    setTimeout(() => { window.location.href = "AdminNotices.html"; }, 800);
  };

  const wordCount = body.length;

  return (
    <>
      <AdminShell active="notices">
        <AdminTopBar
          breadcrumb={<>안전 · <a href="AdminNotices.html" style={{ color: "var(--color-body)", textDecoration: "none" }}>공지사항</a></>}
          title={mode === "edit" ? `공지 수정 — #${editing?.noticeId}` : "새 공지 작성"}
          right={<>
            <a href="AdminNotices.html" className="adm-btn adm-btn--ghost"><AdmI.ArrowL /> 취소</a>
            <button className="adm-btn adm-btn--ghost" onClick={() => onSave("DRAFT")} disabled={!canSave || saving}>
              임시저장
            </button>
            <button className="adm-btn adm-btn--primary" onClick={() => onSave("PUBLISHED")} disabled={!canSave || saving}>
              {saving ? "저장 중..." : (mode === "edit" ? "수정 완료" : "게시하기")}
            </button>
          </>}
        />

        <div className="adm-content">
          <div className="adm-detail">
            <div className="adm-detail__main">
              <div className="adm-card">
                <div className="adm-card__head">
                  <span className="adm-card__title">{previewMode ? "미리보기" : "본문 편집"}</span>
                  <div style={{ marginLeft: "auto", display: "flex", gap: 4 }}>
                    <button
                      className={`adm-chip ${!previewMode ? "adm-chip--active" : ""}`}
                      onClick={() => setPreviewMode(false)}>편집</button>
                    <button
                      className={`adm-chip ${previewMode ? "adm-chip--active" : ""}`}
                      onClick={() => setPreviewMode(true)}>미리보기</button>
                  </div>
                </div>

                {previewMode ? (
                  <div style={{ padding: "20px 24px 28px" }}>
                    {pinned && (
                      <div style={{
                        display: "inline-flex", alignItems: "center", gap: 4,
                        background: "var(--color-warning)", color: "var(--color-warning-content)",
                        padding: "3px 9px", borderRadius: 9999, fontSize: 11, fontWeight: 700,
                        marginBottom: 10,
                      }}>📌 상단 고정</div>
                    )}
                    <h2 style={{ fontSize: 22, fontWeight: 700, color: "var(--color-ink)", margin: "0 0 10px", letterSpacing: "-0.01em" }}>
                      {title || "(제목 없음)"}
                    </h2>
                    <div style={{ fontSize: 12, color: "var(--color-mute)", marginBottom: 18 }}>
                      관리자 · {window.admFormatDateTime(new Date().toISOString())}
                    </div>
                    <div style={{ fontSize: 14.5, lineHeight: "26px", color: "var(--color-body)", whiteSpace: "pre-wrap" }}>
                      {body || "(본문이 비어 있어요)"}
                    </div>
                  </div>
                ) : (
                  <>
                    <div style={{ padding: "16px 20px 0" }}>
                      <input
                        type="text"
                        value={title}
                        onChange={(e) => setTitle(e.target.value)}
                        placeholder="공지 제목 (2자 이상)"
                        maxLength={120}
                        style={{
                          width: "100%", border: "0", outline: "0",
                          fontSize: 22, fontWeight: 700, fontFamily: "var(--font-body)",
                          color: "var(--color-ink)", letterSpacing: "-0.01em",
                          padding: "8px 0", borderBottom: "1px solid #e6e4e0",
                        }}
                      />
                      <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 4 }}>
                        {title.length}/120
                      </div>
                    </div>

                    <div className="adm-editor-toolbar" style={{ marginTop: 12 }}>
                      {["B", "I", "U", "·", "🔗", "🖼"].map((t, i) => (
                        <button key={i} type="button" style={{ fontWeight: t === "B" ? 700 : 500 }}>{t}</button>
                      ))}
                    </div>
                    <textarea
                      className="adm-editor-body"
                      value={body}
                      onChange={(e) => setBody(e.target.value)}
                      placeholder={`공지 내용을 작성해주세요.\n\n예시) 안녕하세요, 경매나눔입니다. 다음과 같이 정기 점검을 시행합니다...`}
                      maxLength={5000}
                    />
                    <div style={{ padding: "0 20px 14px", fontSize: 11.5, color: "var(--color-mute)", textAlign: "right" }}>
                      {wordCount}/5000자
                    </div>
                  </>
                )}
              </div>
            </div>

            <aside className="adm-detail__side">
              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">게시 옵션</span></div>
                <div style={{ padding: "14px 18px 18px", display: "flex", flexDirection: "column", gap: 14 }}>
                  <label style={{ display: "flex", gap: 10, alignItems: "flex-start", cursor: "pointer" }}>
                    <input type="checkbox" checked={pinned} onChange={(e) => setPinned(e.target.checked)} />
                    <div>
                      <div style={{ fontSize: 13, fontWeight: 600 }}>상단 고정</div>
                      <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>공지 목록 최상단에 표시돼요.</div>
                    </div>
                  </label>
                  <label style={{ display: "flex", gap: 10, alignItems: "flex-start", cursor: "pointer" }}>
                    <input type="checkbox" checked={published} onChange={(e) => setPublished(e.target.checked)} />
                    <div>
                      <div style={{ fontSize: 13, fontWeight: 600 }}>즉시 게시</div>
                      <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>해제하면 작성중 상태로 저장돼요.</div>
                    </div>
                  </label>
                </div>
              </div>

              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">대상 알림</span></div>
                <div style={{ padding: "14px 18px 18px" }}>
                  <div style={{ fontSize: 12.5, color: "var(--color-body)", marginBottom: 8 }}>
                    공지 게시 시 함께 전송할 알림 채널
                  </div>
                  {[
                    { id: "push", label: "푸시 알림", on: pinned },
                    { id: "ingame", label: "앱 내 알림 (기본)", on: true },
                    { id: "email", label: "이메일", on: false },
                  ].map((c) => (
                    <div key={c.id} style={{
                      display: "flex", justifyContent: "space-between", alignItems: "center",
                      padding: "8px 0", fontSize: 13,
                    }}>
                      <span>{c.label}</span>
                      <span style={{
                        fontSize: 11, padding: "2px 8px", borderRadius: 9999,
                        background: c.on ? "#d8ecd8" : "#e8e6e2",
                        color: c.on ? "var(--color-positive-deep)" : "var(--color-mute)",
                        fontWeight: 700,
                      }}>{c.on ? "ON" : "OFF"}</span>
                    </div>
                  ))}
                </div>
              </div>

              <div className="adm-card">
                <div className="adm-card__head"><span className="adm-card__title">메타</span></div>
                <dl className="adm-keyval" style={{ gridTemplateColumns: "80px 1fr" }}>
                  <dt>작성자</dt><dd>관리자</dd>
                  <dt>등록일</dt><dd>{editing ? window.admFormatDate(editing.createdAt) : "—"}</dd>
                  <dt>최근 수정</dt><dd>{editing ? window.admFormatRel(editing.updatedAt) : "—"}</dd>
                  <dt>조회</dt><dd>{editing ? editing.viewCount.toLocaleString() : "0"}</dd>
                </dl>
              </div>
            </aside>
          </div>
        </div>
      </AdminShell>

      <TweaksPanel title="Tweaks">
        <TweakSection label="모드">
          <TweakRadio label="mode" value={mode}
            options={[{value:"create",label:"새 작성"},{value:"edit",label:"수정"}]}
            onChange={(v) => {
              setTweak("mode", v);
              if (v === "edit") window.location.href = "AdminNoticeEdit.html?id=1";
              else window.location.href = "AdminNoticeEdit.html";
            }} />
        </TweakSection>
        <TweakSection label="미리보기 토글">
          <TweakToggle label="미리보기 모드" value={previewMode} onChange={setPreviewMode} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
