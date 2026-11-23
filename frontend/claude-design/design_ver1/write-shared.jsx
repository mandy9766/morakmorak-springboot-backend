/* write-shared.jsx — Shared data + components for S08~S11.
   Exposes window.{WRITE_CATEGORIES, WRITE_REGIONS, AUCTION_DURATIONS,
                    formatNumberWithCommas, parseNumber,
                    WriteTopBar, ImagePicker, ChipRow,
                    Field, TextField, TextareaField, SelectField,
                    PriceField, DurationGrid, PrefRow, Switch,
                    SubmitBar, ConfirmDialog, Toast, FormSection}
*/

const { useState, useEffect, useRef } = React;

/* ---------- Data ---------- */
const WRITE_CATEGORIES = ["의류", "가전·디지털", "도서·음반", "가구·생활", "유아·아동", "스포츠·취미", "기타"];
const WRITE_REGIONS = ["강남구", "서초구", "송파구", "마포구", "용산구", "종로구", "성북구", "동작구"];
const AUCTION_DURATIONS = [
  { value: 1, label: "1일" },
  { value: 3, label: "3일" },
  { value: 5, label: "5일" },
  { value: 7, label: "7일" },
  { value: 10, label: "10일" },
  { value: 14, label: "14일" },
];

function formatNumberWithCommas(n) {
  if (n === "" || n == null) return "";
  const num = typeof n === "number" ? n : Number(String(n).replace(/[^0-9]/g, ""));
  if (!Number.isFinite(num)) return "";
  return num.toLocaleString("ko-KR");
}
function parseNumber(s) {
  if (s === "" || s == null) return 0;
  const n = Number(String(s).replace(/[^0-9]/g, ""));
  return Number.isFinite(n) ? n : 0;
}

/* ---------- Icons ---------- */
const WI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  X: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>,
  Camera: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2z" /><circle cx="12" cy="13" r="4" /></svg>,
  Plus: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="5" x2="12" y2="19" /><line x1="5" y1="12" x2="19" y2="12" /></svg>,
  CloseSmall: (p) => <svg width="12" height="12" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.8" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>,
  Right: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6" /></svg>,
  Info: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="12" r="10" /><line x1="12" y1="16" x2="12" y2="12" /><line x1="12" y1="8" x2="12.01" y2="8" /></svg>,
  Gift: (p) => <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="20 12 20 22 4 22 4 12" /><rect x="2" y="7" width="20" height="5" /><line x1="12" y1="22" x2="12" y2="7" /><path d="M12 7H7.5a2.5 2.5 0 0 1 0-5C11 2 12 7 12 7z" /><path d="M12 7h4.5a2.5 2.5 0 0 0 0-5C13 2 12 7 12 7z" /></svg>,
  Gavel: (p) => <svg width="28" height="28" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="m14 13-7.5 7.5a2.121 2.121 0 0 1-3-3L11 10" /><path d="m16 16 6-6" /><path d="m8 8 6-6" /><path d="m9 7 8 8" /><path d="m21 11-8-8" /></svg>,
  Edit: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7" /><path d="M18.5 2.5a2.121 2.121 0 0 1 3 3L12 15l-4 1 1-4 9.5-9.5z" /></svg>,
};

/* ---------- Top bar (write variant) ---------- */
function WriteTopBar({ title, onBack, onClose, rightSlot, useClose }) {
  return (
    <header className="topbar">
      <button className="iconbtn" onClick={onBack || onClose} aria-label={useClose ? "닫기" : "뒤로"}>
        {useClose ? <WI.X /> : <WI.Back />}
      </button>
      <div className="topbar__title">{title}</div>
      <div className="iconbtn__group">{rightSlot}</div>
    </header>
  );
}

/* ---------- FormSection ---------- */
function FormSection({ title, required, hint, children, headerExtra }) {
  return (
    <section className="form-section">
      <div className="form-section__head">
        <div className={`form-section__title ${required ? "form-section__title-required" : ""}`}>
          {title}
        </div>
        {headerExtra || (hint && <div className="form-section__hint">{hint}</div>)}
      </div>
      {children}
    </section>
  );
}

/* ---------- ImagePicker ---------- */
/* Generates demo SVG tiles when user "uploads". Up to maxCount. */
const TILE_PALETTES = [
  ["#c9c9cf", "#ededf0"],
  ["#a8d4e8", "#e9f3f8"],
  ["#d8b89a", "#f5ece0"],
  ["#a8d4a8", "#e7f0db"],
  ["#e8b896", "#f6e9dc"],
];
function tileSvg(idx) {
  const [c1, c2] = TILE_PALETTES[idx % TILE_PALETTES.length];
  const v = idx % 3;
  if (v === 0) {
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <circle cx="35" cy="40" r="22" fill={c1} />
        <circle cx="70" cy="64" r="14" fill={c1} opacity="0.6" />
      </svg>
    );
  } else if (v === 1) {
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <rect x="10" y="20" width="80" height="14" rx="4" fill={c1} />
        <rect x="10" y="42" width="60" height="14" rx="4" fill={c1} opacity="0.7" />
        <rect x="10" y="64" width="40" height="14" rx="4" fill={c1} opacity="0.5" />
      </svg>
    );
  }
  return (
    <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
      <rect width="100" height="100" fill={c2} />
      <path d="M50 14 L86 86 L14 86 Z" fill={c1} />
      <circle cx="50" cy="64" r="10" fill={c2} />
    </svg>
  );
}

function ImagePicker({ images, onChange, maxCount = 10 }) {
  const canAdd = images.length < maxCount;
  const addOne = () => {
    if (!canAdd) return;
    onChange([...images, { id: Date.now() + Math.random(), seed: images.length }]);
  };
  const remove = (id) => onChange(images.filter((im) => im.id !== id));
  return (
    <>
      <div className="imgpicker">
        <button type="button" className={`imgpicker__add ${canAdd ? "" : "imgpicker__add--disabled"}`} onClick={addOne}>
          <WI.Camera />
          <span className="imgpicker__count">
            <strong>{images.length}</strong>/{maxCount}
          </span>
        </button>
        {images.map((im, i) => (
          <div key={im.id} className="imgpicker__tile">
            {tileSvg(im.seed)}
            {i === 0 && <span className="imgpicker__cover">대표</span>}
            <button type="button" className="imgpicker__del" onClick={() => remove(im.id)} aria-label="이미지 삭제">
              <WI.CloseSmall />
            </button>
          </div>
        ))}
      </div>
    </>
  );
}

/* ---------- ChipRow ---------- */
function ChipRow({ value, options, onChange }) {
  return (
    <div className="chiprow">
      {options.map((o) => {
        const v = typeof o === "string" ? o : o.value;
        const label = typeof o === "string" ? o : o.label;
        return (
          <button
            key={v}
            type="button"
            className={`chiprow__btn ${value === v ? "chiprow__btn--active" : ""}`}
            onClick={() => onChange(v)}
          >
            {label}
          </button>
        );
      })}
    </div>
  );
}

/* ---------- Plain text / textarea / select ---------- */
function TextField({ label, value, onChange, placeholder, maxLength, error, hint }) {
  return (
    <div className={`field ${error ? "field--error" : ""}`}>
      {label && <label className="field__label">{label}</label>}
      <input
        className="field__input"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        maxLength={maxLength}
      />
      {(maxLength || error || hint) && (
        <div style={{ display: "flex", justifyContent: "space-between", gap: 8 }}>
          {error ? <span className="field__error">{error}</span> :
            hint ? <span className="field__hint">{hint}</span> : <span />}
          {maxLength && (
            <span className="field__counter">
              {value.length}/{maxLength}
            </span>
          )}
        </div>
      )}
    </div>
  );
}

function TextareaField({ label, value, onChange, placeholder, maxLength, error, hint }) {
  return (
    <div className={`field ${error ? "field--error" : ""}`}>
      {label && <label className="field__label">{label}</label>}
      <textarea
        className="field__textarea"
        value={value}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
        maxLength={maxLength}
      />
      {(maxLength || error || hint) && (
        <div style={{ display: "flex", justifyContent: "space-between", gap: 8 }}>
          {error ? <span className="field__error">{error}</span> :
            hint ? <span className="field__hint">{hint}</span> : <span />}
          {maxLength && (
            <span className="field__counter">
              {value.length}/{maxLength}
            </span>
          )}
        </div>
      )}
    </div>
  );
}

/* ---------- PriceField (number-only with comma formatting + 원 suffix) ---------- */
function PriceField({ label, value, onChange, placeholder, error, hint }) {
  return (
    <div className={`field ${error ? "field--error" : ""}`}>
      {label && <label className="field__label">{label}</label>}
      <div className="field__inputwrap">
        <input
          className="field__input"
          inputMode="numeric"
          value={formatNumberWithCommas(value)}
          onChange={(e) => onChange(parseNumber(e.target.value))}
          placeholder={placeholder}
        />
        <span className="field__suffix">원</span>
      </div>
      {(error || hint) && (
        <div style={{ display: "flex", justifyContent: "space-between" }}>
          {error ? <span className="field__error">{error}</span> :
            <span className="field__hint">{hint}</span>}
        </div>
      )}
    </div>
  );
}

/* ---------- Duration tiles ---------- */
function DurationGrid({ value, onChange, options }) {
  const opts = options || AUCTION_DURATIONS;
  return (
    <div className="duration-grid">
      {opts.map((o) => (
        <button
          key={o.value}
          type="button"
          className={`duration-tile ${value === o.value ? "duration-tile--active" : ""}`}
          onClick={() => onChange(o.value)}
        >
          <span className="duration-tile__value">{o.value}</span>
          <span className="duration-tile__label">일</span>
        </button>
      ))}
    </div>
  );
}

/* ---------- Switch + PrefRow ---------- */
function Switch({ checked, onChange }) {
  return (
    <button
      type="button"
      className={`switch ${checked ? "switch--on" : ""}`}
      onClick={() => onChange(!checked)}
      aria-pressed={checked}
    />
  );
}
function PrefRow({ label, desc, checked, onChange }) {
  return (
    <div className="pref-row">
      <div>
        <div className="pref-row__label">{label}</div>
        {desc && <div className="pref-row__desc">{desc}</div>}
      </div>
      <Switch checked={checked} onChange={onChange} />
    </div>
  );
}

/* ---------- Submit bar ---------- */
function SubmitBar({ canSubmit, submitLabel, onDraft, onSubmit, draftLabel }) {
  return (
    <div className="submit-bar">
      {onDraft && (
        <button type="button" className="submit-bar__draft" onClick={onDraft}>
          {draftLabel || "임시저장"}
        </button>
      )}
      <button
        type="button"
        className="submit-bar__main"
        onClick={onSubmit}
        disabled={!canSubmit}
        aria-disabled={!canSubmit}
      >
        {submitLabel || "등록하기"}
      </button>
    </div>
  );
}

/* ---------- Confirm dialog ---------- */
function ConfirmDialog({ title, desc, cancelLabel, confirmLabel, danger, onCancel, onConfirm }) {
  return (
    <div className="confirm-backdrop" onClick={onCancel}>
      <div className="confirm" onClick={(e) => e.stopPropagation()}>
        <div className="confirm__title">{title}</div>
        {desc && <p className="confirm__desc">{desc}</p>}
        <div className="confirm__actions">
          <button className="confirm__btn confirm__btn--ghost" onClick={onCancel}>{cancelLabel || "취소"}</button>
          <button
            className={`confirm__btn ${danger ? "confirm__btn--danger" : "confirm__btn--primary"}`}
            onClick={onConfirm}
          >
            {confirmLabel || "확인"}
          </button>
        </div>
      </div>
    </div>
  );
}

/* ---------- Toast hook ---------- */
function Toast({ msg }) {
  if (!msg) return null;
  return <div className="toast">{msg}</div>;
}
function useToast() {
  const [msg, setMsg] = useState(null);
  const tRef = useRef(null);
  const show = (m) => {
    setMsg(m);
    if (tRef.current) clearTimeout(tRef.current);
    tRef.current = setTimeout(() => setMsg(null), 2200);
  };
  return [msg, show];
}

/* expose */
Object.assign(window, {
  WRITE_CATEGORIES, WRITE_REGIONS, AUCTION_DURATIONS,
  formatNumberWithCommas, parseNumber,
  WriteTopBar, ImagePicker, ChipRow, tileSvg,
  TextField, TextareaField, PriceField,
  DurationGrid, PrefRow, Switch,
  SubmitBar, ConfirmDialog, Toast, useToast,
  FormSection, WI,
});
