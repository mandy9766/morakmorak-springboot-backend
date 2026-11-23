/* bidmodal-app.jsx — S16 입찰 모달 */

const { useState, useMemo, useEffect } = React;
const { formatNumberWithCommas, parseNumber, Toast, useToast } = window;

function formatPriceWon(n) { return n == null ? "" : n.toLocaleString("ko-KR") + "원"; }

function HostPreview({ post }) {
  return (
    <div className="shell flow-host" aria-hidden="true">
      <header className="topbar"><div className="topbar__title">경매 상세</div></header>
      <div className="gallery">
        <div className="gallery__track">
          <div className="gallery__slide">{window.postThumbSvg(post.thumb)}</div>
        </div>
      </div>
      <div className="detail-section">
        <div className="detail-badges">
          <span className="b-trade b-trade--auction">경매</span>
          <span className="b-status b-status--open">진행중</span>
        </div>
        <h1 className="detail-title">{post.title}</h1>
      </div>
    </div>
  );
}

function BidModal({ post, amount, setAmount, preset, setPreset, onClose, onSubmit }) {
  const minBid = post.currentPrice + post.minIncrement;
  const maxBid = post.buyNowPrice ? post.buyNowPrice - 1 : 99999999;
  const tooLow = amount < minBid;
  const wouldBuyout = post.buyNowPrice && amount >= post.buyNowPrice;
  const valid = !tooLow && !wouldBuyout;

  const presets = [
    { id: "p1", label: `+${post.minIncrement.toLocaleString()}`, value: post.currentPrice + post.minIncrement },
    { id: "p2", label: "+10,000", value: post.currentPrice + 10000 },
    { id: "p3", label: "+50,000", value: post.currentPrice + 50000 },
    { id: "p4", label: "+100,000", value: post.currentPrice + 100000 },
  ];

  const onInput = (raw) => {
    setAmount(parseNumber(raw));
    setPreset(null);
  };
  const onStep = (delta) => {
    const next = Math.max(0, amount + delta);
    setAmount(next);
    setPreset(null);
  };
  const onPick = (p) => {
    setAmount(p.value);
    setPreset(p.id);
  };

  const fee = Math.floor(amount * 0.025); // mock 2.5% transaction fee
  const total = amount + fee;

  return (
    <div className="flow-modal-shell" onClick={onClose}>
      <div className="flow-modal" onClick={(e) => e.stopPropagation()}>
        <div className="flow-modal__handle" />
        <div className="flow-modal__head">
          <div className="flow-modal__title">얼마에 입찰할까요?</div>
          <button className="flow-modal__close" onClick={onClose} aria-label="닫기">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>
          </button>
        </div>

        <div className="flow-modal__body">
          <div className="post-summary">
            <div className="post-summary__thumb">{window.postThumbSvg(post.thumb)}</div>
            <div className="post-summary__body">
              <div className="post-summary__title">{post.title}</div>
              <div className="post-summary__meta">{post.seller.nickname} · 입찰 {post.bidCount}건</div>
            </div>
          </div>

          {/* Current vs min */}
          <div className="bid-pricecard">
            <div className="bid-pricecard__row">
              <div className="bid-pricecard__label">현재가</div>
              <div className="bid-pricecard__value bid-pricecard__value--live">{formatPriceWon(post.currentPrice)}</div>
            </div>
            <div className="bid-pricecard__row">
              <div className="bid-pricecard__label">최소 입찰가</div>
              <div className="bid-pricecard__value">{formatPriceWon(minBid)}</div>
            </div>
          </div>

          {/* Stepper */}
          <div className="bid-stepper">
            <button className="bid-stepper__btn" onClick={() => onStep(-post.minIncrement)} aria-label="감소"
              disabled={amount <= 0}>
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="5" y1="12" x2="19" y2="12" /></svg>
            </button>
            <div className="bid-stepper-wrap">
              <input
                className="bid-stepper__input"
                inputMode="numeric"
                value={formatNumberWithCommas(amount)}
                onChange={(e) => onInput(e.target.value)}
              />
              <span className="bid-stepper__suffix">원</span>
            </div>
            <button className="bid-stepper__btn" onClick={() => onStep(post.minIncrement)} aria-label="증가">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="12" y1="5" x2="12" y2="19" /><line x1="5" y1="12" x2="19" y2="12" /></svg>
            </button>
          </div>

          {/* Presets */}
          <div className="bid-presets">
            {presets.map((p) => (
              <button
                key={p.id}
                className={`bid-presets__btn ${preset === p.id ? "bid-presets__btn--active" : ""}`}
                onClick={() => onPick(p)}
              >
                {p.label}
              </button>
            ))}
          </div>

          {/* Summary */}
          <div className="bid-summary">
            <div className="bid-summary__row">
              <span>입찰가</span>
              <strong>{formatPriceWon(amount)}</strong>
            </div>
            <div className="bid-summary__row">
              <span>수수료 (2.5%)</span>
              <strong>{formatPriceWon(fee)}</strong>
            </div>
            <div className="bid-summary__row bid-summary__row--total">
              <span>낙찰 시 결제 예정 금액</span>
              <strong>{formatPriceWon(total)}</strong>
            </div>
          </div>

          {/* Warnings */}
          {tooLow && (
            <div className="bid-warning">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10" /><line x1="12" y1="8" x2="12" y2="12" /><line x1="12" y1="16" x2="12.01" y2="16" /></svg>
              <div>최소 입찰가는 <strong>{formatPriceWon(minBid)}</strong>이에요. 더 높은 금액을 입력해주세요.</div>
            </div>
          )}
          {wouldBuyout && (
            <div className="bid-success">
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10" /><polyline points="9 11 12 14 22 4" /></svg>
              <div>즉시구매가({formatPriceWon(post.buyNowPrice)}) 이상이에요. <strong>즉시구매</strong>로 진행하면 바로 거래가 마감됩니다.</div>
            </div>
          )}
          {!tooLow && !wouldBuyout && amount > 0 && (
            <div className="bid-summary" style={{ marginBottom: 0, background: "transparent", padding: 0 }}>
              <div className="bid-summary__row" style={{ color: "var(--color-mute)", fontSize: 12 }}>
                <span>입찰 후 24시간 안에 1회 취소 가능</span>
              </div>
            </div>
          )}
        </div>

        <div className="flow-modal__footer">
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>취소</button>
          {wouldBuyout ? (
            <button className="flow-modal__btn flow-modal__btn--ink" onClick={() => { window.location.href = "BuyNow.html"; }}>
              즉시구매로 이동
            </button>
          ) : (
            <button
              className="flow-modal__btn flow-modal__btn--primary"
              disabled={!valid}
              aria-disabled={!valid}
              onClick={onSubmit}
            >
              입찰하기
            </button>
          )}
        </div>
      </div>
    </div>
  );
}

/* ---------- Success screen ---------- */
function BidSuccess({ amount, post, onClose }) {
  return (
    <div className="flow-modal-shell flow-modal-shell--center">
      <div className="flow-modal flow-modal--center">
        <div className="flow-modal__body" style={{ paddingTop: 28, paddingBottom: 8, textAlign: "center" }}>
          <div style={{
            width: 64, height: 64, margin: "0 auto 16px",
            borderRadius: "50%", background: "var(--color-primary)",
            color: "var(--color-on-primary)",
            display: "grid", placeItems: "center"
          }}>
            <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
              <polyline points="20 6 9 17 4 12" />
            </svg>
          </div>
          <h2 style={{ font: "700 19px/26px var(--font-body)", letterSpacing: "-0.01em", margin: 0, color: "var(--color-ink)" }}>
            현재 최고 입찰자예요
          </h2>
          <p style={{ fontSize: 14, lineHeight: "22px", color: "var(--color-body)", margin: "10px 0 0" }}>
            입찰가: <strong style={{ color: "var(--color-ink)" }}>{formatPriceWon(amount)}</strong>
            <br />
            다른 사람이 더 높게 입찰하면 알림으로 알려드릴게요.
          </p>
        </div>
        <div className="flow-modal__footer" style={{ borderTop: 0 }}>
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>경매 상세로</button>
          <button className="flow-modal__btn flow-modal__btn--ink" onClick={() => { window.location.href = "BidHistory.html"; }}>
            입찰 내역 보기
          </button>
        </div>
      </div>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const post = window.getAuctionPost();

  const [amount, setAmount] = useState(post.currentPrice + post.minIncrement);
  const [preset, setPreset] = useState("p1");
  const [mode, setMode] = useState("bid"); // bid | success
  const [toast, showToast] = useToast();

  // Apply tweaks
  useEffect(() => {
    if (tweaks.amountState === "low") { setAmount(post.currentPrice - 1000); setPreset(null); }
    else if (tweaks.amountState === "ok") { setAmount(post.currentPrice + post.minIncrement); setPreset("p1"); }
    else if (tweaks.amountState === "buyout") { setAmount(post.buyNowPrice); setPreset(null); }
  }, [tweaks.amountState]);

  const onClose = () => { window.location.href = "AuctionDetail.html"; };
  const onSubmit = () => {
    showToast("입찰을 등록했어요!");
    setTimeout(() => setMode("success"), 500);
  };

  return (
    <>
      <HostPreview post={post} />
      {mode === "bid" && (
        <BidModal
          post={post}
          amount={amount}
          setAmount={setAmount}
          preset={preset}
          setPreset={setPreset}
          onClose={onClose}
          onSubmit={onSubmit}
        />
      )}
      {mode === "success" && (
        <BidSuccess amount={amount} post={post} onClose={onClose} />
      )}
      <Toast msg={toast} />
      <BidModalTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} setMode={setMode} />
    </>
  );
}

function BidModalTweaks({ tweaks, setTweak, mode, setMode }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="입찰가 상태">
        <TweakRadio
          label="amount"
          value={tweaks.amountState}
          options={[
            { value: "ok", label: "정상" },
            { value: "low", label: "최소가 미만" },
            { value: "buyout", label: "즉시구매가 이상" },
          ]}
          onChange={(v) => setTweak("amountState", v)}
        />
      </TweakSection>
      <TweakSection label="모달 상태">
        <TweakRadio
          label="화면"
          value={mode}
          options={[
            { value: "bid", label: "입찰 작성" },
            { value: "success", label: "입찰 성공" },
          ]}
          onChange={(v) => setMode(v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          최소가 미만이면 경고, 즉시구매가 이상이면 자동으로 '즉시구매로 이동' 버튼이 나타납니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
