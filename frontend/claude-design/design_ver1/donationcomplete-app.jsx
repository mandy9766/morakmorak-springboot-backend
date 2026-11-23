/* donationcomplete-app.jsx — S14 나눔 완료 확인 (F32, F88, F90 준수).
   온도는 자동 증가 (+0.5°C), 사용자는 감사 메시지만 작성.
*/

const { useState } = React;
const { WriteTopBar, TextareaField, SubmitBar, Toast, useToast, WI } = window;

function getRecipient() {
  return window.APPLICANTS[0];
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const recipient = getRecipient();
  const post = window.getDonationPost();

  const [message, setMessage] = useState("");
  const [mode, setMode] = useState("review");
  const [toast, showToast] = useToast();

  const onBack = () => { window.location.href = "Applicants.html"; };
  const onSkip = () => {
    showToast("감사 메시지 없이 거래를 완료했어요");
    setTimeout(() => { window.location.href = "Main.html"; }, 1000);
  };
  const onSubmit = () => {
    setMode("done");
    setTimeout(() => { window.location.href = "Main.html"; }, 1800);
  };

  if (mode === "done") {
    return (
      <div className="shell shell--write" style={{ display: "flex", alignItems: "center", justifyContent: "center", paddingTop: 80 }}>
        <div style={{ textAlign: "center", maxWidth: 320 }}>
          <div style={{
            width: 80, height: 80, margin: "0 auto 20px",
            borderRadius: "50%", background: "var(--color-primary)",
            color: "var(--color-on-primary)",
            display: "grid", placeItems: "center"
          }}>
            <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </div>
          <h2 style={{ font: "700 22px/30px var(--font-body)", letterSpacing: "-0.02em", margin: 0, color: "var(--color-ink)" }}>
            거래가 완료됐어요
          </h2>
          <p style={{ fontSize: 14.5, lineHeight: "22px", color: "var(--color-body)", margin: "12px 0 0" }}>
            <strong style={{ color: "var(--color-ink)" }}>매너 온도 +0.5°C</strong>가 반영됐어요.
          </p>
        </div>
        <Toast msg={toast} />
      </div>
    );
  }

  return (
    <>
      <div className="shell shell--write">
        <WriteTopBar title="나눔 완료" onBack={onBack} />

        <div className="complete-hero">
          <div className="complete-hero__mark">
            <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </div>
          <h1 className="complete-hero__title">거래가 잘 끝났나요?</h1>
          <p className="complete-hero__sub">
            완료 처리하면 두 분 모두 매너 온도가 자동으로 올라가요.<br />
            짧은 감사 메시지를 남기면 상대방에게 따뜻한 기억으로 남아요.
          </p>
        </div>

        <div className="complete-card">
          <div className="complete-card__avatar" style={{ background: window.avatarColor(recipient.nickname) }}>
            {recipient.nickname.charAt(0)}
          </div>
          <div>
            <div className="complete-card__label">받은 사람</div>
            <div className="complete-card__name">{recipient.nickname}</div>
            <div className="complete-card__meta">
              {recipient.regionShort} · 매너 {recipient.temperature.toFixed(1)}°C · 거래 {recipient.tradeCount}회
            </div>
          </div>
        </div>

        <div className="temp-impact">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
            <path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4 4 0 1 0 5 0z" />
          </svg>
          <div>
            완료 처리 시 두 분의 매너 온도가 <strong>+0.5°C</strong> 올라가요.
          </div>
        </div>

        <div className="form-section" style={{ borderBottom: 0 }}>
          <div className="form-section__head">
            <div className="form-section__title">감사 메시지 (선택)</div>
          </div>
          <TextareaField
            value={message}
            onChange={setMessage}
            placeholder="예) 책 너무 깨끗하게 받았어요. 정말 감사합니다 :)"
            maxLength={300}
            hint="상대방의 마이페이지에 비공개로 전달돼요"
          />
        </div>

        <SubmitBar
          canSubmit={true}
          submitLabel="거래 완료하기"
          draftLabel="메시지 없이 완료"
          onDraft={onSkip}
          onSubmit={onSubmit}
        />
      </div>

      <Toast msg={toast} />
      <DonationCompleteTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} setMode={setMode} />
    </>
  );
}

function DonationCompleteTweaks({ tweaks, setTweak, mode, setMode }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="화면 상태">
        <TweakRadio
          label="state"
          value={mode}
          options={[
            { value: "review", label: "감사 메시지" },
            { value: "done", label: "완료 확인" },
          ]}
          onChange={(v) => setMode(v)}
        />
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
