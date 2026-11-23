/* tradetype-app.jsx — S08 거래방식 선택 */

const { useState } = React;

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [selected, setSelected] = useState(null);

  const goNext = (kind) => {
    if (kind === "DONATION") window.location.href = "WriteDonation.html";
    else window.location.href = "WriteAuction.html";
  };
  const onBack = () => { window.location.href = "Main.html"; };

  const pick = (kind) => {
    if (tweaks.mode === "direct") { goNext(kind); return; }
    setSelected(kind);
  };
  const onSubmit = () => {
    if (!selected) return;
    goNext(selected);
  };

  return (
    <>
      <div className="shell shell--write">
        <window.WriteTopBar title="글쓰기" useClose onClose={onBack} />

        <div className="choose-hero">
          <div className="choose-hero__eyebrow">STEP 1 OF 2</div>
          <h1 className="choose-hero__title">어떤 방식으로 거래할까요?</h1>
          <p className="choose-hero__sub">
            물건을 그냥 나눔으로 드릴지, 경매로 가장 좋은 값에 거래할지 선택해주세요.
          </p>
        </div>

        <div className="choose-cards">
          <button
            type="button"
            className={`choose-card choose-card--donation ${selected === "DONATION" ? "choose-card--selected" : ""}`}
            onClick={() => pick("DONATION")}
          >
            <div className="choose-card__icon"><window.WI.Gift /></div>
            <div className="choose-card__body">
              <div className="choose-card__title">나눔</div>
              <div className="choose-card__desc">
                무료로 드려요. 신청자 중 한 명을 골라 거래해요.
              </div>
              <div className="choose-card__chips">
                <span className="choose-card__chip">무료</span>
                <span className="choose-card__chip">신청 → 선택</span>
                <span className="choose-card__chip">기간 제한 없음</span>
              </div>
            </div>
            <div className="choose-card__arrow"><window.WI.Right /></div>
          </button>

          <button
            type="button"
            className={`choose-card choose-card--auction ${selected === "AUCTION" ? "choose-card--selected" : ""}`}
            onClick={() => pick("AUCTION")}
          >
            <div className="choose-card__icon"><window.WI.Gavel /></div>
            <div className="choose-card__body">
              <div className="choose-card__title">경매</div>
              <div className="choose-card__desc">
                정해진 기간 동안 입찰을 받아 가장 높은 가격에 거래해요.
              </div>
              <div className="choose-card__chips">
                <span className="choose-card__chip">시작가 / 즉시구매가</span>
                <span className="choose-card__chip">기간 1~14일</span>
                <span className="choose-card__chip">최고가 낙찰</span>
              </div>
            </div>
            <div className="choose-card__arrow"><window.WI.Right /></div>
          </button>
        </div>

        <div className="choose-tip">
          <window.WI.Info />
          <div>
            <strong>처음이신가요?</strong> 나눔이 더 간단해요. 가격을 정하기 어렵거나
            여러 사람이 관심을 보일 만한 물건은 경매로 올려보세요.
          </div>
        </div>

        {tweaks.mode === "two-step" && (
          <window.SubmitBar
            canSubmit={!!selected}
            submitLabel={selected
              ? (selected === "DONATION" ? "나눔 등록 계속하기" : "경매 등록 계속하기")
              : "거래 방식을 선택하세요"}
            onSubmit={onSubmit}
          />
        )}
      </div>

      <TradeTypeTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function TradeTypeTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="선택 방식">
        <TweakRadio
          label="흐름"
          value={tweaks.mode}
          options={[
            { value: "direct", label: "탭하면 바로 이동" },
            { value: "two-step", label: "선택 후 하단 버튼" },
          ]}
          onChange={(v) => setTweak("mode", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          탭 즉시 이동(direct)이 모바일에서 가장 빠릅니다. 망설임 줄이려면 two-step.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
