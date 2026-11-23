/* temperaturehistory-app.jsx — S38 온도 변화 이력 (F89) */
const { useMemo } = React;
const { WriteTopBar, TempMeter, EmptyState, MPI } = window;

function TempChart({ history }) {
  if (history.length < 2) return null;
  const ordered = [...history].slice().reverse(); // oldest → newest
  const W = 320, H = 100, P = 8;
  const values = ordered.map(h => h.after);
  const min = Math.min(...values) - 0.3;
  const max = Math.max(...values) + 0.3;
  const stepX = (W - 2 * P) / (ordered.length - 1);
  const xy = ordered.map((h, i) => [
    P + i * stepX,
    H - P - ((h.after - min) / Math.max(0.5, max - min)) * (H - 2 * P),
  ]);
  const path = xy.map(([x, y], i) => `${i === 0 ? "M" : "L"}${x.toFixed(1)} ${y.toFixed(1)}`).join(" ");
  const area = `${path} L${xy[xy.length - 1][0]} ${H - P} L${xy[0][0]} ${H - P} Z`;
  return (
    <svg viewBox={`0 0 ${W} ${H}`} preserveAspectRatio="none" style={{ width: "100%", height: 120 }}>
      <defs>
        <linearGradient id="tempG" x1="0" y1="0" x2="0" y2="1">
          <stop offset="0" stopColor="#e8b896" stopOpacity="0.6" />
          <stop offset="1" stopColor="#e8b896" stopOpacity="0" />
        </linearGradient>
      </defs>
      <path d={area} fill="url(#tempG)" />
      <path d={path} stroke="var(--color-ink)" strokeWidth="2.2" fill="none" strokeLinejoin="round" strokeLinecap="round" />
      {xy.map(([x, y], i) => (
        <circle key={i} cx={x} cy={y} r={i === xy.length - 1 ? 4.5 : 2.5}
          fill={i === xy.length - 1 ? "var(--color-primary)" : "var(--color-ink)"}
          stroke={i === xy.length - 1 ? "var(--color-ink)" : "none"} strokeWidth="2" />
      ))}
    </svg>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const me = window.ME;
  const history = window.TEMP_HISTORY;
  const onBack = () => { window.location.href = "MyPage.html"; };

  const stats = useMemo(() => {
    const ups = history.filter(h => h.delta > 0 && h.type !== "INITIAL").length;
    const downs = history.filter(h => h.delta < 0).length;
    const totalDelta = history.filter(h => h.type !== "INITIAL").reduce((s, h) => s + h.delta, 0);
    return { ups, downs, totalDelta };
  }, [history]);

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="온도 변화 이력" onBack={onBack} />

        <section className="temp-summary">
          <TempMeter value={me.temperature} delta={0.5} />
          <div className="temp-chart" style={{ marginTop: 12 }}>
            <TempChart history={history} />
          </div>
          <div style={{ display: "grid", gridTemplateColumns: "repeat(3, 1fr)", gap: 12, marginTop: 14 }}>
            <div style={{ textAlign: "center" }}>
              <div style={{ fontWeight: 700, fontSize: 18, color: "var(--color-positive-deep)" }}>+{stats.ups}</div>
              <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>상승 이벤트</div>
            </div>
            <div style={{ textAlign: "center" }}>
              <div style={{ fontWeight: 700, fontSize: 18, color: "var(--color-negative-darkest)" }}>−{stats.downs}</div>
              <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>하락 이벤트</div>
            </div>
            <div style={{ textAlign: "center" }}>
              <div style={{ fontWeight: 700, fontSize: 18, color: "var(--color-ink)" }}>
                {stats.totalDelta >= 0 ? "+" : ""}{stats.totalDelta.toFixed(1)}°
              </div>
              <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>가입 후 누적</div>
            </div>
          </div>
        </section>

        <section className="temp-timeline">
          {history.map((h) => (
            <div key={h.id} className="temp-event">
              <div className={`temp-event__node ${h.delta < 0 ? "temp-event__node--down" : ""} ${h.type === "INITIAL" ? "temp-event__node--initial" : ""}`} />
              <div className="temp-event__body">
                <div className="temp-event__title">{h.title}</div>
                <div className="temp-event__sub">
                  {h.counterpart !== "—" && <>{h.counterpart} · </>}
                  {window.formatDate(h.at)}
                </div>
              </div>
              <div style={{ textAlign: "right" }}>
                {h.type === "INITIAL" ? (
                  <div style={{ fontWeight: 700, fontSize: 13, color: "var(--color-mute)" }}>기준</div>
                ) : (
                  <div className={`temp-event__delta ${h.delta < 0 ? "temp-event__delta--down" : ""}`}>
                    {h.delta > 0 ? "+" : ""}{h.delta.toFixed(1)}°
                  </div>
                )}
                <div className="temp-event__after">→ {h.after.toFixed(1)}°C</div>
              </div>
            </div>
          ))}
        </section>

        <div style={{ padding: "16px 20px 28px", fontSize: 11.5, color: "var(--color-mute)", textAlign: "center", lineHeight: "18px" }}>
          매너 온도는 거래 완료, 신고 처리 결과에 따라 자동으로 변경돼요.<br />
          (가입 시작 온도 36.5°C · 거래 완료 +0.5°C · 거래 취소 -0.2°C)
        </div>
      </div>

      <TweaksPanel title="Tweaks" />
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
