/* thanksmessage-app.jsx — S28 감사 메시지 작성 (F90) */
const { useState } = React;
const { WriteTopBar, TextareaField, Avatar, MPI } = window;

const QUICK_TEMPLATES = [
  "약속 시간 정확하게 와주셔서 감사해요!",
  "상태 너무 깨끗했어요 :)",
  "친절하게 응대해 주셔서 좋았어요.",
  "또 거래하고 싶어요.",
  "오래오래 잘 쓸게요.",
];

const RECIPIENT = {
  nickname: "민지네집", regionShort: "강남구", temperature: 36.8, tradeCount: 24,
  tradeTitle: "다이슨 V11 무선청소기", tradeType: "AUCTION",
};

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [message, setMessage] = useState("");
  const [mode, setMode] = useState(tweaks.state || "edit");

  React.useEffect(() => { setMode(tweaks.state); }, [tweaks.state]);

  const onBack = () => { window.location.href = "TradeComplete.html"; };
  const onSubmit = () => {
    setMode("done");
    setTweak("state", "done");
    setTimeout(() => { window.location.href = "MyPage.html"; }, 2000);
  };

  if (mode === "done") {
    return (
      <>
        <div className="shell shell--mypage-sub" style={{ minHeight: "100vh", display: "flex", flexDirection: "column", justifyContent: "center" }}>
          <div className="thanks-success">
            <div className="thanks-success__mark">
              <MPI.CheckBig />
            </div>
            <h2 className="thanks-success__title">메시지를 보냈어요</h2>
            <p className="thanks-success__sub">
              <strong style={{ color: "var(--color-ink)" }}>{RECIPIENT.nickname}</strong>님이<br />
              마이페이지에서 확인할 수 있어요.
            </p>
            <a className="mp-empty__btn" href="MyPage.html">마이페이지로</a>
          </div>
        </div>
        <Tweaks tweaks={tweaks} setTweak={setTweak} />
      </>
    );
  }

  const length = message.trim().length;
  const canSubmit = length >= 2 && length <= 100;

  return (
    <>
      <div className="shell shell--mypage-sub">
        <WriteTopBar title="감사 메시지 보내기" onBack={onBack} />

        <div className="sub-page-head">
          <h1 className="sub-page-head__title">한 줄 감사 메시지를 남겨주세요</h1>
          <div className="sub-page-head__desc">
            상대방의 마이페이지로 비공개로 전달돼요. 신고가 들어오면 가려질 수 있어요.
          </div>
        </div>

        <div className="tc-recipient" style={{ margin: "16px 20px" }}>
          <Avatar name={RECIPIENT.nickname} size="sm" />
          <div style={{ minWidth: 0 }}>
            <div className="tc-recipient__name">{RECIPIENT.nickname}</div>
            <div className="tc-recipient__meta">
              {RECIPIENT.tradeTitle}
            </div>
          </div>
          <span className="pill-trade pill-trade--auction" style={{ marginLeft: "auto" }}>경매</span>
        </div>

        <div className="thanks-form">
          <div className="form-section__title" style={{ fontSize: 14, fontWeight: 700, marginBottom: 10 }}>
            메시지 작성
          </div>
          <TextareaField
            value={message}
            onChange={setMessage}
            placeholder="예) 책 너무 깨끗하게 받았어요. 정말 감사합니다 :)"
            maxLength={100}
            hint={`${length}/100자 (최소 2자)`}
          />
          <div className="thanks-form__quick">
            {QUICK_TEMPLATES.map((t) => (
              <button
                key={t}
                type="button"
                className="thanks-form__quick-btn"
                onClick={() => setMessage(t)}
              >
                <MPI.Plus /> {t.length > 14 ? t.slice(0, 14) + "…" : t}
              </button>
            ))}
          </div>
        </div>

        <div className="fab-bar">
          <button className="fab-bar__btn fab-bar__btn--ghost" type="button" onClick={onBack}>
            취소
          </button>
          <button
            className="fab-bar__btn fab-bar__btn--primary"
            type="button"
            disabled={!canSubmit}
            onClick={onSubmit}
          >
            메시지 보내기
          </button>
        </div>
      </div>
      <Tweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function Tweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="화면 상태">
        <TweakRadio
          label="state"
          value={tweaks.state}
          options={[
            { value: "edit", label: "작성" },
            { value: "done", label: "전송 완료" },
          ]}
          onChange={(v) => setTweak("state", v)}
        />
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
