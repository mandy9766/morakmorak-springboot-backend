/* buynow-app.jsx — S17 즉시구매 확인 모달 */

const { useState } = React;
const { Toast, useToast } = window;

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

const PAY_METHODS = [
  { id: "BANK", name: "계좌이체", desc: "수수료 없음 · 즉시 이체" },
  { id: "CARD", name: "신용/체크카드", desc: "수수료 2.5% · 일시불/할부" },
  { id: "POINT", name: "포인트 사용", desc: "잔액 12,500P · 부족분은 계좌이체" },
];

function BuyNowModal({ post, payMethod, setPayMethod, onClose, onConfirm }) {
  const savedAmount = post.buyNowPrice - post.currentPrice;
  return (
    <div className="flow-modal-shell" onClick={onClose}>
      <div className="flow-modal" onClick={(e) => e.stopPropagation()}>
        <div className="flow-modal__handle" />
        <div className="flow-modal__head">
          <div className="flow-modal__title">즉시구매로 가져갈까요?</div>
          <button className="flow-modal__close" onClick={onClose} aria-label="닫기">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>
          </button>
        </div>

        <div className="flow-modal__body">
          {/* Item */}
          <div className="buynow-item">
            <div className="buynow-item__thumb">{window.postThumbSvg(post.thumb)}</div>
            <div>
              <div className="buynow-item__title">{post.title}</div>
              <div className="buynow-item__seller">{post.seller.nickname} · {post.regionShort}</div>
              <div className="buynow-item__pricecount">
                현재가 {formatPriceWon(post.currentPrice)} · 입찰 {post.bidCount}건
              </div>
            </div>
          </div>

          {/* Price block */}
          <div className="buynow-price-block">
            <div>
              <div className="buynow-price-block__label">즉시구매가</div>
              <div className="buynow-price-block__value">{formatPriceWon(post.buyNowPrice)}</div>
            </div>
            <div className="buynow-price-block__compare">
              <div className="buynow-price-block__small">현재가 대비</div>
              <div className="buynow-price-block__diff">+{formatPriceWon(savedAmount)}</div>
            </div>
          </div>

          {/* Payment method */}
          <div className="payway">
            <div className="payway__title">결제 수단</div>
            {PAY_METHODS.map((p) => (
              <div
                key={p.id}
                className={`payway__row ${payMethod === p.id ? "payway__row--active" : ""}`}
                onClick={() => setPayMethod(p.id)}
              >
                <span className="payway__radio" />
                <div>
                  <div className="payway__name">{p.name}</div>
                  <div className="payway__desc">{p.desc}</div>
                </div>
                <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ color: "var(--color-mute)" }}>
                  <polyline points="9 18 15 12 9 6" />
                </svg>
              </div>
            ))}
          </div>

          {/* Warn */}
          <div className="warn-banner">
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10" /><line x1="12" y1="8" x2="12" y2="12" /><line x1="12" y1="16" x2="12.01" y2="16" /></svg>
            <div>
              <strong>즉시구매하면 경매가 그 자리에서 마감</strong>돼요.
              결제 후 24시간 이내에 단순 변심으로는 취소할 수 없으며, 판매자와 합의되어야 환불됩니다.
            </div>
          </div>
        </div>

        <div className="flow-modal__footer">
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>취소</button>
          <button className="flow-modal__btn flow-modal__btn--ink" onClick={onConfirm}>
            {formatPriceWon(post.buyNowPrice)} 결제
          </button>
        </div>
      </div>
    </div>
  );
}

function BuyNowSuccess({ post, payMethod, onClose }) {
  const methodName = PAY_METHODS.find((p) => p.id === payMethod)?.name || "결제";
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
            결제가 완료됐어요
          </h2>
          <p style={{ fontSize: 14, lineHeight: "22px", color: "var(--color-body)", margin: "10px 0 0" }}>
            {methodName}으로 <strong style={{ color: "var(--color-ink)" }}>{formatPriceWon(post.buyNowPrice)}</strong> 결제했어요.
            <br />
            판매자와 채팅으로 배송 일정을 정해주세요.
          </p>
        </div>
        <div className="flow-modal__footer" style={{ borderTop: 0 }}>
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>홈으로</button>
          <button className="flow-modal__btn flow-modal__btn--ink" onClick={() => { alert("채팅방으로 이동 (프로토타입)"); }}>
            채팅 시작하기
          </button>
        </div>
      </div>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const post = window.getAuctionPost();

  const [payMethod, setPayMethod] = useState("BANK");
  const [mode, setMode] = useState("confirm"); // confirm | done
  const [toast, showToast] = useToast();

  const onClose = () => { window.location.href = "AuctionDetail.html"; };
  const onConfirm = () => {
    showToast("결제 진행 중...");
    setTimeout(() => setMode("done"), 700);
  };
  const onGoHome = () => { window.location.href = "Main.html"; };

  return (
    <>
      <HostPreview post={post} />
      {mode === "confirm" && (
        <BuyNowModal
          post={post}
          payMethod={payMethod}
          setPayMethod={setPayMethod}
          onClose={onClose}
          onConfirm={onConfirm}
        />
      )}
      {mode === "done" && (
        <BuyNowSuccess post={post} payMethod={payMethod} onClose={onGoHome} />
      )}
      <Toast msg={toast} />
      <BuyNowTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} setMode={setMode} />
    </>
  );
}

function BuyNowTweaks({ tweaks, setTweak, mode, setMode }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="모달 상태">
        <TweakRadio
          label="화면"
          value={mode}
          options={[
            { value: "confirm", label: "결제 확인" },
            { value: "done", label: "결제 완료" },
          ]}
          onChange={(v) => setMode(v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          결제 수단을 탭하면 라디오가 채워집니다. 결제 시 경매가 즉시 마감되는 안내 배너가 표시됩니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
