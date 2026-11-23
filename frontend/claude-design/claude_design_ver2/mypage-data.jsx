/* mypage-data.jsx — Mock data for S27~S38 (My Page family + Trade Complete).
   Exposes window.{ ME, MY_POSTS, MY_FAVORITES, MY_TRADES, MY_BIDS,
                    MY_PAYMENTS, RECEIVED_THANKS, TEMP_HISTORY,
                    MENU_ITEMS, formatPriceWon, formatRel, formatDate,
                    fmtTime, sharedThumbSvg }
*/

(function () {
  const now = Date.now();
  const MIN = 60 * 1000;
  const HOUR = 60 * MIN;
  const DAY = 24 * HOUR;

  /* ---------- ME ---------- */
  const ME = {
    memberId: 7,
    nickname: "유저1",
    email: "user1@example.com",
    regionShort: "송파구",
    region: "송파구",
    temperature: 38.4, // 거래 거듭하며 살짝 올라간 상태
    joinedAt: new Date(now - 124 * DAY).toISOString(),
    tradeCount: 11, // 완료한 거래 수
    bidCount: 7,    // 참여한 경매 수
    favoriteCount: 14,
    avatar: { palette: ["#e8b896", "#f6e9dc"], initial: "유" },
    status: "ACTIVE",
  };

  /* ---------- Thumbnail palettes for variety ---------- */
  const PALETTES = [
    ["#d8b89a", "#f5ece0"],
    ["#a8d4e8", "#e9f3f8"],
    ["#a8d4a8", "#e7f0db"],
    ["#e8b896", "#f6e9dc"],
    ["#c9c9cf", "#ededf0"],
    ["#f4d99c", "#fbeed1"],
  ];
  function thumbFor(seed, variant) {
    return { palette: PALETTES[seed % PALETTES.length], variant: variant ?? (seed % 3) };
  }

  function sharedThumbSvg(thumb) {
    const [c1, c2] = thumb.palette || ["#c9c9cf", "#ededf0"];
    const v = thumb.variant || 0;
    if (v === 0) return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <circle cx="35" cy="40" r="22" fill={c1} />
        <circle cx="70" cy="64" r="14" fill={c1} opacity="0.6" />
      </svg>
    );
    if (v === 1) return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <rect x="10" y="20" width="80" height="14" rx="4" fill={c1} />
        <rect x="10" y="42" width="60" height="14" rx="4" fill={c1} opacity="0.7" />
        <rect x="10" y="64" width="40" height="14" rx="4" fill={c1} opacity="0.5" />
      </svg>
    );
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <path d="M50 14 L86 86 L14 86 Z" fill={c1} />
        <circle cx="50" cy="64" r="10" fill={c2} />
      </svg>
    );
  }

  /* ---------- 내 게시글 (S32) ---------- */
  const MY_POSTS = [
    {
      postId: 501, title: "키즈카페 가던 유모차 (절제하게 사용)", tradeType: "AUCTION",
      thumb: thumbFor(0, 0), region: "송파구", status: "OPEN",
      currentPrice: 85000, buyNowPrice: 130000, bidCount: 6, viewCount: 142, favoriteCount: 12,
      createdAt: new Date(now - 6 * HOUR).toISOString(),
      auctionEndAt: new Date(now + 1 * DAY + 4 * HOUR).toISOString(),
    },
    {
      postId: 502, title: "둘째까지 다 입은 아동복 12벌 한 번에 가져가실 분", tradeType: "DONATION",
      thumb: thumbFor(1, 1), region: "송파구", status: "RESERVED",
      applicationCount: 8, viewCount: 234, favoriteCount: 22,
      createdAt: new Date(now - 1 * DAY).toISOString(),
    },
    {
      postId: 503, title: "캠핑 의자 2개 — 사용감 있지만 튼튼해요", tradeType: "AUCTION",
      thumb: thumbFor(2, 2), region: "송파구", status: "COMPLETED",
      currentPrice: 28000, bidCount: 4, viewCount: 89, favoriteCount: 5,
      createdAt: new Date(now - 5 * DAY).toISOString(),
    },
    {
      postId: 504, title: "전기 주전자 — 가전 정리하면서 드려요", tradeType: "DONATION",
      thumb: thumbFor(3, 0), region: "송파구", status: "COMPLETED",
      applicationCount: 14, viewCount: 312, favoriteCount: 31,
      createdAt: new Date(now - 9 * DAY).toISOString(),
    },
    {
      postId: 505, title: "안 쓰는 노트북 가방 — 깨끗합니다", tradeType: "DONATION",
      thumb: thumbFor(4, 1), region: "송파구", status: "CANCELED",
      applicationCount: 3, viewCount: 47, favoriteCount: 2,
      createdAt: new Date(now - 18 * DAY).toISOString(),
    },
    {
      postId: 506, title: "헌책 한 박스 — 직접 보고 골라가세요", tradeType: "DONATION",
      thumb: thumbFor(5, 2), region: "송파구", status: "COMPLETED",
      applicationCount: 21, viewCount: 540, favoriteCount: 43,
      createdAt: new Date(now - 26 * DAY).toISOString(),
    },
  ];

  /* ---------- 내 찜 목록 (S33) ---------- */
  const MY_FAVORITES = [
    {
      postId: 1001, title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요", tradeType: "AUCTION",
      thumb: thumbFor(1, 0), region: "강남구", status: "OPEN",
      currentPrice: 285000, buyNowPrice: 450000, bidCount: 23, viewCount: 1240, favoriteCount: 87,
      auctionEndAt: new Date(now + 2 * HOUR + 14 * MIN).toISOString(),
      createdAt: new Date(now - 6 * HOUR).toISOString(),
    },
    {
      postId: 1002, title: "유아용 영어책 30권 세트", tradeType: "DONATION",
      thumb: thumbFor(0, 1), region: "송파구", status: "OPEN",
      applicationCount: 12, viewCount: 380, favoriteCount: 28,
      createdAt: new Date(now - 5 * HOUR).toISOString(),
    },
    {
      postId: 1003, title: "맥북 에어 M1 13인치 (스페이스그레이)", tradeType: "AUCTION",
      thumb: thumbFor(3, 1), region: "마포구", status: "OPEN",
      currentPrice: 720000, buyNowPrice: 900000, bidCount: 14, viewCount: 920, favoriteCount: 64,
      auctionEndAt: new Date(now + 18 * HOUR).toISOString(),
      createdAt: new Date(now - 12 * HOUR).toISOString(),
    },
    {
      postId: 1004, title: "원목 식탁 4인용 — 분당 직접 가지러 오실 분", tradeType: "DONATION",
      thumb: thumbFor(4, 2), region: "성남시", status: "RESERVED",
      applicationCount: 9, viewCount: 220, favoriteCount: 15,
      createdAt: new Date(now - 2 * DAY).toISOString(),
    },
    {
      postId: 1005, title: "캐논 EOS 80D 바디 + 번들 렌즈", tradeType: "AUCTION",
      thumb: thumbFor(2, 0), region: "서초구", status: "COMPLETED",
      currentPrice: 480000, bidCount: 12, viewCount: 410, favoriteCount: 22,
      createdAt: new Date(now - 4 * DAY).toISOString(),
    },
  ];

  /* ---------- 내 거래내역 (S34) — 나눔/경매 모두 ---------- */
  const MY_TRADES = [
    {
      tradeId: 9001, tradeType: "AUCTION", role: "buyer",
      counterpart: "민지네집", counterpartRegion: "강남구",
      title: "다이슨 V11 무선청소기", thumb: thumbFor(1, 0),
      finalAmount: 285000, status: "COMPLETED",
      completedAt: new Date(now - 3 * HOUR).toISOString(),
      tempDelta: 0.5,
    },
    {
      tradeId: 9002, tradeType: "DONATION", role: "buyer",
      counterpart: "도서맘", counterpartRegion: "송파구",
      title: "유아용 영어책 30권 세트", thumb: thumbFor(0, 1),
      finalAmount: 0, status: "IN_TRADE",
      completedAt: new Date(now - 8 * HOUR).toISOString(),
      tempDelta: 0,
    },
    {
      tradeId: 9003, tradeType: "AUCTION", role: "seller",
      counterpart: "한솔이맘", counterpartRegion: "송파구",
      title: "캠핑 의자 2개", thumb: thumbFor(2, 2),
      finalAmount: 28000, status: "COMPLETED",
      completedAt: new Date(now - 5 * DAY).toISOString(),
      tempDelta: 0.5,
    },
    {
      tradeId: 9004, tradeType: "DONATION", role: "seller",
      counterpart: "지윤맘1", counterpartRegion: "강동구",
      title: "전기 주전자", thumb: thumbFor(3, 0),
      finalAmount: 0, status: "COMPLETED",
      completedAt: new Date(now - 9 * DAY).toISOString(),
      tempDelta: 0.5,
    },
    {
      tradeId: 9005, tradeType: "AUCTION", role: "buyer",
      counterpart: "수아맘", counterpartRegion: "송파구",
      title: "겨울 패딩 — 사이즈 95", thumb: thumbFor(4, 1),
      finalAmount: 32000, status: "CANCELED",
      completedAt: new Date(now - 14 * DAY).toISOString(),
      tempDelta: 0,
    },
    {
      tradeId: 9006, tradeType: "DONATION", role: "seller",
      counterpart: "도서모임지영", counterpartRegion: "광진구",
      title: "헌책 한 박스", thumb: thumbFor(5, 2),
      finalAmount: 0, status: "COMPLETED",
      completedAt: new Date(now - 26 * DAY).toISOString(),
      tempDelta: 0.5,
    },
    {
      tradeId: 9007, tradeType: "AUCTION", role: "buyer",
      counterpart: "박재현", counterpartRegion: "성남시",
      title: "닌텐도 스위치 OLED", thumb: thumbFor(1, 2),
      finalAmount: 245000, status: "COMPLETED",
      completedAt: new Date(now - 40 * DAY).toISOString(),
      tempDelta: 0.5,
    },
  ];

  /* ---------- 내 입찰내역 (S35) ---------- */
  const MY_BIDS = [
    {
      bidId: 7001, postId: 1001, title: "다이슨 V11 무선청소기", thumb: thumbFor(1, 0),
      myBid: 285000, currentPrice: 285000, status: "WINNING",
      bidCount: 23, region: "강남구",
      auctionEndAt: new Date(now + 2 * HOUR + 14 * MIN).toISOString(),
      lastBidAt: new Date(now - 12 * MIN).toISOString(),
    },
    {
      bidId: 7002, postId: 1003, title: "맥북 에어 M1 13인치", thumb: thumbFor(3, 1),
      myBid: 700000, currentPrice: 720000, status: "OUTBID",
      bidCount: 14, region: "마포구",
      auctionEndAt: new Date(now + 18 * HOUR).toISOString(),
      lastBidAt: new Date(now - 2 * HOUR).toISOString(),
    },
    {
      bidId: 7003, postId: 1009, title: "닌텐도 스위치 OLED", thumb: thumbFor(1, 2),
      myBid: 245000, currentPrice: 245000, status: "WON",
      bidCount: 9, region: "성남시",
      auctionEndAt: new Date(now - 40 * DAY).toISOString(),
      lastBidAt: new Date(now - 40 * DAY - 1 * HOUR).toISOString(),
    },
    {
      bidId: 7004, postId: 1010, title: "캠핑 텐트 4인용", thumb: thumbFor(2, 1),
      myBid: 95000, currentPrice: 120000, status: "LOST",
      bidCount: 11, region: "강북구",
      auctionEndAt: new Date(now - 7 * DAY).toISOString(),
      lastBidAt: new Date(now - 7 * DAY - 2 * HOUR).toISOString(),
    },
    {
      bidId: 7005, postId: 1011, title: "에어팟 프로 2세대 — 박스 있음", thumb: thumbFor(5, 0),
      myBid: 165000, currentPrice: 165000, status: "WINNING",
      bidCount: 5, region: "용산구",
      auctionEndAt: new Date(now + 6 * HOUR).toISOString(),
      lastBidAt: new Date(now - 45 * MIN).toISOString(),
    },
    {
      bidId: 7006, postId: 1012, title: "오디오 인터페이스 Scarlett 2i2", thumb: thumbFor(0, 0),
      myBid: 110000, currentPrice: 145000, status: "LOST",
      bidCount: 17, region: "마포구",
      auctionEndAt: new Date(now - 18 * DAY).toISOString(),
      lastBidAt: new Date(now - 18 * DAY - 5 * HOUR).toISOString(),
    },
  ];

  /* ---------- 내 결제내역 (S36) ---------- */
  const MY_PAYMENTS = [
    {
      paymentId: "PAY20260520-001", tradeId: 9001,
      title: "다이슨 V11 무선청소기", thumb: thumbFor(1, 0),
      seller: "민지네집",
      amount: 285000, method: "CARD",
      status: "PAID", paidAt: new Date(now - 3 * HOUR).toISOString(),
    },
    {
      paymentId: "PAY20260518-014", tradeId: 9003,
      title: "캠핑 의자 2개", thumb: thumbFor(2, 2),
      seller: "내가 판매", // 내가 받은 결제
      amount: 28000, method: "BANK",
      status: "PAID", paidAt: new Date(now - 5 * DAY).toISOString(),
    },
    {
      paymentId: "PAY20260516-022", tradeId: 9008,
      title: "여행 캐리어 26인치", thumb: thumbFor(4, 0),
      seller: "여행왕민지",
      amount: 45000, method: "EASY",
      status: "FAILED", paidAt: new Date(now - 6 * DAY).toISOString(),
      failReason: "카드 한도 초과",
    },
    {
      paymentId: "PAY20260506-009", tradeId: 9005,
      title: "겨울 패딩 — 사이즈 95", thumb: thumbFor(4, 1),
      seller: "수아맘",
      amount: 32000, method: "CARD",
      status: "CANCELED", paidAt: new Date(now - 14 * DAY).toISOString(),
    },
    {
      paymentId: "PAY20260411-031", tradeId: 9007,
      title: "닌텐도 스위치 OLED", thumb: thumbFor(1, 2),
      seller: "박재현",
      amount: 245000, method: "CARD",
      status: "PAID", paidAt: new Date(now - 40 * DAY).toISOString(),
    },
  ];

  /* ---------- 받은 감사 메시지 (S37) ---------- */
  const RECEIVED_THANKS = [
    {
      id: 1, from: "민지네집", fromRegion: "강남구", fromTemp: 36.8,
      tradeTitle: "다이슨 V11 무선청소기", tradeType: "AUCTION",
      message: "결제도 빠르게 해주시고 매너도 너무 좋으셨어요. 다음에 또 만나면 좋겠어요!",
      sentAt: new Date(now - 2 * HOUR).toISOString(),
    },
    {
      id: 2, from: "도서맘", fromRegion: "송파구", fromTemp: 41.2,
      tradeTitle: "유아용 영어책 30권 세트", tradeType: "DONATION",
      message: "정성스럽게 책 골라주신 거 너무 감사해요. 아이가 매일 들고다녀요 :)",
      sentAt: new Date(now - 8 * HOUR).toISOString(),
    },
    {
      id: 3, from: "지윤맘1", fromRegion: "강동구", fromTemp: 39.5,
      tradeTitle: "전기 주전자", tradeType: "DONATION",
      message: "잘 쓰고 있어요. 감사합니다.",
      sentAt: new Date(now - 9 * DAY).toISOString(),
    },
    {
      id: 4, from: "한솔이맘", fromRegion: "송파구", fromTemp: 42.8,
      tradeTitle: "캠핑 의자 2개", tradeType: "AUCTION",
      message: "흙 묻은 거 깨끗하게 닦아주셨더라구요. 약속 시간도 정확하셔서 너무 좋았어요.",
      sentAt: new Date(now - 5 * DAY).toISOString(),
    },
    {
      id: 5, from: "박재현", fromRegion: "성남시", fromTemp: 36.5,
      tradeTitle: "닌텐도 스위치 OLED", tradeType: "AUCTION",
      message: "케이스랑 충전기까지 챙겨주셔서 감동이었습니다. 매너 온도 +0.5도 드려요 :)",
      sentAt: new Date(now - 40 * DAY).toISOString(),
    },
  ];

  /* ---------- 온도 변화 이력 (S38) — 가입 36.5 → 현재 38.4 ---------- */
  const TEMP_HISTORY = [
    {
      id: 1, type: "TRADE_COMPLETE", delta: 0.5, after: 38.4,
      title: "다이슨 V11 무선청소기 거래 완료",
      counterpart: "민지네집", at: new Date(now - 3 * HOUR).toISOString(),
    },
    {
      id: 2, type: "TRADE_COMPLETE", delta: 0.5, after: 37.9,
      title: "캠핑 의자 2개 거래 완료",
      counterpart: "한솔이맘", at: new Date(now - 5 * DAY).toISOString(),
    },
    {
      id: 3, type: "TRADE_COMPLETE", delta: 0.5, after: 37.4,
      title: "전기 주전자 나눔 완료",
      counterpart: "지윤맘1", at: new Date(now - 9 * DAY).toISOString(),
    },
    {
      id: 4, type: "TRADE_CANCEL", delta: -0.2, after: 36.9,
      title: "겨울 패딩 거래 취소",
      counterpart: "수아맘", at: new Date(now - 14 * DAY).toISOString(),
    },
    {
      id: 5, type: "TRADE_COMPLETE", delta: 0.5, after: 37.1,
      title: "헌책 한 박스 나눔 완료",
      counterpart: "도서모임지영", at: new Date(now - 26 * DAY).toISOString(),
    },
    {
      id: 6, type: "TRADE_COMPLETE", delta: 0.5, after: 36.6,
      title: "닌텐도 스위치 OLED 거래 완료",
      counterpart: "박재현", at: new Date(now - 40 * DAY).toISOString(),
    },
    {
      id: 7, type: "INITIAL", delta: 36.5, after: 36.5,
      title: "가입 시작 온도",
      counterpart: "—", at: new Date(now - 124 * DAY).toISOString(),
    },
  ];

  /* ---------- 마이페이지 메뉴 (S29) ---------- */
  const MENU_ITEMS = [
    {
      group: "내 활동",
      items: [
        { id: "MyPosts.html",  label: "내 게시글",      count: MY_POSTS.length },
        { id: "MyFavorites.html", label: "내 찜 목록",  count: MY_FAVORITES.length },
        { id: "MyTrades.html", label: "내 거래 내역",   count: MY_TRADES.filter(t => t.status === "COMPLETED").length },
        { id: "MyBids.html",   label: "내 입찰 내역",   count: MY_BIDS.length },
      ],
    },
    {
      group: "결제와 후기",
      items: [
        { id: "MyPayments.html",   label: "결제 내역",       count: MY_PAYMENTS.length },
        { id: "ReceivedThanks.html", label: "받은 감사 메시지", count: RECEIVED_THANKS.length, badge: "new" },
        { id: "TemperatureHistory.html", label: "온도 변화 이력", count: TEMP_HISTORY.length },
      ],
    },
    {
      group: "계정",
      items: [
        { id: "EditProfile.html", label: "내 정보 수정" },
        { id: "Withdraw.html",    label: "회원 탈퇴",     danger: true },
      ],
    },
  ];

  /* ---------- Helpers ---------- */
  function formatPriceWon(n) {
    if (n == null) return "";
    return n.toLocaleString("ko-KR") + "원";
  }
  function formatRel(iso) {
    const t = typeof iso === "string" ? new Date(iso).getTime() : iso;
    const diff = Date.now() - t;
    if (diff < MIN) return "방금 전";
    if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
    if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 전`;
    if (diff < 7 * DAY) return `${Math.floor(diff / DAY)}일 전`;
    return new Date(iso).toLocaleDateString("ko-KR", { month: "numeric", day: "numeric" });
  }
  function formatDate(iso) {
    const d = new Date(iso);
    return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, "0")}.${String(d.getDate()).padStart(2, "0")}`;
  }
  function fmtTime(iso) {
    const d = new Date(iso);
    const h = d.getHours();
    const m = String(d.getMinutes()).padStart(2, "0");
    const ampm = h < 12 ? "오전" : "오후";
    const hh = h % 12 || 12;
    return `${ampm} ${hh}:${m}`;
  }

  Object.assign(window, {
    ME, MY_POSTS, MY_FAVORITES, MY_TRADES, MY_BIDS,
    MY_PAYMENTS, RECEIVED_THANKS, TEMP_HISTORY, MENU_ITEMS,
    formatPriceWon, formatRel, formatDate, fmtTime,
    sharedThumbSvg,
  });
})();
