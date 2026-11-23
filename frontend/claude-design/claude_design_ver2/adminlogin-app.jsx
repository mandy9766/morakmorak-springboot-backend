/* adminlogin-app.jsx — S42 관리자 로그인/접근제어 (F109) */
const { useState } = React;

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [email, setEmail] = useState("admin@gyeongmae.kr");
  const [pw, setPw] = useState("");
  const [state, setState] = useState(tweaks.state || "default");
  React.useEffect(() => { setState(tweaks.state); }, [tweaks.state]);

  const onLogin = (e) => {
    e.preventDefault();
    if (!pw) { setState("error"); setTweak("state", "error"); return; }
    if (pw === "denied") { setState("denied"); setTweak("state", "denied"); return; }
    setState("loading"); setTweak("state", "loading");
    setTimeout(() => { window.location.href = "AdminDashboard.html"; }, 800);
  };

  return (
    <>
      <div className="adm-login-stage">
        <form className="adm-login-card" onSubmit={onLogin}>
          <div className="adm-login-card__mark">경</div>
          <h1 className="adm-login-card__title">관리자 로그인</h1>
          <p className="adm-login-card__sub">
            경매나눔 운영 도구는 <strong>ADMIN 권한</strong> 계정만 접근할 수 있어요.
          </p>

          <div className="adm-login-card__field">
            <label className="adm-login-card__field-label">이메일</label>
            <input
              className="adm-login-card__input"
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              autoComplete="email"
            />
          </div>
          <div className="adm-login-card__field">
            <label className="adm-login-card__field-label">비밀번호</label>
            <input
              className="adm-login-card__input"
              type="password"
              value={pw}
              onChange={(e) => setPw(e.target.value)}
              placeholder="비밀번호 입력"
              autoComplete="current-password"
            />
          </div>

          <button
            type="submit"
            className="adm-btn adm-btn--primary adm-btn--lg"
            style={{ width: "100%", marginTop: 6 }}
            disabled={state === "loading"}
          >
            {state === "loading" ? "확인 중..." : "관리자로 로그인"}
          </button>

          {state === "error" && (
            <div className="adm-login-card__error">
              이메일 또는 비밀번호가 일치하지 않아요.
            </div>
          )}
          {state === "denied" && (
            <div className="adm-login-card__error">
              해당 계정은 관리자 권한이 없어요. (Role: MEMBER)
            </div>
          )}

          <div className="adm-login-card__notice">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" style={{ marginTop: 2, flexShrink: 0 }}>
              <circle cx="12" cy="12" r="10" /><line x1="12" y1="16" x2="12" y2="12" /><line x1="12" y1="8" x2="12.01" y2="8" />
            </svg>
            <div>
              모든 관리자 활동은 감사 로그에 기록돼요. 보안을 위해 사내 망에서만 접속해주세요.
            </div>
          </div>

          <div style={{ textAlign: "center", marginTop: 20 }}>
            <a href="Login.html" style={{ fontSize: 12, color: "var(--color-mute)", textDecoration: "none" }}>
              ← 일반 사용자 로그인으로 돌아가기
            </a>
          </div>
        </form>
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="화면 상태">
          <TweakRadio label="state" value={state}
            options={[
              {value:"default",label:"기본"},
              {value:"loading",label:"확인 중"},
              {value:"error",label:"인증 실패"},
              {value:"denied",label:"권한 없음"},
            ]}
            onChange={(v) => { setState(v); setTweak("state", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
