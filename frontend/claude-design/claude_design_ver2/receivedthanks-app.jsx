/* receivedthanks-app.jsx — S37 받은 감사 메시지 (F91) */
const { useMemo } = React;
const { WriteTopBar, Avatar, TradePill, EmptyState, MPI } = window;

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const thanks = window.RECEIVED_THANKS;

  const onBack = () => { window.location.href = "MyPage.html"; };

  const avgLen = useMemo(() => {
    if (thanks.length === 0) return 0;
    return Math.round(thanks.reduce((s, t) => s + t.message.length, 0) / thanks.length);
  }, [thanks]);

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="받은 감사 메시지" onBack={onBack} />

        <div className="sub-page-head">
          <h1 className="sub-page-head__title">총 {thanks.length}개의 따뜻한 메시지</h1>
          <div className="sub-page-head__desc">
            거래 상대방이 비공개로 남긴 메시지에요. 보낸 사람만 확인할 수 있어요.
          </div>
        </div>

        {thanks.length === 0 ? (
          <EmptyState
            title="아직 받은 메시지가 없어요"
            desc="거래를 완료하면 상대방이 감사 메시지를 남길 수 있어요."
          />
        ) : thanks.map((t) => (
          <article key={t.id} className="thanks-card">
            <div className="thanks-card__head">
              <Avatar name={t.from} size="xs" />
              <div style={{ minWidth: 0 }}>
                <div className="thanks-card__name">{t.from}</div>
                <div className="thanks-card__sub">{t.fromRegion} · 매너 {t.fromTemp.toFixed(1)}°C</div>
              </div>
              <div className="thanks-card__time">{window.formatRel(t.sentAt)}</div>
            </div>
            <div className="thanks-card__body">
              <span className="thanks-card__body-text">{t.message}</span>
            </div>
            <div className="thanks-card__trade">
              <TradePill tradeType={t.tradeType} />
              <span style={{ overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{t.tradeTitle}</span>
            </div>
          </article>
        ))}
      </div>

      <TweaksPanel title="Tweaks" />
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
