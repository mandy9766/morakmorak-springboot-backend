/* applicants-app.jsx — S13 신청자 대기열 (seller view) */

const { useState, useMemo } = React;
const { WriteTopBar, Toast, useToast, ConfirmDialog, WI } = window;

function Thermometer({ t }) {
  const cls = t >= 50 ? { color: "var(--color-negative-deep)" }
    : t >= 40 ? { color: "#c97a3a" }
    : t >= 36.5 ? { color: "var(--color-warning-deep)" }
    : { color: "var(--color-mute)" };
  return (
    <span className="applicant-card__temp" style={cls}>
      <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
        <path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4 4 0 1 0 5 0z" />
      </svg>
      {t.toFixed(1)}°C
    </span>
  );
}

function formatRelativeShort(iso) {
  const diff = Date.now() - new Date(iso).getTime();
  const MIN = 60 * 1000;
  const HOUR = 60 * MIN;
  if (diff < MIN) return "방금 전";
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
  if (diff < 24 * HOUR) return `${Math.floor(diff / HOUR)}시간 전`;
  return `${Math.floor(diff / (24 * HOUR))}일 전`;
}

function ApplicantCard({ applicant, onChoose, onDecline, onMessage, hasChosen }) {
  const { status } = applicant;
  const chosen = status === "CHOSEN";
  const declined = status === "DECLINED";
  const cls = `applicant-card ${chosen ? "applicant-card--chosen" : ""} ${declined ? "applicant-card--declined" : ""}`;

  return (
    <div className={cls}>
      <div className="applicant-card__avatar" style={{ background: window.avatarColor(applicant.nickname) }}>
        {applicant.nickname.charAt(0)}
      </div>
      <div className="applicant-card__body">
        <div className="applicant-card__head">
          <span className="applicant-card__name">{applicant.nickname}</span>
          <Thermometer t={applicant.temperature} />
        </div>
        <div className="applicant-card__meta">
          {applicant.regionShort} · 거래 {applicant.tradeCount}회 · {formatRelativeShort(applicant.appliedAt)}
        </div>
        <p className="applicant-card__msg">{applicant.message}</p>

        {status === "PENDING" && (
          <div className="applicant-card__actions">
            <button className="applicant-card__btn applicant-card__btn--message" onClick={() => onMessage(applicant)}>
              채팅으로 문의
            </button>
            <button className="applicant-card__btn applicant-card__btn--decline" onClick={() => onDecline(applicant)}>
              거절
            </button>
            <button
              className="applicant-card__btn applicant-card__btn--choose"
              onClick={() => onChoose(applicant)}
              aria-disabled={hasChosen}
              disabled={hasChosen}
            >
              {hasChosen ? "선택됨" : "이 분으로 선택"}
            </button>
          </div>
        )}
      </div>
      {chosen && <span className="applicant-card__status applicant-card__status--chosen">선택됨</span>}
      {declined && <span className="applicant-card__status applicant-card__status--declined">거절됨</span>}
    </div>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const post = window.getDonationPost();

  /* Apply tweak filter to seed list */
  const seed = useMemo(() => {
    if (tweaks.size === "empty") return [];
    if (tweaks.size === "few") return window.APPLICANTS.slice(0, 2);
    return window.APPLICANTS;
  }, [tweaks.size]);

  const [applicants, setApplicants] = useState(seed);
  React.useEffect(() => { setApplicants(seed); }, [seed]);

  const [sort, setSort] = useState("APPLIED");
  const [confirmTarget, setConfirmTarget] = useState(null); // { kind: "choose"|"decline", applicant }
  const [toast, showToast] = useToast();

  const hasChosen = applicants.some((a) => a.status === "CHOSEN");

  const sorted = useMemo(() => {
    const arr = [...applicants];
    if (sort === "TEMP") return arr.sort((a, b) => b.temperature - a.temperature);
    if (sort === "TRADES") return arr.sort((a, b) => b.tradeCount - a.tradeCount);
    return arr.sort((a, b) => +new Date(a.appliedAt) - +new Date(b.appliedAt));
  }, [applicants, sort]);

  const pendingCount = applicants.filter((a) => a.status === "PENDING").length;

  const onChoose = (applicant) => setConfirmTarget({ kind: "choose", applicant });
  const onDecline = (applicant) => setConfirmTarget({ kind: "decline", applicant });
  const onMessage = (applicant) => showToast(`'${applicant.nickname}'님과의 채팅방으로 이동`);
  const onBack = () => { window.location.href = "PostDetail.html"; };

  const confirm = () => {
    if (!confirmTarget) return;
    const { kind, applicant } = confirmTarget;
    if (kind === "choose") {
      setApplicants((arr) => arr.map((a) =>
        a.id === applicant.id ? { ...a, status: "CHOSEN" }
        : (a.status === "PENDING" ? { ...a, status: "DECLINED" } : a)
      ));
      showToast(`${applicant.nickname}님을 나눔 대상자로 선택했어요`);
      setConfirmTarget(null);
      setTimeout(() => { window.location.href = "DonationComplete.html"; }, 1100);
    } else {
      setApplicants((arr) => arr.map((a) => a.id === applicant.id ? { ...a, status: "DECLINED" } : a));
      showToast(`${applicant.nickname}님 신청을 거절했어요`);
      setConfirmTarget(null);
    }
  };

  return (
    <>
      <div className="shell shell--notice">
        <WriteTopBar title="신청자 대기열" onBack={onBack} />

        <div className="applicant-summary">
          <h1 className="applicant-summary__title">{post.title}</h1>
          <div className="applicant-summary__meta">
            <span className="applicant-summary__count">
              신청 <strong>{pendingCount}</strong>명
              {hasChosen ? <span style={{ color: "var(--color-mute)" }}> · 선택 완료</span> : null}
            </span>
            {!hasChosen && <span>· 한 명만 선택할 수 있어요</span>}
          </div>
        </div>

        <div className="applicant-sort">
          <div className="applicant-sort__tabs">
            <button className={`applicant-sort__tab ${sort === "APPLIED" ? "applicant-sort__tab--active" : ""}`}
              onClick={() => setSort("APPLIED")}>신청 순</button>
            <button className={`applicant-sort__tab ${sort === "TEMP" ? "applicant-sort__tab--active" : ""}`}
              onClick={() => setSort("TEMP")}>매너 온도순</button>
            <button className={`applicant-sort__tab ${sort === "TRADES" ? "applicant-sort__tab--active" : ""}`}
              onClick={() => setSort("TRADES")}>거래 횟수순</button>
          </div>
        </div>

        {sorted.length === 0 ? (
          <div style={{ padding: "64px 20px", textAlign: "center", color: "var(--color-mute)" }}>
            아직 신청자가 없어요.<br />
            게시글이 더 많이 노출되도록 끌어올려보세요.
          </div>
        ) : (
          <div>
            {sorted.map((a) => (
              <ApplicantCard
                key={a.id}
                applicant={a}
                hasChosen={hasChosen}
                onChoose={onChoose}
                onDecline={onDecline}
                onMessage={onMessage}
              />
            ))}
          </div>
        )}
      </div>

      {confirmTarget && (
        <ConfirmDialog
          title={confirmTarget.kind === "choose"
            ? `${confirmTarget.applicant.nickname}님을 선택할까요?`
            : `${confirmTarget.applicant.nickname}님 신청을 거절할까요?`}
          desc={confirmTarget.kind === "choose"
            ? "선택 후엔 다른 신청자는 자동으로 거절돼요. 선택한 분과 채팅으로 거래를 진행해주세요."
            : "거절한 분에게는 거절 알림이 전송되지 않아요."}
          cancelLabel="다시 보기"
          confirmLabel={confirmTarget.kind === "choose" ? "선택" : "거절"}
          danger={confirmTarget.kind === "decline"}
          onCancel={() => setConfirmTarget(null)}
          onConfirm={confirm}
        />
      )}

      <Toast msg={toast} />
      <ApplicantsTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function ApplicantsTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="목록 상태">
        <TweakRadio
          label="신청자 수"
          value={tweaks.size}
          options={[
            { value: "full", label: "많음 (6명)" },
            { value: "few", label: "적음 (2명)" },
            { value: "empty", label: "없음" },
          ]}
          onChange={(v) => setTweak("size", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          한 명을 '선택'하면 다른 신청자는 자동 거절 상태로 표시되고,
          잠시 후 나눔 완료(S14) 화면으로 이동합니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
