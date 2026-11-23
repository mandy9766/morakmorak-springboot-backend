/* chatlist-app.jsx — S19 채팅방 목록 (F70, F78, F80)
   - 채팅방 목록을 마지막 메시지 시간 내림차순으로 정렬
   - 거래 진행/완료/취소 상태 배지
   - 안 읽은 메시지 수 표시
*/

const { useState, useMemo } = React;
const { WriteTopBar, Toast, useToast } = window;

function formatRel(iso) {
  const diff = Date.now() - new Date(iso).getTime();
  const MIN = 60 * 1000, HOUR = 60 * MIN, DAY = 24 * HOUR;
  if (diff < MIN) return "방금";
  if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 전`;
  if (diff < 7 * DAY) return `${Math.floor(diff / DAY)}일 전`;
  return new Date(iso).toLocaleDateString("ko-KR", { month: "numeric", day: "numeric" });
}

const STATE_BADGE = {
  CREATED:        { cls: "chatroom-row__statebadge--payment",   label: "거래시작" },
  IN_TRADE:       null,
  PAYMENT_READY:  { cls: "chatroom-row__statebadge--payment",   label: "결제대기" },
  COMPLETED:      { cls: "chatroom-row__statebadge--completed", label: "거래완료" },
  CANCELED:       { cls: "chatroom-row__statebadge--canceled",  label: "거래취소" },
};

function ChatRoomRow({ room }) {
  const isEnded = room.roomStatus === "COMPLETED" || room.roomStatus === "CANCELED";
  const badge = STATE_BADGE[room.tradeStatus];
  const last = room.lastMessage;
  const lastMsgPrefix = last?.type === "SYSTEM"
    ? <span className="chatroom-row__lastmsg--system">{last.content}</span>
    : last?.type === "PAY_CARD"
    ? <span className="chatroom-row__lastmsg--system">💳 {last.content}</span>
    : (last?.content || "");

  return (
    <a
      href={`ChatRoom.html?id=${room.roomId}`}
      className={`chatroom-row ${isEnded ? "chatroom-row--ended" : ""}`}
    >
      <div className="chatroom-row__thumb">
        {window.postThumbSvg(room.post.thumb)}
        <div className={`chatroom-row__thumb-badge ${room.tradeType === "DONATION" ? "chatroom-row__thumb-badge--donation" : "chatroom-row__thumb-badge--auction"}`}>
          {room.tradeType === "DONATION" ? "나눔" : "경매"}
        </div>
      </div>
      <div className="chatroom-row__body">
        <div className="chatroom-row__head">
          <div className="chatroom-row__counterpart">
            {room.counterpart.nickname}
            <span style={{ fontSize: 11, color: "var(--color-mute)", fontWeight: 500, marginLeft: 6 }}>
              {room.counterpart.regionShort}
            </span>
          </div>
          <span className="chatroom-row__time">{formatRel(room.lastMessageAt)}</span>
        </div>
        <div className="chatroom-row__post">{room.post.title}</div>
        <div className="chatroom-row__lastmsg">
          {badge && <span className={`chatroom-row__statebadge ${badge.cls}`}>{badge.label}</span>}
          {lastMsgPrefix}
        </div>
      </div>
      <div className="chatroom-row__right">
        {room.unread > 0 && !isEnded && (
          <span className="chatroom-row__unread">{room.unread > 99 ? "99+" : room.unread}</span>
        )}
      </div>
    </a>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState("ALL"); // ALL | DONATION | AUCTION
  const [toast] = useToast();

  const rooms = useMemo(() => {
    let arr = [...window.ROOMS];
    if (tweaks.size === "empty") return [];
    if (filter === "DONATION") arr = arr.filter((r) => r.tradeType === "DONATION");
    if (filter === "AUCTION")  arr = arr.filter((r) => r.tradeType === "AUCTION");
    return arr.sort((a, b) => +new Date(b.lastMessageAt) - +new Date(a.lastMessageAt));
  }, [filter, tweaks.size]);

  const totalUnread = window.ROOMS.reduce((sum, r) => sum + r.unread, 0);

  const onBack = () => { window.location.href = "Main.html"; };

  return (
    <>
      <div className="shell shell--notice">
        <WriteTopBar
          title={`채팅${totalUnread > 0 ? ` (${totalUnread})` : ""}`}
          onBack={onBack}
        />

        <div className="chatlist__filter">
          <button
            className={`chatlist__filter-btn ${filter === "ALL" ? "chatlist__filter-btn--active" : ""}`}
            onClick={() => setFilter("ALL")}
          >전체 {window.ROOMS.length}</button>
          <button
            className={`chatlist__filter-btn ${filter === "DONATION" ? "chatlist__filter-btn--active" : ""}`}
            onClick={() => setFilter("DONATION")}
          >나눔</button>
          <button
            className={`chatlist__filter-btn ${filter === "AUCTION" ? "chatlist__filter-btn--active" : ""}`}
            onClick={() => setFilter("AUCTION")}
          >경매</button>
        </div>

        {rooms.length === 0 ? (
          <div className="chatlist-empty">
            아직 채팅방이 없어요.<br />
            나눔에 신청하거나 경매에서 낙찰받으면 채팅이 시작돼요.
          </div>
        ) : (
          <div className="chatlist">
            {rooms.map((r) => <ChatRoomRow key={r.roomId} room={r} />)}
          </div>
        )}
      </div>

      <Toast msg={toast} />
      <ChatListTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function ChatListTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="목록 상태">
        <TweakRadio
          label="채팅방 수"
          value={tweaks.size}
          options={[
            { value: "full", label: "6개" },
            { value: "empty", label: "없음" },
          ]}
          onChange={(v) => setTweak("size", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          나눔 채팅방은 카라멜 배지, 경매는 잉크 배지로 구분됩니다.
          거래 상태 배지(결제대기/거래완료/거래취소)가 마지막 메시지 앞에 표시돼요.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
