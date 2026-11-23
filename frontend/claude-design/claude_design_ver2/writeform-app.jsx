/* writeform-app.jsx — Combined form for S09 (나눔 등록), S10 (경매 등록), S11 (수정).
   Mode is set via window.WRITE_MODE = "DONATION_NEW" | "AUCTION_NEW" | "DONATION_EDIT" | "AUCTION_EDIT".
*/

const { useState, useMemo, useEffect, useRef } = React;
const {
  WRITE_CATEGORIES, WRITE_REGIONS, AUCTION_DURATIONS,
  WriteTopBar, ImagePicker, ChipRow,
  TextField, TextareaField, PriceField,
  DurationGrid, PrefRow, FormSection,
  SubmitBar, ConfirmDialog, Toast, useToast,
  formatNumberWithCommas, parseNumber, WI,
} = window;

/* ---------- Initial state factories ---------- */
function emptyState(tradeType) {
  const base = {
    images: [],
    title: "",
    category: "",
    region: "",
    description: "",
    directOnly: false,
  };
  if (tradeType === "AUCTION") {
    return {
      ...base,
      startPrice: 0,
      buyNowPrice: 0,
      hasBuyNow: false,
      duration: 7,
      autoExtend: true,
    };
  }
  return {
    ...base,
    receiveMethod: "DIRECT", // DIRECT | DELIVERY | BOTH
    maxApplicants: 0, // 0 = 제한없음
  };
}

function editingState(tradeType) {
  const baseDonation = {
    images: [
      { id: 1, seed: 2 },
      { id: 2, seed: 1 },
    ],
    title: "유아용 영어책 30권 세트 통째로 드려요",
    category: "도서·음반",
    region: "송파구",
    description:
      "아이가 다 커서 더 이상 보지 않는 영어 그림책 30권을 나눔합니다.\n\n" +
      "• 옥스포드 리딩 트리 1~10단계 일부 포함\n" +
      "• 칼데콧 수상작 몇 권 포함\n" +
      "• 표지에 약간의 사용감은 있지만 내지는 깨끗합니다\n\n" +
      "필요하신 분께 한꺼번에 드리고 싶어요.",
    directOnly: true,
    receiveMethod: "DIRECT",
    maxApplicants: 0,
  };
  const baseAuction = {
    images: [
      { id: 1, seed: 1 },
      { id: 2, seed: 4 },
      { id: 3, seed: 0 },
    ],
    title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요. 사용감 적음.",
    category: "가전·디지털",
    region: "강남구",
    description:
      "1년 정도 사용한 다이슨 V11 무선청소기입니다.\n\n" +
      "구성품: 본체, 배터리, 충전기, 헤드 4종, 거치대, 원래 박스",
    directOnly: false,
    startPrice: 150000,
    buyNowPrice: 450000,
    hasBuyNow: true,
    duration: 7,
    autoExtend: true,
  };
  return tradeType === "AUCTION" ? baseAuction : baseDonation;
}

/* ---------- Validation ---------- */
function validate(state, tradeType) {
  const errors = {};
  if (state.images.length === 0) errors.images = "사진을 1장 이상 등록해주세요";
  if (!state.title || state.title.trim().length < 2) errors.title = "제목을 2자 이상 입력해주세요";
  if (!state.category) errors.category = "카테고리를 선택해주세요";
  if (!state.region) errors.region = "지역을 선택해주세요";
  if (!state.description || state.description.trim().length < 10) errors.description = "설명을 10자 이상 입력해주세요";
  if (tradeType === "AUCTION") {
    if (!state.startPrice || state.startPrice < 1000) errors.startPrice = "시작가는 1,000원 이상이어야 해요";
    if (state.hasBuyNow) {
      if (!state.buyNowPrice || state.buyNowPrice <= state.startPrice) {
        errors.buyNowPrice = "즉시구매가는 시작가보다 높아야 해요";
      }
    }
  }
  return errors;
}

/* ---------- Main app ---------- */
function App() {
  const rawMode = window.WRITE_MODE || "DONATION_NEW";
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);

  // EDIT mode resolves tradeType from tweak so user can switch live
  const mode = rawMode === "EDIT"
    ? (tweaks.editKind === "AUCTION" ? "AUCTION_EDIT" : "DONATION_EDIT")
    : rawMode;
  const isEdit = mode.endsWith("_EDIT");
  const tradeType = mode.startsWith("AUCTION") ? "AUCTION" : "DONATION";
  const initial = useMemo(
    () => (isEdit ? editingState(tradeType) : emptyState(tradeType)),
    [isEdit, tradeType]
  );
  const [state, setState] = useState(initial);
  const [touched, setTouched] = useState(isEdit); // edit mode pre-touched
  const [confirmExit, setConfirmExit] = useState(false);
  const [toast, showToast] = useToast();

  const isDirty = useMemo(
    () => JSON.stringify(state) !== JSON.stringify(initial),
    [state, initial]
  );

  const errors = validate(state, tradeType);
  const canSubmit = Object.keys(errors).length === 0;
  // when forceErrors tweak is on, show errors regardless of touched
  const showErrors = touched || tweaks.forceErrors;

  const update = (patch) => setState((s) => ({ ...s, ...patch }));

  /* ----- handlers ----- */
  const onBack = () => {
    if (isDirty && !isEdit) { setConfirmExit(true); return; }
    if (isEdit && isDirty) { setConfirmExit(true); return; }
    window.history.length > 1 ? window.history.back() : (window.location.href = "Main.html");
  };
  const onSubmit = () => {
    if (!canSubmit) { setTouched(true); showToast("필수 항목을 입력해주세요"); return; }
    showToast(isEdit ? "수정사항을 저장했어요" : (tradeType === "DONATION" ? "나눔글을 등록했어요" : "경매글을 등록했어요"));
    setTimeout(() => { window.location.href = "Main.html"; }, 1100);
  };
  const onDraft = () => { showToast("임시저장 완료 (마이페이지 > 임시저장 글)"); };
  const onDelete = () => { showToast("삭제 처리됨 (프로토타입)"); setTimeout(() => { window.location.href = "Main.html"; }, 900); };

  /* ----- header text ----- */
  const headerTitle =
    mode === "DONATION_NEW" ? "나눔 글쓰기" :
    mode === "AUCTION_NEW"  ? "경매 글쓰기" :
    mode === "DONATION_EDIT" ? "나눔 글 수정" :
    "경매 글 수정";

  /* ----- right slot for edit mode (delete button) ----- */
  const rightSlot = isEdit
    ? <DeleteAction onConfirmDelete={onDelete} />
    : null;

  return (
    <>
      <div className="shell shell--write">
        <WriteTopBar title={headerTitle} useClose onClose={onBack} rightSlot={rightSlot} />

        {isEdit && (
          <div className="edit-banner">
            <WI.Edit />
            <div>
              <strong>수정 모드</strong> · 등록 시점의 정보가 미리 채워져 있어요.
              {tradeType === "AUCTION" && " 입찰이 1건 이상 들어왔다면 시작가는 변경할 수 없어요."}
            </div>
          </div>
        )}

        <form className="form" onSubmit={(e) => e.preventDefault()}>
          {/* Images */}
          <FormSection
            title="사진"
            required
            hint={`최대 10장 · 첫 장이 대표 이미지`}
          >
            <ImagePicker
              images={state.images}
              onChange={(images) => update({ images })}
              maxCount={10}
            />
            {showErrors && errors.images && (
              <div className="field__error" style={{ marginTop: 8 }}>{errors.images}</div>
            )}
          </FormSection>

          {/* Title */}
          <FormSection title="제목" required>
            <TextField
              value={state.title}
              onChange={(v) => update({ title: v })}
              placeholder={tradeType === "DONATION"
                ? "예) 안 입는 겨울 코트 나눔합니다"
                : "예) 다이슨 V11 무선청소기 (사용감 적음)"}
              maxLength={40}
              error={showErrors ? errors.title : null}
            />
          </FormSection>

          {/* Category */}
          <FormSection title="카테고리" required>
            <ChipRow
              value={state.category}
              options={WRITE_CATEGORIES}
              onChange={(v) => update({ category: v })}
            />
            {showErrors && errors.category && (
              <div className="field__error" style={{ marginTop: 8 }}>{errors.category}</div>
            )}
          </FormSection>

          {/* Region */}
          <FormSection title="거래 지역" required hint="직거래는 가까운 곳이 좋아요">
            <ChipRow
              value={state.region}
              options={WRITE_REGIONS}
              onChange={(v) => update({ region: v })}
            />
            {showErrors && errors.region && (
              <div className="field__error" style={{ marginTop: 8 }}>{errors.region}</div>
            )}
          </FormSection>

          {/* AUCTION-specific: price + duration */}
          {tradeType === "AUCTION" && (
            <>
              <FormSection title="시작가" required>
                <PriceField
                  value={state.startPrice}
                  onChange={(v) => update({ startPrice: v })}
                  placeholder="0"
                  error={showErrors ? errors.startPrice : null}
                  hint="최저 입찰 단위는 시작가의 1% (최소 1,000원)"
                />
              </FormSection>

              <FormSection
                title="즉시구매가"
                hint="설정하면 누르는 즉시 마감"
              >
                <PrefRow
                  label="즉시구매 허용"
                  desc="높은 가격을 정해두면 누군가 그 가격에 바로 가져갈 수 있어요."
                  checked={state.hasBuyNow}
                  onChange={(v) => update({ hasBuyNow: v })}
                />
                {state.hasBuyNow && (
                  <div style={{ marginTop: 8 }}>
                    <PriceField
                      value={state.buyNowPrice}
                      onChange={(v) => update({ buyNowPrice: v })}
                      placeholder="0"
                      error={showErrors ? errors.buyNowPrice : null}
                      hint="시작가보다 높아야 해요"
                    />
                  </div>
                )}
              </FormSection>

              <FormSection title="경매 기간" required>
                <DurationGrid
                  value={state.duration}
                  onChange={(v) => update({ duration: v })}
                />
                <div className="field__hint" style={{ marginTop: 8 }}>
                  지금부터 <strong style={{ color: "var(--color-ink)" }}>{state.duration}일 후</strong> 자동 마감 ·
                  {state.autoExtend ? " 마감 5분 이내 입찰 시 자동연장" : " 자동연장 없음"}
                </div>
              </FormSection>
            </>
          )}

          {/* DONATION-specific: receive method */}
          {tradeType === "DONATION" && (
            <FormSection title="전달 방법" required>
              <ChipRow
                value={state.receiveMethod}
                options={[
                  { value: "DIRECT",   label: "직거래만" },
                  { value: "DELIVERY", label: "택배만" },
                  { value: "BOTH",     label: "둘 다 가능" },
                ]}
                onChange={(v) => update({ receiveMethod: v })}
              />
              <div className="field__hint" style={{ marginTop: 10 }}>
                택배 거래 시 받는 분이 배송비를 부담합니다.
              </div>
            </FormSection>
          )}

          {/* Description */}
          <FormSection title="자세한 설명" required>
            <TextareaField
              value={state.description}
              onChange={(v) => update({ description: v })}
              placeholder={tradeType === "DONATION"
                ? "상품 상태, 사이즈, 거래 방법 등 자세히 적어주세요."
                : "구성품, 사용감, 결함, 거래 방법 등 자세히 적어주세요."}
              maxLength={1000}
              error={showErrors ? errors.description : null}
            />
          </FormSection>

          {/* Extra prefs */}
          <FormSection title="기타 설정">
            {tradeType === "AUCTION" && (
              <PrefRow
                label="마감 5분 이내 입찰 시 자동연장"
                desc="막판 1분 입찰 폭주 시 5분씩 마감이 연장돼요."
                checked={state.autoExtend}
                onChange={(v) => update({ autoExtend: v })}
              />
            )}
            <PrefRow
              label="채팅으로만 문의 받기"
              desc="댓글 없이 채팅으로만 연락받을 수 있어요."
              checked={state.directOnly}
              onChange={(v) => update({ directOnly: v })}
            />
          </FormSection>
        </form>

        <SubmitBar
          canSubmit={canSubmit}
          submitLabel={isEdit ? "수정 완료" : (tradeType === "DONATION" ? "나눔 등록" : "경매 시작")}
          onDraft={isEdit ? null : onDraft}
          onSubmit={onSubmit}
        />
      </div>

      {confirmExit && (
        <ConfirmDialog
          title={isEdit ? "수정을 취소할까요?" : "작성을 그만둘까요?"}
          desc={isEdit
            ? "변경사항이 저장되지 않아요."
            : "지금 떠나면 작성 중인 내용이 사라져요. 임시저장으로 보관할 수 있어요."}
          cancelLabel="계속 작성"
          confirmLabel={isEdit ? "변경사항 버리기" : "그만두기"}
          danger
          onCancel={() => setConfirmExit(false)}
          onConfirm={() => { window.location.href = "Main.html"; }}
        />
      )}

      <Toast msg={toast} />
      <WriteFormTweaks tweaks={tweaks} setTweak={setTweak} mode={mode} />
    </>
  );
}

/* ---------- DeleteAction button + confirm (edit mode header) ---------- */
function DeleteAction({ onConfirmDelete }) {
  const [open, setOpen] = useState(false);
  return (
    <>
      <button
        className="iconbtn"
        onClick={() => setOpen(true)}
        aria-label="게시글 삭제"
        style={{ color: "var(--color-negative-deep)" }}
      >
        <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
          <polyline points="3 6 5 6 21 6" />
          <path d="M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6" />
          <path d="M10 11v6" /><path d="M14 11v6" />
          <path d="M9 6V4a1 1 0 0 1 1-1h4a1 1 0 0 1 1 1v2" />
        </svg>
      </button>
      {open && (
        <ConfirmDialog
          title="이 게시글을 삭제할까요?"
          desc="삭제한 글은 복구할 수 없어요."
          cancelLabel="유지"
          confirmLabel="삭제"
          danger
          onCancel={() => setOpen(false)}
          onConfirm={() => { setOpen(false); onConfirmDelete(); }}
        />
      )}
    </>
  );
}

/* ---------- Tweaks ---------- */
function WriteFormTweaks({ tweaks, setTweak, mode }) {
  const rawMode = window.WRITE_MODE;
  return (
    <TweaksPanel title="Tweaks">
      {rawMode === "EDIT" && (
        <TweakSection label="수정 대상">
          <TweakRadio
            label="거래 방식"
            value={tweaks.editKind}
            options={[
              { value: "DONATION", label: "나눔 글 수정" },
              { value: "AUCTION", label: "경매 글 수정" },
            ]}
            onChange={(v) => setTweak("editKind", v)}
          />
        </TweakSection>
      )}
      <TweakSection label="검증">
        <TweakToggle
          label="필수 항목 에러 강제 표시"
          value={tweaks.forceErrors}
          onChange={(v) => setTweak("forceErrors", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          켜면 비어있는 필드의 에러 메시지가 즉시 표시돼요. 평소엔 등록 버튼을 누른 뒤에만 보입니다.
        </div>
      </TweakSection>
      <TweakSection label="현재 모드">
        <div style={{ fontSize: 13, color: "var(--color-body)", lineHeight: 1.6 }}>
          <code style={{ background: "var(--color-canvas-soft)", padding: "2px 6px", borderRadius: 4 }}>{mode}</code>
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
