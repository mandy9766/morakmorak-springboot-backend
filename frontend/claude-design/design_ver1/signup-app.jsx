/* Signup screen — interactive React prototype mirroring SignupView.vue */
const { useState, useRef, useEffect, useCallback } = React;

/* ---------- Icons ---------- */
const Icon = {
  Eye: () => (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12Z"/><circle cx="12" cy="12" r="3"/>
    </svg>
  ),
  EyeOff: () => (
    <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <path d="M9.88 9.88a3 3 0 1 0 4.24 4.24"/><path d="M10.73 5.08A10.43 10.43 0 0 1 12 5c6.5 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68"/><path d="M6.61 6.61A13.526 13.526 0 0 0 2 12s3.5 7 10 7a9.74 9.74 0 0 0 5.39-1.61"/><line x1="2" y1="2" x2="22" y2="22"/>
    </svg>
  ),
  Alert: () => (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
    </svg>
  ),
  AlertBig: () => (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="10"/><line x1="12" y1="8" x2="12" y2="12"/><line x1="12" y1="16" x2="12.01" y2="16"/>
    </svg>
  ),
  Check: ({ size = 28 }) => (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12"/>
    </svg>
  ),
  TinyCheck: () => (
    <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round">
      <polyline points="20 6 9 17 4 12"/>
    </svg>
  ),
};

/* ---------- Validation ---------- */
const EMAIL_RE = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
function validateEmail(v) {
  if (!v) return "이메일을 입력해 주세요.";
  if (!EMAIL_RE.test(v)) return "올바른 이메일 형식이 아니에요.";
  return "";
}
function validateNickname(v) {
  if (!v) return "닉네임을 입력해 주세요.";
  if (v.length < 2) return "닉네임은 2자 이상이어야 해요.";
  if (v.length > 50) return "닉네임은 50자 이하로 입력해 주세요.";
  return "";
}
function validatePassword(v) {
  if (!v) return "비밀번호를 입력해 주세요.";
  if (v.length < 8) return "비밀번호는 8자 이상이어야 해요.";
  return "";
}
function validatePasswordConfirm(v, pw) {
  if (!v) return "비밀번호를 한 번 더 입력해 주세요.";
  if (v !== pw) return "비밀번호가 일치하지 않아요.";
  return "";
}

/* ---------- Mock API — mirrors POST /api/members ----------
   - taken@nanum.kr → 409 EMAIL_DUPLICATED
   - nickname "데모유저" → 409 NICKNAME_DUPLICATED
   - anything else → 201 success
*/
function mockRegister({ email, password, nickname }) {
  return new Promise((resolve, reject) => {
    setTimeout(() => {
      if (email === "taken@nanum.kr") {
        reject({ status: 409, code: "EMAIL_DUPLICATED", field: "email", message: "이미 사용 중인 이메일입니다" });
      } else if (nickname === "데모유저") {
        reject({ status: 409, code: "NICKNAME_DUPLICATED", field: "nickname", message: "이미 사용 중인 닉네임입니다" });
      } else {
        resolve({ id: 1, email, nickname });
      }
    }, 1100);
  });
}

/* ---------- Brand block (shared shape with Login) ---------- */
function Brand({ name, withMark, subtitle }) {
  const initial = (name || "ㄴ").trim().slice(0, 1);
  return (
    <div className="brand">
      {withMark && <div className="brand-mark" aria-hidden="true">{initial}</div>}
      <div>
        <div className="brand-name">{name}</div>
        <div className="brand-tagline">{subtitle}</div>
      </div>
    </div>
  );
}

/* ---------- Signup form ---------- */
function SignupForm({ forceState }) {
  const [form, setForm] = useState({ email: "", nickname: "", password: "", passwordConfirm: "" });
  const [errors, setErrors] = useState({ email: "", nickname: "", password: "", passwordConfirm: "" });
  const [touched, setTouched] = useState({ email: false, nickname: false, password: false, passwordConfirm: false });
  const [showPw, setShowPw] = useState(false);
  const [showPwc, setShowPwc] = useState(false);
  const [loading, setLoading] = useState(false);
  const [serverError, setServerError] = useState("");
  const [success, setSuccess] = useState(false);

  const emailRef = useRef(null);
  const nicknameRef = useRef(null);

  useEffect(() => {
    if (forceState === "validation") {
      setForm({ email: "notanemail", nickname: "한", password: "123", passwordConfirm: "456" });
      setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
      setErrors({
        email: "올바른 이메일 형식이 아니에요.",
        nickname: "닉네임은 2자 이상이어야 해요.",
        password: "비밀번호는 8자 이상이어야 해요.",
        passwordConfirm: "비밀번호가 일치하지 않아요.",
      });
      setServerError(""); setLoading(false); setSuccess(false);
    } else if (forceState === "email-dup") {
      setForm({ email: "taken@nanum.kr", nickname: "새내기", password: "password1", passwordConfirm: "password1" });
      setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
      setErrors({ email: "이미 사용 중인 이메일입니다", nickname: "", password: "", passwordConfirm: "" });
      setServerError(""); setLoading(false); setSuccess(false);
    } else if (forceState === "nickname-dup") {
      setForm({ email: "newbie@nanum.kr", nickname: "데모유저", password: "password1", passwordConfirm: "password1" });
      setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
      setErrors({ email: "", nickname: "이미 사용 중인 닉네임입니다", password: "", passwordConfirm: "" });
      setServerError(""); setLoading(false); setSuccess(false);
    } else if (forceState === "server-error") {
      setForm({ email: "newbie@nanum.kr", nickname: "새내기", password: "password1", passwordConfirm: "password1" });
      setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
      setErrors({ email: "", nickname: "", password: "", passwordConfirm: "" });
      setServerError("서버에 일시적인 문제가 발생했어요. 잠시 후 다시 시도해 주세요.");
      setLoading(false); setSuccess(false);
    } else if (forceState === "loading") {
      setForm({ email: "newbie@nanum.kr", nickname: "새내기", password: "password1", passwordConfirm: "password1" });
      setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
      setErrors({ email: "", nickname: "", password: "", passwordConfirm: "" });
      setServerError("");
      setLoading(true); setSuccess(false);
    } else if (forceState === "success") {
      setSuccess(true); setLoading(false);
    } else {
      setLoading(false); setSuccess(false);
    }
  }, [forceState]);

  const validate = useCallback((field, value, currentForm) => {
    switch (field) {
      case "email": return validateEmail(value);
      case "nickname": return validateNickname(value);
      case "password": return validatePassword(value);
      case "passwordConfirm": return validatePasswordConfirm(value, currentForm.password);
    }
  }, []);

  const onBlur = (field) => () => {
    setTouched((t) => ({ ...t, [field]: true }));
    setErrors((e) => ({ ...e, [field]: validate(field, form[field], form) }));
  };

  const onChange = (field) => (e) => {
    const v = e.target.value;
    const next = { ...form, [field]: v };
    setForm(next);

    setErrors((er) => {
      const out = { ...er };
      if (touched[field]) out[field] = validate(field, v, next);
      // 비밀번호를 바꿨으면 확인 필드도 재검증
      if (field === "password" && touched.passwordConfirm) {
        out.passwordConfirm = validatePasswordConfirm(next.passwordConfirm, v);
      }
      return out;
    });
    if (serverError) setServerError("");
  };

  const submit = useCallback(async (e) => {
    if (e) e.preventDefault();
    const eErr = validateEmail(form.email);
    const nErr = validateNickname(form.nickname);
    const pErr = validatePassword(form.password);
    const cErr = validatePasswordConfirm(form.passwordConfirm, form.password);
    setErrors({ email: eErr, nickname: nErr, password: pErr, passwordConfirm: cErr });
    setTouched({ email: true, nickname: true, password: true, passwordConfirm: true });
    if (eErr || nErr || pErr || cErr) {
      if (eErr) emailRef.current?.focus();
      else if (nErr) nicknameRef.current?.focus();
      return;
    }

    setLoading(true);
    setServerError("");
    try {
      await mockRegister({ email: form.email, password: form.password, nickname: form.nickname });
      setSuccess(true);
    } catch (err) {
      if (err?.field === "email") {
        setErrors((er) => ({ ...er, email: err.message || "이미 사용 중인 이메일입니다" }));
        emailRef.current?.focus();
      } else if (err?.field === "nickname") {
        setErrors((er) => ({ ...er, nickname: err.message || "이미 사용 중인 닉네임입니다" }));
        nicknameRef.current?.focus();
      } else {
        setServerError(err?.message || "회원가입 중 문제가 발생했어요. 잠시 후 다시 시도해 주세요.");
      }
    } finally {
      setLoading(false);
    }
  }, [form]);

  if (success) {
    return (
      <div className="success-splash" role="status">
        <div className="check"><Icon.Check /></div>
        <h2>회원가입 완료</h2>
        <p>이제 로그인하고 나눔과 경매를 시작해 보세요.</p>
        <a
          href="Login.html?signup=success"
          className="btn-submit"
          style={{ marginTop: 12, textDecoration: "none" }}
        >
          로그인하러 가기
        </a>
      </div>
    );
  }

  // 비밀번호 길이 힌트 (인풋이 비어있지 않을 때만 노출)
  const pwLenOk = form.password.length >= 8;

  return (
    <form className="form" onSubmit={submit} noValidate>
      {serverError && (
        <div className="server-error" role="alert">
          <Icon.AlertBig />
          <span>{serverError}</span>
        </div>
      )}

      {/* 이메일 */}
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
            value={form.email}
            onChange={onChange("email")}
            onBlur={onBlur("email")}
            disabled={loading}
            aria-invalid={!!(touched.email && errors.email)}
            aria-describedby={touched.email && errors.email ? "email-err" : undefined}
          />
        </div>
        {touched.email && errors.email && (
          <div className="field-error" id="email-err">
            <Icon.Alert /><span>{errors.email}</span>
          </div>
        )}
      </div>

      {/* 닉네임 */}
      <div className={`field ${touched.nickname && errors.nickname ? "field--error" : ""}`}>
        <label className="field-label" htmlFor="nickname">닉네임</label>
        <div className="input-wrap">
          <input
            ref={nicknameRef}
            id="nickname"
            type="text"
            className="field-input"
            placeholder="다른 사람에게 보일 이름"
            autoComplete="nickname"
            maxLength={50}
            value={form.nickname}
            onChange={onChange("nickname")}
            onBlur={onBlur("nickname")}
            disabled={loading}
            aria-invalid={!!(touched.nickname && errors.nickname)}
            aria-describedby={touched.nickname && errors.nickname ? "nickname-err" : "nickname-hint"}
          />
        </div>
        {touched.nickname && errors.nickname ? (
          <div className="field-error" id="nickname-err">
            <Icon.Alert /><span>{errors.nickname}</span>
          </div>
        ) : (
          <div className="field-hint" id="nickname-hint">2자 이상 50자 이하</div>
        )}
      </div>

      {/* 비밀번호 */}
      <div className={`field field--has-toggle ${touched.password && errors.password ? "field--error" : ""}`}>
        <label className="field-label" htmlFor="password">비밀번호</label>
        <div className="input-wrap">
          <input
            id="password"
            type={showPw ? "text" : "password"}
            className="field-input"
            placeholder="8자 이상 입력하세요"
            autoComplete="new-password"
            value={form.password}
            onChange={onChange("password")}
            onBlur={onBlur("password")}
            disabled={loading}
            aria-invalid={!!(touched.password && errors.password)}
            aria-describedby={touched.password && errors.password ? "pw-err" : "pw-hint"}
          />
          <button
            type="button"
            className="eye-btn"
            onClick={() => setShowPw((v) => !v)}
            aria-label={showPw ? "비밀번호 숨기기" : "비밀번호 보기"}
            tabIndex={-1}
          >
            {showPw ? <Icon.EyeOff /> : <Icon.Eye />}
          </button>
        </div>
        {touched.password && errors.password ? (
          <div className="field-error" id="pw-err">
            <Icon.Alert /><span>{errors.password}</span>
          </div>
        ) : form.password ? (
          <div className={`field-hint ${pwLenOk ? "field-hint--ok" : ""}`} id="pw-hint">
            {pwLenOk ? (<><Icon.TinyCheck /><span>8자 이상</span></>) : <span>8자 이상 — 현재 {form.password.length}자</span>}
          </div>
        ) : (
          <div className="field-hint" id="pw-hint">8자 이상</div>
        )}
      </div>

      {/* 비밀번호 확인 */}
      <div className={`field field--has-toggle ${touched.passwordConfirm && errors.passwordConfirm ? "field--error" : ""}`}>
        <label className="field-label" htmlFor="passwordConfirm">비밀번호 확인</label>
        <div className="input-wrap">
          <input
            id="passwordConfirm"
            type={showPwc ? "text" : "password"}
            className="field-input"
            placeholder="비밀번호를 다시 입력하세요"
            autoComplete="new-password"
            value={form.passwordConfirm}
            onChange={onChange("passwordConfirm")}
            onBlur={onBlur("passwordConfirm")}
            disabled={loading}
            aria-invalid={!!(touched.passwordConfirm && errors.passwordConfirm)}
            aria-describedby={touched.passwordConfirm && errors.passwordConfirm ? "pwc-err" : undefined}
          />
          <button
            type="button"
            className="eye-btn"
            onClick={() => setShowPwc((v) => !v)}
            aria-label={showPwc ? "비밀번호 숨기기" : "비밀번호 보기"}
            tabIndex={-1}
          >
            {showPwc ? <Icon.EyeOff /> : <Icon.Eye />}
          </button>
        </div>
        {touched.passwordConfirm && errors.passwordConfirm && (
          <div className="field-error" id="pwc-err">
            <Icon.Alert /><span>{errors.passwordConfirm}</span>
          </div>
        )}
      </div>

      <button type="submit" className="btn-submit" disabled={loading}>
        {loading ? (
          <>
            <span className="spinner" aria-hidden="true" />
            <span>가입 중…</span>
          </>
        ) : (
          <span>회원가입</span>
        )}
      </button>

      <div className="foot-row">
        <span>이미 계정이 있으신가요?</span>
        <a href="Login.html" className="foot-link">로그인</a>
      </div>

      <div className="dev-hint">
        체험: <code>taken@nanum.kr</code> → 이메일 중복 · 닉네임 <code>데모유저</code> → 닉네임 중복
      </div>
    </form>
  );
}

/* ---------- Tweaks ---------- */
function SignupTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="브랜드">
        <TweakRadio
          label="서비스명"
          value={tweaks.brandName}
          options={["나눔마켓", "경매나눔", "나눔터"]}
          onChange={(v) => setTweak("brandName", v)}
        />
        <TweakRadio
          label="로고 스타일"
          value={tweaks.logoStyle}
          options={[
            { value: "mark", label: "마크+텍스트" },
            { value: "text", label: "워드마크" },
          ]}
          onChange={(v) => setTweak("logoStyle", v)}
        />
      </TweakSection>

      <TweakSection label="카드 스타일">
        <TweakRadio
          label="배경"
          value={tweaks.cardStyle}
          options={[
            { value: "white", label: "흰 카드" },
            { value: "bordered", label: "보더" },
            { value: "flat", label: "미니멀" },
          ]}
          onChange={(v) => setTweak("cardStyle", v)}
        />
      </TweakSection>

      <TweakSection label="상태 미리보기">
        <TweakSelect
          label="강제 상태"
          value={tweaks.forceState}
          options={[
            { value: "default", label: "기본 (입력 가능)" },
            { value: "validation", label: "유효성 에러" },
            { value: "email-dup", label: "이메일 중복 (409)" },
            { value: "nickname-dup", label: "닉네임 중복 (409)" },
            { value: "server-error", label: "서버 에러" },
            { value: "loading", label: "로딩 중" },
            { value: "success", label: "성공 화면" },
          ]}
          onChange={(v) => setTweak("forceState", v)}
        />
      </TweakSection>
    </TweaksPanel>
  );
}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);

  return (
    <>
      <div className="stage">
        <div className={`auth-card auth-card--${tweaks.cardStyle}`} data-screen-label="03 Signup">
          <Brand
            name={tweaks.brandName}
            withMark={tweaks.logoStyle === "mark"}
            subtitle="3분이면 가입 끝, 바로 시작할 수 있어요"
          />
          <SignupForm forceState={tweaks.forceState} />
        </div>
      </div>
      <SignupTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
