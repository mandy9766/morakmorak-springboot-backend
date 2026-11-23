/* applydonation-app.jsx — S12 나눔 신청 모달.
   Renders the donation host (faded post-detail) with the apply sheet on top.
*/

const { useState, useMemo } = React;
const { TextareaField, ChipRow, Toast, useToast } = window;

function HostPreview({ post }) {
  return (
    <div className="shell flow-host" aria-hidden="true">
      <header className="topbar"><div className="topbar__title">{post.title}</div></header>
      <div className="gallery">
        <div className="gallery__track">
          <div className="gallery__slide">{window.postThumbSvg(post.thumb)}</div>
        </div>
      </div>
      <div className="seller">
        <div className="seller__avatar" style={{ background: window.avatarColor(post.seller.nickname) }}>
          {post.seller.nickname.charAt(0)}
        </div>
        <div className="seller__info">
          <div className="seller__name">{post.seller.nickname}</div>
          <div className="seller__region">{post.seller.regionShort}</div>
        </div>
      </div>
      <div className="detail-section">
        <div className="detail-badges">
          <span className="b-trade b-trade--donation">나눔</span>
          <span className="b-status b-status--open">거래가능</span>
        </div>
        <h1 className="detail-title">{post.title}</h1>
      </div>
    </div>
  );
}

function ApplyModal({ post, state, setState, onClose, onSubmit, mode }) {
  const charCount = state.message.length;
  const minLen = 10;
  const valid = charCount >= minLen && (post.receiveMethod === "BOTH" ? !!state.method : true);

  if (mode === "submitted") {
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
              신청이 접수됐어요
            </h2>
            <p style={{ fontSize: 14, lineHeight: "22px", color: "var(--color-body)", margin: "10px 0 8px" }}>
              현재 대기 순번: <strong style={{ color: "var(--color-ink)" }}>{post.applicationCount + 1}번째</strong>
              <br />
              판매자가 신청자를 선택하면 채팅으로 알려드릴게요.
            </p>
          </div>
          <div className="flow-modal__footer" style={{ borderTop: 0 }}>
            <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>닫기</button>
            <button className="flow-modal__btn flow-modal__btn--ink" onClick={() => { window.location.href = "Main.html"; }}>
              다른 나눔 더 보기
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flow-modal-shell" onClick={onClose}>
      <div className="flow-modal" onClick={(e) => e.stopPropagation()}>
        <div className="flow-modal__handle" />
        <div className="flow-modal__head">
          <div className="flow-modal__title">이 나눔에 신청할까요?</div>
          <button className="flow-modal__close" onClick={onClose} aria-label="닫기">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>
          </button>
        </div>

        <div className="flow-modal__body">
          <div className="post-summary">
            <div className="post-summary__thumb">{window.postThumbSvg(post.thumb)}</div>
            <div className="post-summary__body">
              <div className="post-summary__title">{post.title}</div>
              <div className="post-summary__meta">
                {post.seller.nickname} · {post.regionShort} · 신청 {post.applicationCount}명
              </div>
            </div>
          </div>

          <TextareaField
            label="판매자에게 보낼 메시지"
            value={state.message}
            onChange={(v) => setState({ ...state, message: v })}
            placeholder={"왜 이 물건이 필요한지, 받을 시간/방법은 어떻게 되는지\n간단히 적어주세요."}
            maxLength={300}
            error={state.message.length > 0 && state.message.length < minLen ? `${minLen}자 이상 입력해주세요` : null}
            hint={state.message.length === 0 ? `${minLen}자 이상 적으면 채택될 가능성이 높아요` : null}
          />

          {post.receiveMethod === "BOTH" && (
            <div style={{ marginTop: 16 }}>
              <label className="field__label" style={{ display: "block", marginBottom: 8 }}>받을 방법</label>
              <ChipRow
                value={state.method}
                options={[
                  { value: "DIRECT", label: "직거래" },
                  { value: "DELIVERY", label: "택배" },
                ]}
                onChange={(v) => setState({ ...state, method: v })}
              />
            </div>
          )}

          {post.receiveMethod !== "BOTH" && (
            <div className="warn-banner" style={{ marginTop: 16 }}>
              <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10" /><line x1="12" y1="16" x2="12" y2="12" /><line x1="12" y1="8" x2="12.01" y2="8" /></svg>
              <div>
                <strong>전달 방법:</strong> {post.receiveMethod === "DIRECT" ? "직거래만 가능" : "택배만 가능"}이에요.
                {post.receiveMethod === "DELIVERY" && " 배송비는 받는 분이 부담합니다."}
              </div>
            </div>
          )}

          <div className="warn-banner" style={{ marginTop: 12 }}>
            <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="12" r="10" /><polyline points="12 6 12 12 16 14" /></svg>
            <div>
              신청 후엔 <strong>24시간 안에 1회</strong> 취소할 수 있어요. 그 이후 취소하면 매너 온도가 떨어질 수 있어요.
            </div>
          </div>
        </div>

        <div className="flow-modal__footer">
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>취소</button>
          <button
            className="flow-modal__btn flow-modal__btn--primary"
            disabled={!valid}
            aria-disabled={!valid}
            onClick={onSubmit}
          >
            나눔 신청하기
          </button>
        </div>
      </div>
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const post = useMemo(() => {
    const base = window.getDonationPost();
    return { ...base, receiveMethod: tweaks.receiveMethod };
  }, [tweaks.receiveMethod]);

  const [state, setState] = useState({
    message: "",
    method: tweaks.receiveMethod === "DELIVERY" ? "DELIVERY" : "DIRECT",
  });
  const [mode, setMode] = useState("apply"); // apply | submitted
  const [toast, showToast] = useToast();

  const onClose = () => { window.location.href = "PostDetail.html"; };
  const onSubmit = () => {
    showToast("신청을 보냈어요!");
    setTimeout(() => setMode("submitted"), 500);
  };

  return (
    <>
      <HostPreview post={post} />
      <ApplyModal
        post={post}
        state={state}
        setState={setState}
        mode={mode}
        onClose={onClose}
        onSubmit={onSubmit}
      />
      <Toast msg={toast} />
      <ApplyTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} setMode={setMode} />
    </>
  );
}

function ApplyTweaks({ tweaks, setTweak, mode, setMode }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="전달 방법 (글 설정)">
        <TweakRadio
          label="receiveMethod"
          value={tweaks.receiveMethod}
          options={[
            { value: "DIRECT", label: "직거래만" },
            { value: "DELIVERY", label: "택배만" },
            { value: "BOTH", label: "둘 다" },
          ]}
          onChange={(v) => setTweak("receiveMethod", v)}
        />
      </TweakSection>
      <TweakSection label="모달 상태">
        <TweakRadio
          label="화면"
          value={mode}
          options={[
            { value: "apply", label: "신청서 작성" },
            { value: "submitted", label: "신청 완료" },
          ]}
          onChange={(v) => setMode(v)}
        />
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
