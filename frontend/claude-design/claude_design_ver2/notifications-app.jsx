/* notifications-app.jsx — S39 알림 목록 (F93, F96) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "UNREAD", label: "안 읽음" },
  { value: "BID", label: "경매" },
  { value: "CHAT", label: "채팅" },
  { value: "TRADE", label: "거래" },
  { value: "PAYMENT", label: "결제" },
  { value: "SYSTEM", label: "공지" },
];

function NotifRow({ n, onClick }) {
  const Icon = window.NotifyIcons[n.type] || window.NotifyIcons.SYSTEM;
  return (
    <a className={`notif-row ${!n.read ? "notif-row--unread" : ""}`} href={n.href} onClick={onClick}>
      {!n.read && <span className="notif-row__dot" />}
      <div className={`notif-row__icon notif-row__icon--${n.type.toLowerCase()}`}>
        <Icon />
      </div>
      <div className="notif-row__body">
        <div className="notif-row__title">{n.title}</div>
        <div className="notif-row__desc">{n.desc}</div>
        <div className="notif-row__meta">{n.meta}</div>
      </div>
      <div className="notif-row__time">{window.formatRel(n.at)}</div>
    </a>
  );
}

function groupByDay(items) {
  const groups = new Map();
  for (const n of items) {
    const d = new Date(n.at);
    const diff = Date.now() - d.getTime();
    let label;
    if (diff < 86400000) label = "오늘";
    else if (diff < 2 * 86400000) label = "어제";
    else if (diff < 7 * 86400000) label = "이번 주";
    else label = "이전";
    if (!groups.has(label)) groups.set(label, []);
    groups.get(label).push(n);
  }
  return [...groups.entries()];
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const [items, setItems] = useState(window.NOTIFICATIONS);

  const visible = useMemo(() => {
    if (filter === "ALL") return items;
    if (filter === "UNREAD") return items.filter(n => !n.read);
    return items.filter(n => n.type === filter);
  }, [filter, items]);

  const counts = useMemo(() => ({
    ALL: items.length,
    UNREAD: items.filter(n => !n.read).length,
    BID: items.filter(n => n.type === "BID").length,
    CHAT: items.filter(n => n.type === "CHAT").length,
    TRADE: items.filter(n => n.type === "TRADE").length,
    PAYMENT: items.filter(n => n.type === "PAYMENT").length,
    SYSTEM: items.filter(n => n.type === "SYSTEM").length,
  }), [items]);

  const onBack = () => { window.location.href = "MyPage.html"; };
  const markAllRead = () => setItems(items.map(n => ({ ...n, read: true })));

  const grouped = groupByDay(visible);

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="알림" onBack={onBack} />

        <div className="notif-bulk-bar">
          <span>안 읽은 알림 <strong style={{ color: "var(--color-ink)" }}>{counts.UNREAD}</strong>개</span>
          <button className="notif-bulk-bar__btn" onClick={markAllRead} type="button">
            모두 읽음 처리
          </button>
        </div>

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map(f => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            icon={<window.NotifyIcons.Bell />}
            title="알림이 없어요"
            desc="새 입찰, 채팅, 거래 알림이 여기 표시돼요."
          />
        ) : grouped.map(([day, list]) => (
          <div key={day}>
            <div className="notif-day">{day}</div>
            {list.map((n) => <NotifRow key={n.id} n={n} onClick={(e) => {
              setItems(items.map(it => it.id === n.id ? { ...it, read: true } : it));
            }} />)}
          </div>
        ))}
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakSelect label="filter" value={filter}
            options={FILTERS.map(f => ({value:f.value,label:f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
