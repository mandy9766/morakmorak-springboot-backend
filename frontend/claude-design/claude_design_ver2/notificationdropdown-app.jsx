/* notificationdropdown-app.jsx — S40 알림 벨 드롭다운 (F95) */
const { useState } = React;
const { NotifyIcons } = window;

function DDRow({ n }) {
  const Icon = NotifyIcons[n.type] || NotifyIcons.SYSTEM;
  return (
    <a className={`dd-row ${!n.read ? "dd-row--unread" : ""}`} href={n.href}>
      <div className={`notif-row__icon notif-row__icon--${n.type.toLowerCase()}`} style={{ width: 32, height: 32 }}>
        <Icon />
      </div>
      <div style={{ minWidth: 0 }}>
        <div className="dd-row__title">{n.title}</div>
        <div style={{ fontSize: 11.5, color: "var(--color-mute)", marginTop: 2 }}>{n.meta}</div>
      </div>
      <div className="dd-row__time">{window.formatRel(n.at)}</div>
    </a>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [open, setOpen] = useState(tweaks.open);
  React.useEffect(() => { setOpen(tweaks.open); }, [tweaks.open]);

  const items = window.NOTIFICATIONS;
  const unread = items.filter(n => !n.read).length;
  const preview = items.slice(0, 5);

  return (
    <>
      <div className="dd-stage">
        {/* Mock host header */}
        <header className="dd-host">
          <div className="dd-host__brand">나눔터</div>
          <div style={{ position: "relative" }}>
            <button
              className="dd-host__bell"
              type="button"
              onClick={() => { const v = !open; setOpen(v); setTweak("open", v); }}
              aria-label="알림"
            >
              <NotifyIcons.Bell />
              {unread > 0 && (
                <span className="dd-host__bell-badge">{unread > 9 ? "9+" : unread}</span>
              )}
            </button>

            {open && (
              <div className="dd-panel" onClick={(e) => e.stopPropagation()}>
                <div className="dd-panel__head">
                  <span className="dd-panel__title">알림 <span style={{ color: "var(--color-mute)", fontWeight: 500 }}>({unread})</span></span>
                  <button className="dd-panel__action" type="button">모두 읽음</button>
                </div>
                <div className="dd-panel__list">
                  {preview.map((n) => <DDRow key={n.id} n={n} />)}
                </div>
                <div className="dd-panel__foot">
                  <a href="Notifications.html">전체 알림 보기 →</a>
                </div>
              </div>
            )}
          </div>
        </header>

        {/* Fake page content underneath */}
        <main style={{ padding: 20, color: "var(--color-mute)", fontSize: 13, lineHeight: 1.6 }}>
          <div style={{
            background: "var(--color-canvas)",
            padding: 20, borderRadius: 16,
            textAlign: "center",
          }}>
            <div style={{ fontSize: 12.5, color: "var(--color-mute)" }}>
              여기는 메인 페이지를 흉내 낸 영역이에요.<br />
              우측 상단 알림 벨을 눌러 드롭다운을 확인하세요.
            </div>
          </div>
          <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 12, marginTop: 14 }}>
            {[0, 1, 2, 3].map((i) => (
              <div key={i} style={{
                background: "var(--color-canvas)", borderRadius: 14, padding: 14,
                aspectRatio: "1 / 1.3",
                display: "flex", flexDirection: "column", justifyContent: "flex-end",
                color: "var(--color-mute)", fontSize: 11.5,
              }}>
                <div style={{ height: "60%", background: "var(--color-canvas-soft)", borderRadius: 10, marginBottom: 10 }} />
                상품 카드 (placeholder)
              </div>
            ))}
          </div>
        </main>
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="드롭다운 상태">
          <TweakToggle label="열림" value={open}
            onChange={(v) => { setOpen(v); setTweak("open", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
