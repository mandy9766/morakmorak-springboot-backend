/* tradecomplete-app.jsx — S27 거래 완료 안내 (F84~F88)
   완료 확정 직후 보여지는 안내 화면/모달:
   - 매너 온도 +0.5°C 애니메이션
   - 상대방 카드
   - 감사 메시지 작성 유도 / 메인으로
   페이지 / 모달 두 가지 표현을 Tweaks로 전환 가능.
*/
const { useState, useEffect } = React;
const { WriteTopBar, Avatar, MPI } = window;

const TRADE_CONTEXTS = {
  auction: {
    counterpart: { nickname: "민지네집", regionShort: "강남구", temperature: 36.8, tradeCount: 24 },
    title: "다이슨 V11 무선청소기",
    tradeType: "AUCTION",
    finalAmount: 285000,
    role: "buyer",
  },
  donation: {
    counterpart: { nickname: "한솔이맘", regionShort: "송파구", temperature: 42.8, tradeCount: 24 },
    title: "유아용 영어책 30권 세트",
    tradeType: "DONATION",
    finalAmount: 0,
    role: "seller",
  },
};

function TempPlusAnim({ before, delta }) {
  const after = +(before + delta).toFixed(1);
  const [shown, setShown] = useState(before);
  useEffect(() => {
    let frame;
    const start = performance.now();
    const dur = 900;
    const tick = (t) => {
      const k = Math.min(1, (t - start) / dur);
      const eased = 1 - Math.pow(1 - k, 3);
      setShown(+(before + delta * eased).toFixed(1));
      if (k < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [before, delta]);
  return (
    <div className="tc-temp-card">
      <div className="tc-temp-card__row">
        <div className="tc-temp-card__before">{before.toFixed(1)}°</div>
        <div className="tc-temp-card__arrow">
          <span className="tc-temp-card__plus">+{delta.toFixed(1)}°C</span>
        </div>
        <div className="tc-temp-card__after">{shown.toFixed(1)}°</div>
      </div>
      <div className="tc-temp-card__label">매너 온도가 올라갔어요</div>
    </div>
  );
}

function CompleteBody({ context, asModal, onWriteThanks, onSkip }) {
  const me = window.ME;
  const cp = context.counterpart;
  const [, ink] = window.avatarColors ? [null, null] : [null, null];
  return (
    <>
      <div className="tc-hero">
        <div className="tc-hero__mark"><MPI.CheckBig /></div>
        <h1 className="tc-hero__title">거래가 완료됐어요</h1>
        <p className="tc-hero__sub">
          <strong style={{ color: "var(--color-ink)" }}>{cp.nickname}</strong>님과의 거래가 잘 끝났어요.<br />
          따뜻한 거래에 함께해 주셔서 감사합니다.
        </p>
      </div>

      <TempPlusAnim before={me.temperature - 0.5} delta={0.5} />

      <div className="tc-recipient">
        <Avatar name={cp.nickname} size="sm" />
        <div style={{ minWidth: 0 }}>
          <div className="tc-recipient__name">{cp.nickname}</div>
          <div className="tc-recipient__meta">
            {cp.regionShort} · 매너 {cp.temperature.toFixed(1)}°C · 거래 {cp.tradeCount}회
          </div>
        </div>
        <button type="button" className="tc-recipient__cta" onClick={onWriteThanks}>프로필 보기</button>
      </div>

      <div style={{ padding: "0 20px 16px", fontSize: 12.5, color: "var(--color-mute)", textAlign: "center", lineHeight: "20px" }}>
        한 줄 감사 메시지를 남기면 상대방의 마이페이지에 따뜻한 기억으로 남아요.
      </div>

      <div className="tc-actions">
        <button type="button" className="tc-actions__btn tc-actions__btn--ghost" onClick={onSkip}>
          나중에 할게요
        </button>
        <button type="button" className="tc-actions__btn tc-actions__btn--primary" onClick={onWriteThanks}>
          <MPI.Send /> <span style={{ marginLeft: 6 }}>감사 메시지 보내기</span>
        </button>
      </div>
    </>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const ctx = TRADE_CONTEXTS[tweaks.tradeType] || TRADE_CONTEXTS.auction;

  const onWriteThanks = () => { window.location.href = "ThanksMessage.html"; };
  const onSkip = () => { window.location.href = "MyPage.html"; };

  if (tweaks.presentation === "modal") {
    return (
      <>
        <div style={{ minHeight: "100vh", background: "rgba(20,17,13,0.5)", display: "grid", placeItems: "center", padding: 16 }}>
          <div style={{
            width: "100%", maxWidth: 440, background: "var(--color-canvas)",
            borderRadius: 24, overflow: "hidden", boxShadow: "0 20px 60px rgba(0,0,0,0.25)",
          }}>
            <CompleteBody context={ctx} asModal onWriteThanks={onWriteThanks} onSkip={onSkip} />
          </div>
        </div>
        <TweakPanel tweaks={tweaks} setTweak={setTweak} />
      </>
    );
  }

  return (
    <>
      <div className="shell shell--mypage-sub">
        <WriteTopBar title="거래 완료" onBack={onSkip} useClose />
        <CompleteBody context={ctx} onWriteThanks={onWriteThanks} onSkip={onSkip} />
      </div>
      <TweakPanel tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function TweakPanel({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="표현 방식">
        <TweakRadio
          label="화면"
          value={tweaks.presentation}
          options={[
            { value: "page", label: "전체 화면" },
            { value: "modal", label: "모달" },
          ]}
          onChange={(v) => setTweak("presentation", v)}
        />
      </TweakSection>
      <TweakSection label="거래 유형">
        <TweakRadio
          label="유형"
          value={tweaks.tradeType}
          options={[
            { value: "auction", label: "경매" },
            { value: "donation", label: "나눔" },
          ]}
          onChange={(v) => setTweak("tradeType", v)}
        />
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
