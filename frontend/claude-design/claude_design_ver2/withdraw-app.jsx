/* withdraw-app.jsx — S31 회원 탈퇴 확인 (F06) */
const { useState } = React;
const { WriteTopBar, MPI } = window;

const REASONS = [
  { id: "no_use", label: "더 이상 사용하지 않아요", desc: "당분간 거래 계획이 없어요" },
  { id: "duplicate", label: "다른 계정을 만들고 싶어요", desc: "현재 계정을 정리하고 새로 시작" },
  { id: "problems", label: "이용 중 불편함이 있었어요", desc: "기능, 거래 매너, 서비스 문제 등" },
  { id: "privacy", label: "개인정보 보호가 걱정돼요", desc: "남아 있는 데이터를 모두 삭제하고 싶어요" },
  { id: "other", label: "기타 사유", desc: "직접 작성하기" },
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [reason, setReason] = useState(tweaks.reason || "");
  const [other, setOther] = useState("");
  const [confirmed, setConfirmed] = useState(tweaks.confirmed || false);
  const [processing, setProcessing] = useState(false);

  const onBack = () => { window.location.href = "MyPage.html"; };

  const canSubmit = reason && confirmed && (reason !== "other" || other.trim().length >= 5);

  const onSubmit = () => {
    setProcessing(true);
    setTimeout(() => { window.location.href = "Login.html"; }, 1200);
  };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh", display: "flex", flexDirection: "column" }}>
        <WriteTopBar title="회원 탈퇴" onBack={onBack} />

        <section className="wd-warning">
          <div className="wd-warning__mark"><MPI.Alert /></div>
          <h1 className="wd-warning__title">탈퇴 전에 꼭 확인해주세요</h1>
          <ul className="wd-warning__list">
            <li>· 닉네임, 매너 온도, 거래·입찰 내역이 <strong>모두 삭제</strong>돼요.</li>
            <li>· 등록된 게시글과 채팅 메시지도 함께 사라져요.</li>
            <li>· <strong>진행 중인 거래·결제</strong>가 있으면 탈퇴할 수 없어요.</li>
            <li>· 같은 이메일로 30일 동안은 재가입할 수 없어요.</li>
          </ul>
        </section>

        <section className="wd-reasons">
          <div className="form-section__title" style={{ fontSize: 14, fontWeight: 700, marginBottom: 12 }}>
            탈퇴 사유 (필수)
          </div>
          {REASONS.map((r) => (
            <label
              key={r.id}
              className={`wd-reasons__row ${reason === r.id ? "wd-reasons__row--active" : ""}`}
              onClick={() => { setReason(r.id); setTweak("reason", r.id); }}
            >
              <span className="wd-reasons__radio" />
              <div style={{ minWidth: 0 }}>
                <div className="wd-reasons__label">{r.label}</div>
                <div className="wd-reasons__desc">{r.desc}</div>
              </div>
            </label>
          ))}
          {reason === "other" && (
            <textarea
              className="input"
              rows={3}
              value={other}
              onChange={(e) => setOther(e.target.value)}
              placeholder="자세한 사유를 5자 이상 입력해주세요"
              style={{ marginTop: 8, fontSize: 14, resize: "vertical" }}
              maxLength={500}
            />
          )}
        </section>

        <section className="wd-confirm-bar">
          <button
            type="button"
            className={`wd-confirm-bar__check ${confirmed ? "wd-confirm-bar__check--on" : ""}`}
            onClick={() => { setConfirmed(!confirmed); setTweak("confirmed", !confirmed); }}
            style={{ background: "transparent", border: 0, width: "100%", padding: 0, textAlign: "left" }}
          >
            <span className="wd-confirm-bar__check-box">
              <MPI.Check />
            </span>
            <span className="wd-confirm-bar__check-text">
              위 안내사항을 모두 확인했고, 탈퇴에 동의합니다.
            </span>
          </button>
          <button
            type="button"
            className="wd-confirm-bar__btn"
            disabled={!canSubmit || processing}
            onClick={onSubmit}
          >
            {processing ? "처리 중..." : "탈퇴하기"}
          </button>
        </section>
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="폼 상태">
          <TweakSelect
            label="사유"
            value={reason}
            options={[{value: "", label: "—"}, ...REASONS.map(r => ({value: r.id, label: r.label}))]}
            onChange={(v) => { setReason(v); setTweak("reason", v); }}
          />
          <TweakToggle label="동의 체크" value={confirmed}
            onChange={(v) => { setConfirmed(v); setTweak("confirmed", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
