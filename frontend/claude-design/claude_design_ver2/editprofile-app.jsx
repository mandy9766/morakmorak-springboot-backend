/* editprofile-app.jsx — S30 내 정보 수정 (F05) */
const { useState } = React;
const { WriteTopBar, TextareaField } = window;

const AVATAR_PALETTES = [
  ["#e8b896", "#2a1a0c"],
  ["#a8d4e8", "#1a3a4a"],
  ["#a8d4a8", "#1a3d1d"],
  ["#f4d99c", "#5a4626"],
  ["#d8b89a", "#3d2817"],
  ["#e8a8a8", "#5a2828"],
];

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const me = window.ME;
  const [nickname, setNickname] = useState(me.nickname);
  const [paletteIdx, setPaletteIdx] = useState(tweaks.paletteIdx || 0);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  const onBack = () => { window.location.href = "MyPage.html"; };

  const valid = nickname.trim().length >= 2 && nickname.trim().length <= 20;
  const dirty = nickname !== me.nickname || paletteIdx !== 0;

  const onSave = () => {
    if (!valid) { setError("닉네임은 2~20자로 입력해주세요."); return; }
    setSaving(true);
    setTimeout(() => {
      window.location.href = "MyPage.html";
    }, 700);
  };

  const [bg, ink] = AVATAR_PALETTES[paletteIdx];

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh", display: "flex", flexDirection: "column" }}>
        <WriteTopBar title="내 정보 수정" onBack={onBack} />

        <section className="ep-avatar">
          <div className="ep-avatar__wrap">
            <div className="ep-avatar__circle" style={{ background: bg, color: ink }}>
              {(nickname || "?").charAt(0)}
            </div>
            <button type="button" className="ep-avatar__change" aria-label="사진 변경">
              <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round"><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" /><circle cx="12" cy="13" r="4" /></svg>
            </button>
          </div>
          <div className="ep-avatar__hint">아바타 색을 골라주세요</div>
          <div className="ep-palette">
            {AVATAR_PALETTES.map((p, i) => (
              <button
                key={i}
                type="button"
                className={`ep-palette__swatch ${paletteIdx === i ? "ep-palette__swatch--active" : ""}`}
                style={{ background: p[0] }}
                onClick={() => { setPaletteIdx(i); setTweak("paletteIdx", i); }}
                aria-label={`색상 ${i + 1}`}
              />
            ))}
          </div>
        </section>

        <div style={{ flex: 1, background: "var(--color-canvas)", padding: 20 }}>
          <div style={{ marginBottom: 18 }}>
            <div style={{ fontSize: 12.5, fontWeight: 600, color: "var(--color-mute)", marginBottom: 8 }}>이메일</div>
            <div style={{
              padding: "14px 16px", borderRadius: 12,
              background: "var(--color-canvas-soft)", color: "var(--color-body)",
              fontSize: 14, display: "flex", alignItems: "center", justifyContent: "space-between",
            }}>
              <span>{me.email}</span>
              <span style={{ fontSize: 11.5, color: "var(--color-mute)" }}>변경 불가</span>
            </div>
          </div>

          <div>
            <div style={{ fontSize: 12.5, fontWeight: 600, color: "var(--color-mute)", marginBottom: 8 }}>닉네임</div>
            <input
              className="input"
              value={nickname}
              onChange={(e) => { setNickname(e.target.value); setError(""); }}
              maxLength={20}
              placeholder="닉네임"
              style={{ fontSize: 15 }}
            />
            <div style={{ fontSize: 12, color: error ? "var(--color-negative-darkest)" : "var(--color-mute)", marginTop: 6 }}>
              {error || `${nickname.trim().length}/20자 · 한글, 영문, 숫자 사용 가능`}
            </div>
          </div>

          <div style={{ marginTop: 18 }}>
            <div style={{ fontSize: 12.5, fontWeight: 600, color: "var(--color-mute)", marginBottom: 8 }}>지역</div>
            <div style={{
              padding: "14px 16px", borderRadius: 12,
              background: "var(--color-canvas-soft)", color: "var(--color-body)",
              fontSize: 14, display: "flex", alignItems: "center", justifyContent: "space-between",
              cursor: "pointer",
            }}>
              <span>{me.region}</span>
              <span style={{ fontSize: 12, color: "var(--color-mute)" }}>변경</span>
            </div>
          </div>
        </div>

        <div className="fab-bar">
          <button className="fab-bar__btn fab-bar__btn--ghost" onClick={onBack} type="button">취소</button>
          <button
            className="fab-bar__btn fab-bar__btn--primary"
            onClick={onSave}
            disabled={!valid || !dirty || saving}
            type="button"
          >
            {saving ? "저장 중..." : "저장"}
          </button>
        </div>
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="아바타 색">
          <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5 }}>
            팔레트 인덱스를 직접 변경할 수 있어요.
          </div>
          <TweakNumber label="paletteIdx" value={paletteIdx} min={0} max={5}
            onChange={(v) => { setPaletteIdx(v); setTweak("paletteIdx", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
