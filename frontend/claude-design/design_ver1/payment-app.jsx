/* payment-app.jsx — S24 결제 진행 + S25 결제 완료 + S26 결제 실패.
   URL params: ?tradeId=...&amount=...
   ERD payment.status: READY → PAID | FAILED.  F58/F59 동작.
   - S24: 결제 수단 선택 → '결제하기' 클릭 → 처리 중 스피너 → tweak 따라 success/fail
   - S25: 거래 COMPLETED 메시지, '채팅방 돌아가기' / '홈으로'
   - S26: 실패 사유 + '다시 시도하기' (re-uses same payment row per F59/R26)
*/

const { useState, useEffect, useMemo } = React;
const { Toast, useToast, WriteTopBar } = window;

const PI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  Check: (p) => <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="20 6 9 17 4 12" /></svg>,
  Warning: (p) => <svg width="32" height="32" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" /><line x1="12" y1="9" x2="12" y2="13" /><line x1="12" y1="17" x2="12.01" y2="17" /></svg>,
  Info: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="12" r="10" /><line x1="12" y1="16" x2="12" y2="12" /><line x1="12" y1="8" x2="12.01" y2="8" /></svg>,
};

function formatPriceWon(n) { return n == null ? "" : n.toLocaleString("ko-KR") + "원"; }

const PAY_METHODS = [
  { id: "CARD",   name: "신용/체크카드",  desc: "비자, 마스터, 국내 카드사 모두" },
  { id: "BANK",   name: "계좌이체",       desc: "오픈뱅킹 즉시 이체" },
  { id: "EASY",   name: "간편결제",       desc: "카카오페이 · 네이버페이 · 토스" },
];

const FAIL_REASONS = {
  CARD_LIMIT:  { label: "카드 한도 초과",       desc: "카드사 한도가 부족해요. 다른 카드로 시도하거나 한도를 조정해주세요." },
  NETWORK:     { label: "결제 네트워크 오류",   desc: "PG사 응답이 일시적으로 지연되고 있어요. 잠시 후 다시 시도해주세요." },
  CANCELED:    { label: "결제 창에서 취소됨",   desc: "결제 인증 단계에서 취소했어요. 같은 방법으로 다시 시도할 수 있어요." },
};

function getQuery() {
  const p = new URLSearchParams(window.location.search);
  return {
    tradeId: p.get("tradeId") ? Number(p.get("tradeId")) : 1,
    amount: p.get("amount") ? Number(p.get("amount")) : 285000,
  };
}

/* ---------- Item summary card (shared by all 3 states) ---------- */
function PaySummary({ post, amount }) {
  return (
    <div className="pay-summary">
      <div className="pay-summary__row pay-summary__row--item">
        <div className="pay-summary__item-thumb">{window.postThumbSvg(post.thumb)}</div>
        <div className="pay-summary__item-body">
          <div className="pay-summary__item-title">{post.title}</div>
          <div className="pay-summary__item-seller">판매자 {post.sellerName}</div>
        </div>
      </div>
      <div className="pay-summary__row">
        <span>결제 금액</span>
        <strong>{formatPriceWon(amount)}</strong>
      </div>
      <div className="pay-summary__row">
        <span>거래 번호</span>
        <strong style={{ fontVariantNumeric: "tabular-nums", fontFamily: "ui-monospace, monospace", fontSize: 12 }}>
          #T{String(post.tradeId).padStart(8, "0")}
        </strong>
      </div>
      <div className="pay-summary__row pay-summary__row--total">
        <span>최종 결제</span>
        <strong>{formatPriceWon(amount)}</strong>
      </div>
    </div>
  );
}

/* ---------- S24 — Payment form (READY → processing) ---------- */
function PaymentForm({ post, amount, onPay, onBack, processing }) {
  const [method, setMethod] = useState("CARD");
  return (
    <div className="pay-stage">
      <WriteTopBar title="결제하기" useClose onClose={onBack} />

      <PaySummary post={post} amount={amount} />

      <div className="pay-section">
        <div className="pay-section__title">결제 수단</div>
        <div className="payway">
          {PAY_METHODS.map((p) => (
            <div
              key={p.id}
              className={`payway__row ${method === p.id ? "payway__row--active" : ""}`}
              onClick={() => setMethod(p.id)}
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
      </div>

      <div className="warn-banner" style={{ margin: "0 20px" }}>
        <PI.Info />
        <div>
          결제 금액은 거래 합의 금액과 일치해야 해요. 결제 후 단순 변심으로 환불은 어렵고,
          물품 문제 발생 시 운영팀이 분쟁 조정을 도와드려요.
        </div>
      </div>

      <div className="pay-actions">
        <button className="pay-actions__btn pay-actions__btn--primary" onClick={() => onPay(method)} disabled={processing}>
          {processing ? "결제 진행 중..." : `${formatPriceWon(amount)} 결제하기`}
        </button>
      </div>
    </div>
  );
}

/* ---------- S24 — processing modal overlay ---------- */
function PaymentProcessing({ amount }) {
  return (
    <div className="flow-modal-shell flow-modal-shell--center">
      <div className="flow-modal flow-modal--center">
        <div className="flow-modal__body" style={{ paddingTop: 32, paddingBottom: 24, textAlign: "center" }}>
          <div className="pay-hero__mark pay-hero__mark--progress" style={{ margin: "0 auto 18px" }}>
            <div className="pay-hero__spinner" />
          </div>
          <h2 style={{ font: "700 19px/26px var(--font-body)", letterSpacing: "-0.01em", margin: 0, color: "var(--color-ink)" }}>
            결제 진행 중이에요
          </h2>
          <p style={{ fontSize: 13.5, lineHeight: "20px", color: "var(--color-body)", margin: "10px 0 0" }}>
            PG사 응답을 기다리고 있어요.<br />
            창을 닫지 말고 잠시만 기다려주세요.
          </p>
          <div style={{ marginTop: 16, fontSize: 12, color: "var(--color-mute)" }}>
            결제 금액: <strong style={{ color: "var(--color-ink)" }}>{formatPriceWon(amount)}</strong>
          </div>
        </div>
      </div>
    </div>
  );
}

/* ---------- S25 — Success ---------- */
function PaymentSuccess({ post, amount, onChat, onHome }) {
  return (
    <div className="pay-stage">
      <div className="pay-hero">
        <div className="pay-hero__mark pay-hero__mark--success">
          <PI.Check />
        </div>
        <h1 className="pay-hero__title">결제가 완료됐어요</h1>
        <p className="pay-hero__sub">
          거래가 마무리됐어요.<br />
          판매자에게 감사 메시지를 남겨보세요.
        </p>
      </div>

      <PaySummary post={post} amount={amount} />

      <div className="pay-section">
        <div className="pay-section__title">앞으로 어떻게 진행되나요?</div>
        <ul style={{ paddingLeft: 18, margin: 0, color: "var(--color-body)", fontSize: 13.5, lineHeight: "22px" }}>
          <li>거래 상태가 <strong style={{ color: "var(--color-ink)" }}>완료</strong>로 변경됐어요</li>
          <li>두 분의 매너 온도가 <strong style={{ color: "var(--color-ink)" }}>+0.5°C</strong> 올라가요</li>
          <li>마이페이지 &gt; 결제 내역에서 영수증을 확인할 수 있어요</li>
        </ul>
      </div>

      <div className="pay-actions">
        <button className="pay-actions__btn pay-actions__btn--ghost" onClick={onHome}>홈으로</button>
        <button className="pay-actions__btn pay-actions__btn--primary" onClick={onChat}>채팅방 돌아가기</button>
      </div>
    </div>
  );
}

/* ---------- S26 — Failed ---------- */
function PaymentFail({ post, amount, reasonId, onRetry, onChange, onBack }) {
  const reason = FAIL_REASONS[reasonId] || FAIL_REASONS.NETWORK;
  return (
    <div className="pay-stage">
      <div className="pay-hero">
        <div className="pay-hero__mark pay-hero__mark--fail">
          <PI.Warning />
        </div>
        <h1 className="pay-hero__title">결제에 실패했어요</h1>
        <p className="pay-hero__sub">
          결제가 처리되지 않았어요. 거래는 그대로이며 다시 시도할 수 있어요.
        </p>
      </div>

      <div className="pay-error">
        <PI.Info />
        <div>
          <strong>{reason.label}</strong>
          <div style={{ marginTop: 4 }}>{reason.desc}</div>
          <div style={{ marginTop: 8 }}>
            오류 코드: <code>PAY_{reasonId}_001</code> · 거래 #T{String(post.tradeId).padStart(8, "0")}
          </div>
        </div>
      </div>

      <PaySummary post={post} amount={amount} />

      <div className="pay-actions">
        <button className="pay-actions__btn pay-actions__btn--ghost" onClick={onChange}>다른 결제 수단</button>
        <button className="pay-actions__btn pay-actions__btn--ink" onClick={onRetry}>다시 시도하기</button>
      </div>
    </div>
  );
}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const q = useMemo(getQuery, []);

  // Build mock post object from related room data
  const post = useMemo(() => {
    const r = window.getRoom(q.tradeId);
    return {
      tradeId: q.tradeId,
      title: r?.post?.title || "다이슨 V11 무선청소기",
      thumb: r?.post?.thumb || { palette: ["#a8d4e8", "#e9f3f8"], variant: 0 },
      sellerName: r?.counterpart?.nickname || "민지네집",
    };
  }, [q.tradeId]);

  const amount = q.amount;

  // mode: 'form' (ready) | 'processing' | 'success' | 'fail'
  const [mode, setMode] = useState(tweaks.mode);
  useEffect(() => { setMode(tweaks.mode); }, [tweaks.mode]);

  const [toast, showToast] = useToast();

  const onPay = (method) => {
    setMode("processing");
    setTimeout(() => {
      const next = tweaks.outcome === "fail" ? "fail" : "success";
      setMode(next);
      setTweak("mode", next);
    }, 1400);
  };
  const onBack = () => { window.location.href = `ChatRoom.html?id=${q.tradeId}`; };
  const onChat = () => { window.location.href = `ChatRoom.html?id=${q.tradeId}`; };
  const onHome = () => { window.location.href = "Main.html"; };
  const onRetry = () => {
    // R26 / F59: 동일 결제 row를 READY로 되돌려 재시도
    setMode("processing");
    setTimeout(() => {
      setMode("success");
      setTweak("mode", "success");
      showToast("재시도 결제가 성공했어요");
    }, 1400);
  };
  const onChange = () => {
    setMode("form");
    setTweak("mode", "form");
  };

  return (
    <>
      {mode === "form" && (
        <PaymentForm post={post} amount={amount} onPay={onPay} onBack={onBack} processing={false} />
      )}
      {mode === "processing" && (
        <>
          <PaymentForm post={post} amount={amount} onPay={() => {}} onBack={onBack} processing={true} />
          <PaymentProcessing amount={amount} />
        </>
      )}
      {mode === "success" && (
        <PaymentSuccess post={post} amount={amount} onChat={onChat} onHome={onHome} />
      )}
      {mode === "fail" && (
        <PaymentFail
          post={post}
          amount={amount}
          reasonId={tweaks.failReason}
          onRetry={onRetry}
          onChange={onChange}
          onBack={onBack}
        />
      )}

      <Toast msg={toast} />
      <PaymentTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} setMode={setMode} />
    </>
  );
}

function PaymentTweaks({ tweaks, setTweak, mode, setMode }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="화면 상태">
        <TweakRadio
          label="mode"
          value={mode}
          options={[
            { value: "form", label: "S24 결제 진행" },
            { value: "processing", label: "처리 중" },
            { value: "success", label: "S25 완료" },
            { value: "fail", label: "S26 실패" },
          ]}
          onChange={(v) => { setMode(v); setTweak("mode", v); }}
        />
      </TweakSection>
      <TweakSection label="결제 결과">
        <TweakRadio
          label="다음 결제 결과"
          value={tweaks.outcome}
          options={[
            { value: "success", label: "성공" },
            { value: "fail", label: "실패" },
          ]}
          onChange={(v) => setTweak("outcome", v)}
        />
        <TweakSelect
          label="실패 사유"
          value={tweaks.failReason}
          options={[
            { value: "CARD_LIMIT", label: "카드 한도 초과" },
            { value: "NETWORK", label: "네트워크 오류" },
            { value: "CANCELED", label: "사용자 취소" },
          ]}
          onChange={(v) => setTweak("failReason", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          S24 폼에서 결제 버튼을 누르면 1.4초 동안 처리 중 상태를 보여준 후,
          'outcome' 설정에 따라 S25 또는 S26으로 전환됩니다.
          S26 화면의 '다시 시도하기'는 명세 R26에 따라 동일 결제 row를 재사용하여 성공 처리합니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
