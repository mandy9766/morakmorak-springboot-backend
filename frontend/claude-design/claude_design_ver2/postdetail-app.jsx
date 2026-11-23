/* postdetail-app.jsx — S05 Post Detail composition.
   Uses window components from postdetail-components.jsx + postdetail-data.jsx.
*/

const { useState, useMemo, useCallback, useEffect } = React;

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);

  // Compose post object from defaults + tweak overrides
  const post = useMemo(() => {
    const base = window.getPostDetail(tweaks.tradeType);
    return { ...base, status: tweaks.status };
  }, [tweaks.tradeType, tweaks.status]);

  const [favorite, setFavorite] = useState(false);
  const [moreOpen, setMoreOpen] = useState(false);
  const [toast, setToast] = useState(null);

  // Show a transient toast helper
  const showToast = useCallback((msg) => {
    setToast(msg);
    setTimeout(() => setToast(null), 2200);
  }, []);

  const onBack = () => { window.location.href = "Main.html"; };
  const onHome = () => { window.location.href = "Main.html"; };
  const onShare = () => showToast("링크를 클립보드에 복사했어요");
  const onMore = () => setMoreOpen(true);

  const onToggleFavorite = () => {
    if (!tweaks.loggedIn) { showToast("찜하려면 로그인이 필요해요"); return; }
    setFavorite((f) => !f);
  };

  const onPrimary = () => {
    if (!tweaks.loggedIn) { showToast("로그인이 필요한 기능이에요"); return; }
    if (tweaks.perspective === "owner") {
      showToast(post.tradeType === "AUCTION" ? "낙찰자 선택 화면으로 이동" : "신청자 선택 화면으로 이동");
    } else if (post.tradeType === "AUCTION") {
      showToast(`입찰 모달 열기 (현재가 ${window.formatPriceWon(post.currentPrice)})`);
    } else {
      showToast("나눔 신청 모달 열기");
    }
  };
  const onSecondary = () => {
    if (tweaks.perspective === "owner") {
      showToast("게시글 수정 화면으로 이동");
    } else if (post.tradeType === "AUCTION") {
      showToast("즉시구매 확인 모달 열기");
    }
  };
  const onChat = () => showToast("채팅방 목록으로 이동");
  const onSeeApplicants = () => showToast("신청자 대기열 화면으로 이동");
  const onSeeAllBids = () => showToast("전체 입찰 내역 화면으로 이동");
  const onMoreAction = (id) => {
    const map = {
      "edit": "게시글 수정 화면으로 이동",
      "sold-out": "거래완료 처리됨 (프로토타입)",
      "delete": "삭제 확인 다이얼로그 (프로토타입)",
      "report": "신고 작성 모달 열기",
      "hide": "이 게시글을 숨겼어요",
      "copy-link": "링크를 복사했어요",
    };
    showToast(map[id] || "...");
  };

  const isAuction = post.tradeType === "AUCTION";

  return (
    <>
      <div className="shell">
        <TopBar
          title={post.title}
          transparent={true}
          onBack={onBack}
          onShare={onShare}
          onMore={onMore}
          onHome={onHome}
        />

        <Gallery images={post.images} status={post.status} />

        <SellerCard seller={post.seller} />

        {isAuction && <AuctionPriceCard post={post} />}
        {!isAuction && post.status === "OPEN" && (
          <DonationStrip post={post} onSeeApplicants={onSeeApplicants} />
        )}

        <DetailBody post={post} />

        {isAuction && <BidList bidders={window.BIDDERS} onSeeAll={onSeeAllBids} />}

        <ActionBar
          post={post}
          perspective={tweaks.perspective}
          isFavorite={favorite}
          onToggleFavorite={onToggleFavorite}
          onPrimary={onPrimary}
          onSecondary={onSecondary}
          onChat={onChat}
        />
      </div>

      {moreOpen && (
        <MoreSheet
          perspective={tweaks.perspective}
          onClose={() => setMoreOpen(false)}
          onAction={onMoreAction}
        />
      )}

      {toast && <Toast msg={toast} />}

      <DetailTweaks tweaks={tweaks} setTweak={setTweak} />
    </>
  );
}

function Toast({ msg }) {
  return (
    <div style={{
      position: "fixed", bottom: 96, left: "50%", transform: "translateX(-50%)",
      background: "rgba(26,18,11,0.92)", color: "#fff", padding: "10px 16px",
      borderRadius: 12, fontSize: 13.5, fontWeight: 500, zIndex: 90,
      maxWidth: 360, textAlign: "center",
      animation: "fadeIn 180ms ease-out",
    }}>
      {msg}
    </div>
  );
}

function DetailTweaks({ tweaks, setTweak }) {
  return (
    <TweaksPanel title="Tweaks">
      <TweakSection label="게시글 종류">
        <TweakRadio
          label="거래 방식"
          value={tweaks.tradeType}
          options={[
            { value: "DONATION", label: "나눔" },
            { value: "AUCTION", label: "경매" },
          ]}
          onChange={(v) => setTweak("tradeType", v)}
        />
        <TweakSelect
          label="상태"
          value={tweaks.status}
          options={[
            { value: "OPEN", label: "거래가능" },
            { value: "RESERVED", label: "예약중" },
            { value: "IN_TRADE", label: "거래중" },
            { value: "COMPLETED", label: "거래완료" },
            { value: "SOLD", label: "낙찰완료" },
            { value: "CANCELED", label: "취소됨" },
          ]}
          onChange={(v) => setTweak("status", v)}
        />
      </TweakSection>

      <TweakSection label="시점">
        <TweakRadio
          label="누구의 시점"
          value={tweaks.perspective}
          options={[
            { value: "buyer", label: "구매자/방문자" },
            { value: "owner", label: "글쓴이" },
          ]}
          onChange={(v) => setTweak("perspective", v)}
        />
        <TweakToggle
          label="로그인 상태"
          value={tweaks.loggedIn}
          onChange={(v) => setTweak("loggedIn", v)}
        />
        <div style={{ fontSize: 12, color: "var(--color-mute)", lineHeight: 1.5, marginTop: 4 }}>
          경매 카드의 카운트다운은 매초 갱신되고, 1시간 미만이면 빨간색으로 강조됩니다.
          글쓴이 시점이면 하단 액션바가 [수정 · 채팅 N · 낙찰/신청자 선택]으로 바뀝니다.
        </div>
      </TweakSection>
    </TweaksPanel>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
