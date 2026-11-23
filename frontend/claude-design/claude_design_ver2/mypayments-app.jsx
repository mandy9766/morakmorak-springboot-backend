/* mypayments-app.jsx — S36 내 결제 내역 (F62) */
const { useState, useMemo } = React;
const { WriteTopBar, PillTabs, ListRow, StatusPill, EmptyState, MPI } = window;

const FILTERS = [
  { value: "ALL", label: "전체" },
  { value: "PAID", label: "결제 완료" },
  { value: "FAILED", label: "결제 실패" },
  { value: "CANCELED", label: "취소" },
];

const METHOD_LABEL = { CARD: "신용카드", BANK: "계좌이체", EASY: "간편결제" };

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const [filter, setFilter] = useState(tweaks.filter || "ALL");
  const payments = window.MY_PAYMENTS;

  const visible = useMemo(() => {
    return filter === "ALL" ? payments : payments.filter(p => p.status === filter);
  }, [filter, payments]);

  const counts = useMemo(() => ({
    ALL: payments.length,
    PAID: payments.filter(p => p.status === "PAID").length,
    FAILED: payments.filter(p => p.status === "FAILED").length,
    CANCELED: payments.filter(p => p.status === "CANCELED").length,
  }), [payments]);

  const totalPaid = payments.filter(p => p.status === "PAID" && p.seller !== "내가 판매")
    .reduce((s, p) => s + p.amount, 0);

  const onBack = () => { window.location.href = "MyPage.html"; };

  return (
    <>
      <div className="shell shell--mypage-sub" style={{ minHeight: "100vh" }}>
        <WriteTopBar title="결제 내역" onBack={onBack} />

        <div className="sub-page-head" style={{ display: "flex", alignItems: "baseline", gap: 14 }}>
          <div style={{ flex: 1 }}>
            <div style={{ fontSize: 12.5, color: "var(--color-mute)", marginBottom: 4 }}>이번 달 누적 결제</div>
            <div style={{ fontFamily: "var(--font-display)", fontWeight: 900, fontSize: 26, letterSpacing: "-0.02em", color: "var(--color-ink)" }}>
              {window.formatPriceWon(totalPaid)}
            </div>
          </div>
          <div style={{ fontSize: 11.5, color: "var(--color-mute)" }}>
            완료 {counts.PAID}건 · 실패 {counts.FAILED}건
          </div>
        </div>

        <PillTabs
          value={filter}
          onChange={(v) => { setFilter(v); setTweak("filter", v); }}
          options={FILTERS.map(f => ({ ...f, count: counts[f.value] }))}
        />

        {visible.length === 0 ? (
          <EmptyState
            title="결제 내역이 없어요"
            desc="경매를 통해 거래해 보세요."
          />
        ) : visible.map((p) => {
          const isIncoming = p.seller === "내가 판매";
          return (
            <ListRow
              key={p.paymentId}
              thumb={window.sharedThumbSvg(p.thumb)}
              badges={<>
                <span className="pill-role">{isIncoming ? "받은 결제" : METHOD_LABEL[p.method] || p.method}</span>
                <StatusPill status={p.status} />
              </>}
              title={p.title}
              sub={<>
                <span>{p.paymentId}</span>
                <span className="list-row__sub-dot" />
                <span>{window.formatDate(p.paidAt)}</span>
                {p.failReason && (<>
                  <span className="list-row__sub-dot" />
                  <span style={{ color: "var(--color-negative-darkest)" }}>{p.failReason}</span>
                </>)}
              </>}
              right={<>
                <div className="list-row__price" style={{ color: isIncoming ? "var(--color-positive-deep)" : "var(--color-ink)" }}>
                  {isIncoming ? "+" : ""}{window.formatPriceWon(p.amount)}
                </div>
                <div style={{ fontSize: 11, color: "var(--color-mute)" }}>
                  {isIncoming ? "+ 정산 완료" : "→ " + (p.seller)}
                </div>
              </>}
              dim={p.status !== "PAID"}
            />
          );
        })}
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="필터">
          <TweakRadio label="filter" value={filter}
            options={FILTERS.map(f => ({value:f.value,label:f.label}))}
            onChange={(v) => { setFilter(v); setTweak("filter", v); }} />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
