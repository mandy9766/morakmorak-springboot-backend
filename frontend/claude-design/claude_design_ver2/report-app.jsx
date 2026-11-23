/* report-app.jsx — S41 신고 작성 (F97~F101) */
const { useState } = React;
const { WriteTopBar, Avatar, MPI } = window;

function ReportBody({ target, reason, setReason, detail, setDetail, onClose, onSubmit, submitting, asModal }) {
  const reasons = target.reasons;
  const canSubmit = !!reason && (reason !== "ETC" || detail.trim().length >= 5);

  return (
    <>
      <section className="rp-target">
        <div className="rp-target__thumb">
          {target.thumb ? window.sharedThumbSvg(target.thumb) : <Avatar name={target.title} size="xs" />}
        </div>
        <div style={{ minWidth: 0, flex: 1 }}>
          <div className="rp-target__label">{target.label}</div>
          <div className="rp-target__title">{target.title}</div>
          <div style={{ fontSize: 12, color: "var(--color-mute)", marginTop: 2 }}>{target.sub}</div>
        </div>
      </section>

      <div className="sub-page-head" style={{ borderBottom: 0, paddingBottom: 8 }}>
        <h2 className="sub-page-head__title" style={{ fontSize: 17 }}>신고 사유</h2>
        <div className="sub-page-head__desc">
          정확한 신고는 따뜻한 커뮤니티를 만드는 데 큰 도움이 됩니다.
        </div>
      </div>

      <div className="rp-reason-list">
        {reasons.map((r) => (
          <label
            key={r.id}
            className={`rp-reason ${reason === r.id ? "rp-reason--active" : ""}`}
            onClick={() => setReason(r.id)}
          >
            <span className="rp-reason__radio" />
            <div style={{ minWidth: 0 }}>
              <div className="rp-reason__label">{r.label}</div>
              <div className="rp-reason__desc">{r.desc}</div>
            </div>
          </label>
        ))}
      </div>

      <div className="rp-detail">
        <div style={{ fontSize: 13, fontWeight: 600, color: "var(--color-ink)", marginBottom: 8 }}>
          상세 설명 {reason === "ETC" && <span style={{ color: "var(--color-negative-darkest)" }}>(필수)</span>}
        </div>
        <textarea
          className="input"
          rows={4}
          value={detail}
          onChange={(e) => setDetail(e.target.value)}
          placeholder="구체적인 상황을 알려주시면 검토에 도움이 돼요. (선택)"
          maxLength={500}
          style={{ fontSize: 14, resize: "vertical" }}
        />
        <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 6, textAlign: "right" }}>
          {detail.length}/500
        </div>
      </div>

      <div className="rp-disclaimer">
        <strong>· 같은 대상에 대한 중복 신고는 1회만 접수돼요.</strong><br />
        · 허위 신고가 반복되면 이용 제한이 적용될 수 있어요.<br />
        · 처리 결과는 알림으로 안내드려요.
      </div>

      <div className="fab-bar">
        <button className="fab-bar__btn fab-bar__btn--ghost" onClick={onClose} type="button">취소</button>
        <button
          className="fab-bar__btn fab-bar__btn--primary"
          onClick={onSubmit}
          disabled={!canSubmit || submitting}
          type="button"
          style={{ background: canSubmit ? "var(--color-negative-darkest)" : undefined, color: canSubmit ? "#fff" : undefined }}
        >
          {submitting ? "접수 중..." : "신고 접수"}
        </button>
      </div>
    </>
  );
}

function SuccessView({ onClose }) {
  return (
    <div className="thanks-success">
      <div className="thanks-success__mark"><MPI.CheckBig /></div>
      <h2 className="thanks-success__title">신고가 접수됐어요</h2>
      <p className="thanks-success__sub">
        영업일 기준 1~3일 내에 검토 후<br />
        결과를 알림으로 안내드려요.
      </p>
      <button className="mp-empty__btn" onClick={onClose}>닫기</button>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [reason, setReason] = useState("");
  const [detail, setDetail] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);

  const target = window.REPORT_TARGETS[tweaks.target] || window.REPORT_TARGETS.POST;
  const isModal = tweaks.presentation === "modal";

  const onClose = () => {
    if (isModal) window.history.back?.();
    else window.location.href = "MyPage.html";
  };
  const onSubmit = () => {
    setSubmitting(true);
    setTimeout(() => { setDone(true); setSubmitting(false); }, 800);
  };

  const Tweaks = () => (
    <TweaksPanel title="Tweaks">
      <TweakSection label="대상">
        <TweakRadio label="target" value={tweaks.target}
          options={[
            {value: "POST", label: "게시글"},
            {value: "USER", label: "유저"},
            {value: "CHAT", label: "채팅"},
          ]}
          onChange={(v) => { setTweak("target", v); setReason(""); setDetail(""); setDone(false); }} />
      </TweakSection>
      <TweakSection label="표현 방식">
        <TweakRadio label="presentation" value={tweaks.presentation}
          options={[{value:"page",label:"화면"},{value:"modal",label:"모달"}]}
          onChange={(v) => setTweak("presentation", v)} />
      </TweakSection>
    </TweaksPanel>
  );

  const inner = done
    ? <SuccessView onClose={onClose} />
    : <ReportBody {...{ target, reason, setReason, detail, setDetail, onClose, onSubmit, submitting }} />;

  if (isModal) {
    return (
      <>
        <div style={{ minHeight: "100vh", background: "rgba(20,17,13,0.55)", display: "grid", placeItems: "center", padding: 16 }}>
          <div style={{
            width: "100%", maxWidth: 440, background: "var(--color-canvas)",
            borderRadius: 24, overflow: "hidden", boxShadow: "0 20px 60px rgba(0,0,0,0.25)",
            maxHeight: "92vh", overflowY: "auto",
          }}>
            <div style={{
              display: "flex", alignItems: "center", justifyContent: "space-between",
              padding: "14px 18px", borderBottom: "1px solid rgba(20,17,13,0.06)",
            }}>
              <strong style={{ fontSize: 15 }}>{target.label}</strong>
              <button onClick={onClose} type="button" style={{
                background: "var(--color-canvas-soft)", border: 0, width: 28, height: 28,
                borderRadius: "50%", cursor: "pointer", display: "grid", placeItems: "center",
              }}>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>
              </button>
            </div>
            {inner}
          </div>
        </div>
        <Tweaks />
      </>
    );
  }

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh", display: "flex", flexDirection: "column" }}>
        <WriteTopBar title={target.label} onBack={onClose} />
        {inner}
      </div>
      <Tweaks />
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
