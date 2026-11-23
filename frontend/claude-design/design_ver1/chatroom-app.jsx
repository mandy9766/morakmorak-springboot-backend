/* chatroom-app.jsx — S20 채팅방 상세 (거래 상태별 분기) + S21 결제요청 + S22 결제하기 + S23 거래취소 모달.
   상태 기반 분기:
     • IN_TRADE → 판매자: '결제 요청' 버튼 표시
                  구매자: '결제 대기 요청해 주세요' 안내 (또는 비표시)
                  나눔: 나눔자만 '나눔 완료' 버튼
     • PAYMENT_READY → 구매자: '결제하기' 버튼 활성화
                       판매자: '결제 대기 중' 안내
     • COMPLETED → '거래 완료' + 감사 메시지 CTA
     • CANCELED → composer 잠금, 마지막 시스템 메시지 표시
*/

const { useState, useEffect, useMemo, useRef } = React;
const { WriteTopBar, ConfirmDialog, Toast, useToast, WI } = window;

const CI = {
  Back: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="15 18 9 12 15 6" /></svg>,
  More: (p) => <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><circle cx="12" cy="5" r="1.2" fill="currentColor" /><circle cx="12" cy="12" r="1.2" fill="currentColor" /><circle cx="12" cy="19" r="1.2" fill="currentColor" /></svg>,
  Right: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="9 18 15 12 9 6" /></svg>,
  Plus: (p) => <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="12" y1="5" x2="12" y2="19" /><line x1="5" y1="12" x2="19" y2="12" /></svg>,
  Send: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><line x1="22" y1="2" x2="11" y2="13" /><polygon points="22 2 15 22 11 13 2 9 22 2" /></svg>,
  Pay: (p) => <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><rect x="2" y="5" width="20" height="14" rx="2" /><line x1="2" y1="10" x2="22" y2="10" /></svg>,
  Check: (p) => <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round" {...p}><polyline points="20 6 9 17 4 12" /></svg>,
  Heart: (p) => <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" {...p}><path d="M14 14.76V3.5a2.5 2.5 0 0 0-5 0v11.26a4 4 0 1 0 5 0z" /></svg>,
};

function formatPriceWon(n) { return n == null ? "" : n.toLocaleString("ko-KR") + "원"; }
function fmtTime(iso) {
  const d = new Date(iso);
  const h = d.getHours(), m = d.getMinutes();
  const ampm = h < 12 ? "오전" : "오후";
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${ampm} ${h12}:${m < 10 ? "0" + m : m}`;
}
function dayLabel(iso) {
  const d = new Date(iso);
  const today = new Date();
  const sameDay = d.toDateString() === today.toDateString();
  const yest = new Date(today); yest.setDate(today.getDate() - 1);
  const isYest = d.toDateString() === yest.toDateString();
  if (sameDay) return "오늘";
  if (isYest) return "어제";
  return `${d.getFullYear()}.${(d.getMonth() + 1).toString().padStart(2, "0")}.${d.getDate().toString().padStart(2, "0")}`;
}
function getQueryId() {
  const p = new URLSearchParams(window.location.search);
  return p.get("id") ? Number(p.get("id")) : 1;
}

/* ---------- Top bar with counterpart ---------- */
function TopBar({ room, onBack, onMenu }) {
  return (
    <header className="chatroom-topbar">
      <button className="iconbtn" onClick={onBack} aria-label="뒤로"><CI.Back /></button>
      <div className="chatroom-topbar__title">
        <div className="chatroom-topbar__avatar" style={{ background: window.avatarColor(room.counterpart.nickname) }}>
          {room.counterpart.nickname.charAt(0)}
        </div>
        <div className="chatroom-topbar__name">
          <strong>{room.counterpart.nickname}</strong>
          <span><CI.Heart /> 매너 {room.counterpart.temperature.toFixed(1)}°C</span>
        </div>
      </div>
      <button className="iconbtn" onClick={onMenu} aria-label="더보기"><CI.More /></button>
    </header>
  );
}

/* ---------- Post strip ---------- */
function PostStrip({ room, onOpenPost }) {
  return (
    <div className="chat-post-strip" onClick={onOpenPost}>
      <div className="chat-post-strip__thumb">{window.postThumbSvg(room.post.thumb)}</div>
      <div className="chat-post-strip__body">
        <div className="chat-post-strip__title">{room.post.title}</div>
        <div className="chat-post-strip__price">
          {room.tradeType === "DONATION" ? "나눔" : formatPriceWon(room.post.finalPrice)}
        </div>
      </div>
      <span className="chat-post-strip__arrow"><CI.Right /></span>
    </div>
  );
}

/* ---------- Trade state strip — branches by trade.status + iAm ----------
   F52: 판매자만 결제요청 가능
   F53: 거래 상태가 PAYMENT_READY인 경우에만 구매자 결제하기 활성화
   R20-R21: 판매자가 결제요청해야만 구매자가 결제 가능 */
function TradeStateStrip({ room, iAm, onRequestPayment, onPay, onCompleteDonation, onCancel }) {
  const status = room.tradeStatus;

  if (status === "CANCELED") {
    return (
      <div className="trade-state">
        <div className="trade-state__info">
          <div className="trade-state__label">거래 상태</div>
          <div className="trade-state__title trade-state__title--neg">거래 취소됨</div>
          <div className="trade-state__sub">취소된 거래는 추가 메시지를 보낼 수 없어요</div>
        </div>
      </div>
    );
  }
  if (status === "COMPLETED") {
    return (
      <div className="trade-state">
        <div className="trade-state__info">
          <div className="trade-state__label">거래 상태</div>
          <div className="trade-state__title trade-state__title--positive">거래 완료</div>
          <div className="trade-state__sub">감사 메시지를 작성해보세요</div>
        </div>
        <button className="trade-state__cta trade-state__cta--ghost" onClick={() => alert("감사 메시지 작성 (프로토타입)")}>
          감사 메시지
        </button>
      </div>
    );
  }

  // DONATION flow: 나눔자(seller)에게만 '나눔 완료' 버튼
  if (room.tradeType === "DONATION") {
    if (iAm === "seller") {
      return (
        <div className="trade-state">
          <div className="trade-state__info">
            <div className="trade-state__label">나눔 진행 중</div>
            <div className="trade-state__title">물건을 전달했나요?</div>
            <div className="trade-state__sub">전달 완료 후 나눔 완료 처리해주세요</div>
          </div>
          <button className="trade-state__cta trade-state__cta--ink" onClick={onCompleteDonation}>
            나눔 완료
          </button>
        </div>
      );
    }
    return (
      <div className="trade-state">
        <div className="trade-state__info">
          <div className="trade-state__label">나눔 진행 중</div>
          <div className="trade-state__title">{room.counterpart.nickname}님과 일정을 조율해주세요</div>
        </div>
      </div>
    );
  }

  // AUCTION flow
  if (status === "IN_TRADE") {
    if (iAm === "seller") {
      // S21 — 판매자: 결제 요청 버튼
      return (
        <div className="trade-state">
          <div className="trade-state__info">
            <div className="trade-state__label">거래 진행 중</div>
            <div className="trade-state__title">물건을 만나서 확인했나요?</div>
            <div className="trade-state__sub">만난 후에 결제 요청을 보내주세요</div>
          </div>
          <button className="trade-state__cta trade-state__cta--primary" onClick={onRequestPayment}>
            <CI.Pay />
            결제 요청
          </button>
        </div>
      );
    }
    return (
      <div className="trade-state">
        <div className="trade-state__info">
          <div className="trade-state__label">거래 진행 중</div>
          <div className="trade-state__title">판매자의 결제 요청을 기다려요</div>
          <div className="trade-state__sub">만남 후 판매자가 결제 요청을 보내면 결제할 수 있어요</div>
        </div>
      </div>
    );
  }
  if (status === "PAYMENT_READY") {
    if (iAm === "buyer") {
      // S22 — 구매자: 결제하기 버튼
      return (
        <div className="trade-state">
          <div className="trade-state__info">
            <div className="trade-state__label trade-state__title--accent">결제 요청 도착</div>
            <div className="trade-state__title">{formatPriceWon(room.post.finalPrice)}을 결제해주세요</div>
            <div className="trade-state__sub">물품을 직접 확인한 후 결제해주세요</div>
          </div>
          <button className="trade-state__cta trade-state__cta--ink" onClick={onPay}>
            결제하기
          </button>
        </div>
      );
    }
    return (
      <div className="trade-state">
        <div className="trade-state__info">
          <div className="trade-state__label">거래 상태</div>
          <div className="trade-state__title">구매자의 결제를 기다리는 중</div>
          <div className="trade-state__sub">결제가 완료되면 자동으로 알림이 와요</div>
        </div>
      </div>
    );
  }

  return null;
}

/* ---------- Message renderer ---------- */
function MessageItem({ msg, room, prev, iAm, onPayCardClick }) {
  // Day separator
  const showDay = !prev || (new Date(msg.createdAt).toDateString() !== new Date(prev.createdAt).toDateString());

  if (msg.type === "SYSTEM") {
    return (
      <>
        {showDay && <div className="msg-day">{dayLabel(msg.createdAt)}</div>}
        <div className="msg-system">{msg.content}</div>
      </>
    );
  }
  if (msg.type === "PAY_CARD") {
    const paid = msg.payStatus === "PAID";
    const isMyAction = (iAm === "buyer" && !paid) || paid; // buyer should click; seller sees status
    return (
      <>
        {showDay && <div className="msg-day">{dayLabel(msg.createdAt)}</div>}
        <div className="msg-card">
          <div className="msg-card__head">
            <div className="msg-card__icon"><CI.Pay /></div>
            <div>
              <div className="msg-card__title">{paid ? "결제 완료" : "결제 요청"}</div>
              <div className="msg-card__sub">{paid ? "거래가 마무리됐어요" : "구매자의 결제를 기다리는 중"}</div>
            </div>
          </div>
          <div className="msg-card__price-row">
            <span className="msg-card__price-label">결제 금액</span>
            <span className="msg-card__price-value">{formatPriceWon(msg.amount)}</span>
          </div>
          {paid ? (
            <div className="msg-card__status">
              <CI.Check /> 결제 완료 · {fmtTime(msg.createdAt)}
            </div>
          ) : iAm === "buyer" ? (
            <button className="msg-card__cta msg-card__cta--primary" onClick={onPayCardClick}>
              {formatPriceWon(msg.amount)} 결제하기
            </button>
          ) : (
            <button className="msg-card__cta" disabled>
              구매자 결제 대기 중
            </button>
          )}
        </div>
      </>
    );
  }

  // Text messages
  const mine = !!msg.mine;
  return (
    <>
      {showDay && <div className="msg-day">{dayLabel(msg.createdAt)}</div>}
      <div className={`msg-row ${mine ? "msg-row--out" : "msg-row--in"}`}>
        {mine && (
          <span className="msg-meta">
            {msg.read && <span className="msg-meta__read">읽음 · </span>}
            {fmtTime(msg.createdAt)}
          </span>
        )}
        <div className={`msg-bubble ${mine ? "msg-bubble--out" : "msg-bubble--in"}`}>
          {msg.content}
        </div>
        {!mine && <span className="msg-meta">{fmtTime(msg.createdAt)}</span>}
      </div>
    </>
  );
}

/* ---------- Composer ---------- */
function Composer({ disabled, lockedReason, onSend }) {
  const [text, setText] = useState("");
  if (disabled) {
    return (
      <div className="chat-composer chat-composer--locked">
        <strong>{lockedReason}</strong>
      </div>
    );
  }
  const trimmed = text.trim();
  const send = () => {
    if (!trimmed) return;
    onSend(trimmed);
    setText("");
  };
  return (
    <div className="chat-composer">
      <button className="chat-composer__attach" aria-label="첨부"><CI.Plus /></button>
      <textarea
        className="chat-composer__input"
        rows="1"
        placeholder="메시지 보내기"
        value={text}
        onChange={(e) => setText(e.target.value)}
        onKeyDown={(e) => {
          if (e.key === "Enter" && !e.shiftKey) {
            e.preventDefault(); send();
          }
        }}
      />
      <button className="chat-composer__send" onClick={send} disabled={!trimmed} aria-label="전송"><CI.Send /></button>
    </div>
  );
}

/* ---------- Cancel trade modal (S23) ---------- */
const CANCEL_REASONS = [
  { id: "CHANGE_OF_MIND", label: "단순 변심" },
  { id: "NO_RESPONSE", label: "연락 두절" },
  { id: "ITEM_ISSUE", label: "물품 상태 / 설명과 다름" },
  { id: "ETC", label: "기타" },
];
function CancelTradeModal({ onClose, onConfirm }) {
  const [reason, setReason] = useState(null);
  const [detail, setDetail] = useState("");
  const canSubmit = reason !== null;

  return (
    <div className="flow-modal-shell" onClick={onClose}>
      <div className="flow-modal" onClick={(e) => e.stopPropagation()}>
        <div className="flow-modal__handle" />
        <div className="flow-modal__head">
          <div className="flow-modal__title">거래를 취소할까요?</div>
          <button className="flow-modal__close" onClick={onClose} aria-label="닫기">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><line x1="18" y1="6" x2="6" y2="18" /><line x1="6" y1="6" x2="18" y2="18" /></svg>
          </button>
        </div>
        <div className="flow-modal__body">
          <p style={{ fontSize: 13.5, color: "var(--color-body)", lineHeight: "20px", margin: "0 0 14px" }}>
            취소된 거래는 되돌릴 수 없어요. 잦은 취소는 매너 온도에 영향을 줄 수 있어요.
          </p>

          <div className="cancel-reasons">
            {CANCEL_REASONS.map((r) => (
              <div
                key={r.id}
                className={`cancel-reason ${reason === r.id ? "cancel-reason--active" : ""}`}
                onClick={() => setReason(r.id)}
              >
                <span className="cancel-reason__radio" />
                <span className="cancel-reason__label">{r.label}</span>
              </div>
            ))}
          </div>

          <div className="field">
            <label className="field__label">상세 사유 (선택)</label>
            <textarea
              className="field__textarea"
              value={detail}
              onChange={(e) => setDetail(e.target.value)}
              placeholder="상대방에게 전달되지는 않고, 운영팀이 분쟁 조정 시 참고해요."
              maxLength={500}
              style={{ minHeight: 100 }}
            />
          </div>
        </div>
        <div className="flow-modal__footer">
          <button className="flow-modal__btn flow-modal__btn--ghost" onClick={onClose}>다음에</button>
          <button
            className="flow-modal__btn"
            style={{ background: "var(--color-negative-deep)", color: "#fff" }}
            disabled={!canSubmit}
            aria-disabled={!canSubmit}
            onClick={() => onConfirm({ reason, detail })}
          >
            거래 취소
          </button>
        </div>
      </div>
    </div>
  );
}

/* ---------- Chat menu ---------- */
function ChatMenu({ canCancel, onCancel, onReport, onLeave, onClose }) {
  return (
    <>
      <div style={{ position: "fixed", inset: 0, zIndex: 55 }} onClick={onClose} />
      <div className="chat-menu">
        {canCancel && (
          <button className="chat-menu__item chat-menu__item--danger" onClick={onCancel}>거래 취소 요청</button>
        )}
        <button className="chat-menu__item" onClick={onReport}>신고하기</button>
        <button className="chat-menu__item" onClick={onLeave}>채팅방 나가기</button>
      </div>
    </>
  );
}

/* ---------- App ---------- */
function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const initialId = useMemo(getQueryId, []);

  // Resolve room (tweak overrides query if set)
  const roomId = tweaks.roomId || initialId;
  const baseRoom = useMemo(() => window.getRoom(roomId), [roomId]);

  // Local state that can be mutated by tweaks (status), and by actions (request payment / cancel)
  const [tradeStatus, setTradeStatus] = useState(baseRoom.tradeStatus);
  useEffect(() => { setTradeStatus(baseRoom.tradeStatus); }, [baseRoom.tradeStatus]);
  // tweak override of status
  useEffect(() => {
    if (tweaks.status) setTradeStatus(tweaks.status);
  }, [tweaks.status]);

  // tweak override of perspective
  const iAm = tweaks.iAm || baseRoom.iAm;

  const room = { ...baseRoom, tradeStatus, iAm };

  const [messages, setMessages] = useState(() => window.getMessages(roomId));
  useEffect(() => { setMessages(window.getMessages(roomId)); }, [roomId]);

  const [menuOpen, setMenuOpen] = useState(false);
  const [cancelOpen, setCancelOpen] = useState(false);
  const [completeOpen, setCompleteOpen] = useState(false);
  const [toast, showToast] = useToast();
  const scrollRef = useRef(null);

  // auto-scroll to bottom on message change
  useEffect(() => {
    const el = scrollRef.current;
    if (el) el.scrollTop = el.scrollHeight;
  }, [messages.length, tradeStatus]);

  const onBack = () => { window.location.href = "ChatRoomList.html"; };
  const onOpenPost = () => {
    showToast("게시글 상세로 이동");
  };

  const onSend = (content) => {
    const msg = {
      id: Math.random(),
      createdAt: new Date().toISOString(),
      sender: window.ME,
      type: "TEXT",
      content,
      mine: true,
      read: false,
    };
    setMessages((arr) => [...arr, msg]);
  };

  // S21 — seller requests payment
  const onRequestPayment = () => {
    setMessages((arr) => [
      ...arr,
      { id: Math.random(), createdAt: new Date().toISOString(), sender: null, type: "SYSTEM",
        content: "판매자가 결제를 요청했습니다." },
      { id: Math.random(), createdAt: new Date().toISOString(), sender: null, type: "PAY_CARD",
        amount: room.post.finalPrice, payStatus: "PAYMENT_READY" },
    ]);
    setTradeStatus("PAYMENT_READY");
    setTweak("status", "PAYMENT_READY");
    showToast("결제 요청을 보냈어요");
  };

  // S22 — buyer pays
  const onPay = () => {
    window.location.href = `Payment.html?tradeId=${room.tradeId}&amount=${room.post.finalPrice}`;
  };

  // Cancel modal confirm — S23
  const onCancelConfirm = ({ reason }) => {
    const reasonLabel = CANCEL_REASONS.find((r) => r.id === reason)?.label || "기타";
    setMessages((arr) => [
      ...arr,
      { id: Math.random(), createdAt: new Date().toISOString(), sender: null, type: "SYSTEM",
        content: `거래가 취소됐어요. (사유: ${reasonLabel})` },
    ]);
    setTradeStatus("CANCELED");
    setTweak("status", "CANCELED");
    setCancelOpen(false);
    showToast("거래가 취소됐어요");
  };

  const onCompleteDonation = () => setCompleteOpen(true);
  const confirmDonationComplete = () => {
    setMessages((arr) => [
      ...arr,
      { id: Math.random(), createdAt: new Date().toISOString(), sender: null, type: "SYSTEM",
        content: "나눔이 완료됐어요. 매너 온도가 올라갔어요." },
    ]);
    setTradeStatus("COMPLETED");
    setTweak("status", "COMPLETED");
    setCompleteOpen(false);
    setTimeout(() => { window.location.href = "DonationComplete.html"; }, 800);
  };

  const onReport = () => {
    setMenuOpen(false);
    showToast("신고 모달 (다음 배치에서 추가)");
  };
  const onLeave = () => {
    setMenuOpen(false);
    showToast("채팅방 나가기 (프로토타입)");
  };

  const composerLocked = tradeStatus === "CANCELED" || tradeStatus === "COMPLETED";
  const lockedReason = tradeStatus === "CANCELED"
    ? "취소된 거래는 메시지를 보낼 수 없어요"
    : "완료된 거래는 메시지를 보낼 수 없어요";

  const canCancelTrade = tradeStatus !== "CANCELED" && tradeStatus !== "COMPLETED";

  return (
    <>
      <div className="chatroom-shell">
        <TopBar room={room} onBack={onBack} onMenu={() => setMenuOpen(true)} />
        <PostStrip room={room} onOpenPost={onOpenPost} />
        <TradeStateStrip
          room={room}
          iAm={iAm}
          onRequestPayment={onRequestPayment}
          onPay={onPay}
          onCompleteDonation={onCompleteDonation}
        />
        <div className="chat-scroll" ref={scrollRef}>
          {messages.map((m, i) => (
            <MessageItem
              key={m.id}
              msg={m}
              room={room}
              prev={messages[i - 1]}
              iAm={iAm}
              onPayCardClick={onPay}
            />
          ))}
        </div>
        <Composer disabled={composerLocked} lockedReason={lockedReason} onSend={onSend} />
      </div>

      {menuOpen && (
        <ChatMenu
          canCancel={canCancelTrade}
          onCancel={() => { setMenuOpen(false); setCancelOpen(true); }}
          onReport={onReport}
          onLeave={onLeave}
          onClose={() => setMenuOpen(false)}
        />
      )}

      {cancelOpen && <CancelTradeModal onClose={() => setCancelOpen(false)} onConfirm={onCancelConfirm} />}

      {completeOpen && (
        <ConfirmDialog
          title="나눔을 완료할까요?"
          desc="완료 처리하면 두 분의 매너 온도가 올라가고, 채팅방은 종료됩니다."
          cancelLabel="다시 확인"
          confirmLabel="나눔 완료"
          onCancel={() => setCompleteOpen(false)}
          onConfirm={confirmDonationComplete}
        />
      )}

      <Toast msg={toast} />
      <ChatRoomTweaks tweaks={tweaks} setTweak={setTweak} room={baseRoom} />
    </>
  );
}

/* ---------- Tweaks ---------- */
function ChatRoomTweaks({ tweaks, setTweak, room }) {
  const roomOptions = window.ROOMS.map((r) => ({
    value: r.roomId,
    label: `#${r.roomId} ${r.tradeType === "DONATION" ? "🎁" : "⚖"} ${r.counterpart.nickname}`,
  }));
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="채팅방">
        <TweakSelect
          label="방 선택"
          value={tweaks.roomId || room.roomId}
          options={roomOptions}
          onChange={(v) => setTweak("roomId", Number(v))}
        />
      </TweakSection>
      <TweakSection label="거래 상태 강제">
        <TweakRadio
          label="trade.status"
          value={tweaks.status || ""}
          options={[
            { value: "", label: "기본" },
            { value: "IN_TRADE", label: "IN_TRADE" },
            { value: "PAYMENT_READY", label: "PAYMENT_READY" },
            { value: "COMPLETED", label: "COMPLETED" },
            { value: "CANCELED", label: "CANCELED" },
          ]}
          onChange={(v) => setTweak("status", v)}
        />
      </TweakSection>
      <TweakSection label="시점">
        <TweakRadio
          label="iAm"
          value={tweaks.iAm || ""}
          options={[
            { value: "", label: "기본" },
            { value: "buyer", label: "구매자" },
            { value: "seller", label: "판매자" },
          ]}
          onChange={(v) => setTweak("iAm", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          IN_TRADE + 판매자 시점에서 '결제 요청' 버튼, PAYMENT_READY + 구매자 시점에서 '결제하기' 버튼이 나타납니다.
          나눔 채팅방에서는 나눔자(seller)만 '나눔 완료' 버튼이 활성화됩니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
