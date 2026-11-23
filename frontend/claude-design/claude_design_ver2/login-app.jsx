/* Login screen — interactive React prototype mirroring the Vue source */
const { useState, useRef, useEffect, useCallback } = React;

/* ---------- Inline icons (Lucide-style stroke 2) ---------- */
const Icon = {
  Eye: () =>
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z" /><circle cx="12" cy="12" r="3" />
    </svg>,

  EyeOff: () =>
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24" /><path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c6.5 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68" /><path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3.5 7 10 7a9.74 9.74 0 0 0 5.39-1.61" /><line x1="2" y1="2" x2="22" y2="22" />
    </svg>,

  Alert: () =>
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" /><line x1="12" y1="8" x2="12" y2="12" /><line x1="12" y1="16" x2="12.01" y2="16" />
    </svg>,

  AlertBig: () =>
  <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10" /><line x1="12" y1="8" x2="12" y2="12" /><line x1="12" y1="16" x2="12.01" y2="16" />
    </svg>,

  Check: ({ size = 28 }) =>
  <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12" />
    </svg>

};

/* ---------- Validation ---------- */
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
function validateEmail(v) {
  if (!v) return "이메일을 입력해 주세요.";
  if (!EMAIL_RE.test(v)) return "올바른 이메일 형식이 아니에요.";
  return "";
}
function validatePassword(v) {
  if (!v) return "비밀번호를 입력해 주세요.";
  return "";
}

/* ---------- Mock API — mirrors POST /api/auth/login ----------
   demo@nanum.kr / 1234 → success
   anything else → 401 "이메일 또는 비밀번호가 올바르지 않습니다."
*/
function mockLogin({ email, password }) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      if (email === "demo@nanum.kr" && password === "1234") {
        resolve({ token: "mock.jwt.token", user: { email, nickname: "데모유저" } });
      } else {
        reject({ status: 401, message: "이메일 또는 비밀번호가 올바르지 않습니다." });
      }
    }, 1100);
  });
}

/* ---------- Brand block ---------- */
function Brand({ name, withMark }) {
  const initial = (name || "ㄴ").trim().slice(0, 1);
  return (
    <div className="brand">
      {withMark && <div className="brand-mark" aria-hidden="true">{initial}</div>}
      <div>
        <div className="brand-name">{name}</div>
        <div className="brand-tagline">필요한 사람에게, 나눔과 경매로</div>
      </div>
    </div>);

}

/* ---------- Login form ---------- */
function LoginForm({ forceState }) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPw, setShowPw] = useState(false);

  const [errors, setErrors] = useState({ email: "", password: "" });
  const [touched, setTouched] = useState({ email: false, password: false });

  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState("");
  const [success, setSuccess] = useState(false);

  const emailRef = useRef(null);

  // Apply forced demo states from Tweaks panel
  useEffect(() => {
    if (forceState === "error") {
      setEmail("user@example.com");
      setPassword("wrongpass");
      setTouched({ email: true, password: true });
      setErrors({ email: "", password: "" });
      setServerError("이메일 또는 비밀번호가 올바르지 않습니다.");
      setLoading(false);
      setSuccess(false);
    } else if (forceState === "validation") {
      setEmail("notanemail");
      setPassword("");
      setTouched({ email: true, password: true });
      setErrors({ email: "올바른 이메일 형식이 아니에요.", password: "비밀번호를 입력해 주세요." });
      setServerError("");
      setLoading(false);
      setSuccess(false);
    } else if (forceState === "loading") {
      setEmail("demo@nanum.kr");
      setPassword("1234");
      setTouched({ email: true, password: true });
      setErrors({ email: "", password: "" });
      setServerError("");
      setLoading(true);
      setSuccess(false);
    } else if (forceState === "success") {
      setSuccess(true);
      setLoading(false);
    } else {
      // default — clear forced state but keep typing
      setLoading(false);
      setSuccess(false);
    }
  }, [forceState]);

  const onBlur = (field) => () => {
    setTouched((t) => ({ ...t, [field]: true }));
    if (field === "email") setErrors((e) => ({ ...e, email: validateEmail(email) }));
    if (field === "password") setErrors((e) => ({ ...e, password: validatePassword(password) }));
  };

  const onChange = (field) => (e) => {
    const v = e.target.value;
    if (field === "email") {
      setEmail(v);
      if (touched.email) setErrors((er) => ({ ...er, email: validateEmail(v) }));
    } else {
      setPassword(v);
      if (touched.password) setErrors((er) => ({ ...er, password: validatePassword(v) }));
    }
    if (serverError) setServerError("");
  };

  const submit = useCallback(async (e) => {
    if (e) e.preventDefault();
    const eErr = validateEmail(email);
    const pErr = validatePassword(password);
    setErrors({ email: eErr, password: pErr });
    setTouched({ email: true, password: true });
    if (eErr || pErr) {
      if (eErr) emailRef.current?.focus();
      return;
    }
    setLoading(true);
    setServerError("");
    try {
      const res = await mockLogin({ email, password });
      // In real app: pinia.auth.setSession(res); router.push('/');
      localStorage.setItem("auth.token", res.token);
      localStorage.setItem("auth.user", JSON.stringify(res.user));
      setSuccess(true);
    } catch (err) {
      setServerError(err.message || "로그인 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.");
    } finally {
      setLoading(false);
    }
  }, [email, password]);

  const onKeyDown = (e) => {
    if (e.key === "Enter") submit(e);
  };

  if (success) {
    return (
      <div className="success-splash" role="status">
        <div className="check"><Icon.Check /></div>
        <h2>로그인 완료</h2>
        <p>잠시 후 게시글 목록으로 이동해요…</p>
        <button
          className="btn-submit"
          style={{ marginTop: 12, height: 44, background: "var(--color-canvas-soft)", color: "var(--color-ink)" }}
          onClick={() => window.location.reload()}>
          
          다시 보기
        </button>
      </div>);

  }

  return (
    <form className="form" onSubmit={submit} noValidate>
      {serverError &&
      <div className="server-error" role="alert">
          <Icon.AlertBig />
          <span>{serverError}</span>
        </div>
      }

      <div className={`field ${touched.email && errors.email ? "field--error" : ""}`}>
        <label className="field-label" htmlFor="email">이메일</label>
        <div className="input-wrap">
          <input
            ref={emailRef}
            id="email"
            type="email"
            className="field-input"
            placeholder="you@example.com"
            autoComplete="email"
            inputMode="email"
            value={email}
            onChange={onChange("email")}
            onBlur={onBlur("email")}
            onKeyDown={onKeyDown}
            disabled={loading}
            aria-invalid={!!(touched.email && errors.email)}
            aria-describedby={touched.email && errors.email ? "email-err" : undefined} style={{ width: "344px" }} />
          
        </div>
        {touched.email && errors.email &&
        <div className="field-error" id="email-err">
            <Icon.Alert /><span>{errors.email}</span>
          </div>
        }
      </div>

      <div className={`field field--has-toggle ${touched.password && errors.password ? "field--error" : ""}`}>
        <label className="field-label" htmlFor="password">비밀번호</label>
        <div className="input-wrap">
          <input
            id="password"
            type={showPw ? "text" : "password"}
            className="field-input"
            placeholder="비밀번호를 입력하세요"
            autoComplete="current-password"
            value={password}
            onChange={onChange("password")}
            onBlur={onBlur("password")}
            onKeyDown={onKeyDown}
            disabled={loading}
            aria-invalid={!!(touched.password && errors.password)}
            aria-describedby={touched.password && errors.password ? "pw-err" : undefined} />
          
          <button
            type="button"
            className="eye-btn"
            onClick={() => setShowPw((v) => !v)}
            aria-label={showPw ? "비밀번호 숨기기" : "비밀번호 보기"}
            tabIndex={-1}>
            
            {showPw ? <Icon.EyeOff /> : <Icon.Eye />}
          </button>
        </div>
        {touched.password && errors.password &&
        <div className="field-error" id="pw-err">
            <Icon.Alert /><span>{errors.password}</span>
          </div>
        }
      </div>

      <button type="submit" className="btn-submit" disabled={loading}>
        {loading ?
        <>
            <span className="spinner" aria-hidden="true" />
            <span>로그인 중…</span>
          </> :

        <span>로그인</span>
        }
      </button>

      <div className="foot-row">
        <span>아직 계정이 없으신가요?</span>
        <a href="Signup.html" className="foot-link">회원가입</a>
      </div>

      <div className="dev-hint">
        체험용 계정 · <code>demo@nanum.kr</code> / <code>1234</code>
      </div>
    </form>);

}

/* ---------- Tweaks ---------- */
function LoginTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="브랜드">
        <TweakRadio
          label="서비스명"
          value={tweaks.brandName}
          options={["나눔마켓", "경매나눔", "나눔터"]}
          onChange={(v) => setTweak("brandName", v)} />
        
        <TweakRadio
          label="로고 스타일"
          value={tweaks.logoStyle}
          options={[
          { value: "mark", label: "마크+텍스트" },
          { value: "text", label: "워드마크" }]
          }
          onChange={(v) => setTweak("logoStyle", v)} />
        
      </TweakSection>

      <TweakSection label="카드 스타일">
        <TweakRadio
          label="배경"
          value={tweaks.cardStyle}
          options={[
          { value: "white", label: "흰 카드" },
          { value: "bordered", label: "보더" },
          { value: "flat", label: "미니멀" }]
          }
          onChange={(v) => setTweak("cardStyle", v)} />
        
      </TweakSection>

      <TweakSection label="상태 미리보기">
        <TweakSelect
          label="강제 상태"
          value={tweaks.forceState}
          options={[
          { value: "default", label: "기본 (입력 가능)" },
          { value: "validation", label: "유효성 에러" },
          { value: "error", label: "서버 에러 (401)" },
          { value: "loading", label: "로딩 중" },
          { value: "success", label: "성공 화면" }]
          }
          onChange={(v) => setTweak("forceState", v)} />
        
        <div style={{ fontSize: 12, color: "var(--color-mute)", marginTop: 4, lineHeight: 1.4 }}>
          기본 상태에서 <code>demo@nanum.kr</code> / <code>1234</code>로 로그인 흐름을 시연할 수 있어요.
        </div>
      </TweakSection>
    </TweaksPanel>);

}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [showSignupToast, setShowSignupToast] = useState(() => {
    try {
      return new URLSearchParams(window.location.search).get("signup") === "success";
    } catch { return false; }
  });

  useEffect(() => {
    if (!showSignupToast) return;
    const t = setTimeout(() => setShowSignupToast(false), 4200);
    return () => clearTimeout(t);
  }, [showSignupToast]);

  return (
    <>
      {showSignupToast &&
        <div className="toast--top" role="status">
          <span className="dot"><Icon.Check size={12} /></span>
          <span>회원가입이 완료됐어요. 로그인해 주세요.</span>
        </div>
      }
      <div className="stage">
        <div className={`auth-card auth-card--${tweaks.cardStyle}`} data-screen-label="01 Login">
          <Brand name={tweaks.brandName} withMark={tweaks.logoStyle === "mark"} />
          <LoginForm forceState={tweaks.forceState} />
        </div>
      </div>
      <LoginTweaks tweaks={tweaks} setTweak={setTweak} />
    </>);

}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);