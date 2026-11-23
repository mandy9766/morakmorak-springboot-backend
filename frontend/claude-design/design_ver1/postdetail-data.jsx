/* postdetail-data.jsx — Mock post detail data + helpers.
   Exposes window.{POST_DETAILS, BIDDERS, getPostDetail, formatPriceWon, formatAbsTime, formatCountdownLong, thumbBigSvg}
*/

(function () {
  const now = Date.now();
  const HOUR = 3600 * 1000;
  const DAY = 24 * HOUR;
  const MIN = 60 * 1000;

  /* Two main detail posts: one donation, one auction.
     Selected by tweak. Each has full body, gallery, seller. */
  const POST_DETAILS = {
    /* ---- 나눔 ---- */
    "DONATION": {
      postId: 102,
      tradeType: "DONATION",
      status: "OPEN",
      title: "유아용 영어책 30권 세트 통째로 드려요",
      category: "도서·음반",
      region: "송파구 잠실동",
      regionShort: "송파구",
      images: [
        { palette: ["#d8b89a", "#f8eeda"], variant: 1 },
        { palette: ["#e8b896", "#f8eeda"], variant: 0 },
        { palette: ["#a8d4a8", "#e7f0db"], variant: 2 },
      ],
      description:
        "아이가 다 커서 더 이상 보지 않는 영어 그림책 30권을 나눔합니다.\n\n" +
        "• 옥스포드 리딩 트리 1~10단계 일부 포함\n" +
        "• 칼데콧 수상작 몇 권 포함\n" +
        "• 표지에 약간의 사용감은 있지만 내지는 깨끗합니다\n\n" +
        "필요하신 분께 한꺼번에 드리고 싶어요. 직거래만 가능하고, 잠실역 근처에서 평일 저녁에 만나면 좋습니다. 양육에 도움이 되시면 좋겠어요 :)",
      createdAt: new Date(now - 5 * HOUR).toISOString(),
      viewCount: 488,
      favoriteCount: 41,
      applicationCount: 12,
      seller: {
        nickname: "도서맘",
        regionShort: "송파구",
        avatarSeed: 3,
        temperature: 41.2,
        tradeCount: 18,
      },
    },

    /* ---- 경매 ---- */
    "AUCTION": {
      postId: 201,
      tradeType: "AUCTION",
      status: "OPEN",
      title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요. 사용감 적음.",
      category: "가전·디지털",
      region: "강남구 역삼동",
      regionShort: "강남구",
      images: [
        { palette: ["#a8d4e8", "#e9f3f8"], variant: 0 },
        { palette: ["#a8d4e8", "#e9f3f8"], variant: 1 },
        { palette: ["#d8b89a", "#f8eeda"], variant: 2 },
        { palette: ["#e8b896", "#f8eeda"], variant: 0 },
      ],
      description:
        "1년 정도 사용한 다이슨 V11 무선청소기입니다.\n\n" +
        "구성품:\n" +
        "• 본체, 배터리, 충전기\n" +
        "• 헤드 4종 (메인, 침구, 콤비, 미니)\n" +
        "• 보관 거치대\n" +
        "• 원래 박스, 사용설명서\n\n" +
        "직접 사용해 보고 큰 문제는 없습니다. 배터리도 아직 정상적으로 30분 정도 가요. 깔끔하게 청소해서 보내드릴게요.\n\n" +
        "최저 입찰가에서 시작하고, 즉시구매로 마감 가능합니다. 직거래는 강남역 1번 출구 근처 가능합니다.",
      createdAt: new Date(now - 6 * HOUR).toISOString(),
      viewCount: 1240,
      favoriteCount: 87,
      bidCount: 23,
      startPrice: 150000,
      currentPrice: 285000,
      buyNowPrice: 450000,
      minBidIncrement: 5000,
      auctionEndAt: new Date(now + 2 * HOUR + 14 * MIN).toISOString(),
      seller: {
        nickname: "민지네집",
        regionShort: "강남구",
        avatarSeed: 1,
        temperature: 36.8,
        tradeCount: 4,
      },
    },
  };

  /* Top 5 bidders for the auction */
  const BIDDERS = [
    { rank: 1, name: "k****a", price: 285000, time: new Date(now - 18 * MIN).toISOString() },
    { rank: 2, name: "m****o", price: 280000, time: new Date(now - 32 * MIN).toISOString() },
    { rank: 3, name: "s****1", price: 270000, time: new Date(now - 1 * HOUR).toISOString() },
    { rank: 4, name: "p****k", price: 260000, time: new Date(now - 2 * HOUR).toISOString() },
    { rank: 5, name: "j****8", price: 250000, time: new Date(now - 3 * HOUR).toISOString() },
  ];

  function getPostDetail(tradeType) {
    return POST_DETAILS[tradeType] || POST_DETAILS["DONATION"];
  }

  function formatPriceWon(n) {
    if (n == null) return "";
    return n.toLocaleString("ko-KR") + "원";
  }

  function pad2(n) { return n < 10 ? "0" + n : "" + n; }

  function formatAbsTime(iso) {
    const d = new Date(iso);
    const yy = d.getFullYear();
    const mm = pad2(d.getMonth() + 1);
    const dd = pad2(d.getDate());
    const hh = pad2(d.getHours());
    const mi = pad2(d.getMinutes());
    return `${yy}.${mm}.${dd} ${hh}:${mi}`;
  }

  function formatCountdownLong(targetISO, nowTs) {
    const ts = nowTs || Date.now();
    const diff = new Date(targetISO).getTime() - ts;
    if (diff <= 0) return { text: "경매 종료", urgent: false, ended: true, full: "경매 종료" };
    const d = Math.floor(diff / DAY);
    const h = Math.floor((diff % DAY) / HOUR);
    const m = Math.floor((diff % HOUR) / MIN);
    const s = Math.floor((diff % MIN) / 1000);
    let text, full;
    if (d > 0) {
      text = `${d}일 ${pad2(h)}:${pad2(m)}:${pad2(s)}`;
      full = `${d}일 ${h}시간 ${m}분 남음`;
    } else if (h > 0) {
      text = `${pad2(h)}:${pad2(m)}:${pad2(s)}`;
      full = `${h}시간 ${m}분 남음`;
    } else {
      text = `${pad2(m)}:${pad2(s)}`;
      full = `${m}분 ${s}초 남음`;
    }
    return { text, full, urgent: diff < HOUR, ended: false };
  }

  function thumbBigSvg(palette, variant, key) {
    const [c1, c2] = palette;
    const k = key || 0;
    if (variant === 0) {
      return (
        <svg key={k} viewBox="0 0 400 400" preserveAspectRatio="xMidYMid slice">
          <rect width="400" height="400" fill={c2} />
          <circle cx="130" cy="150" r="90" fill={c1} />
          <circle cx="280" cy="260" r="56" fill={c1} opacity="0.6" />
          <circle cx="80" cy="320" r="32" fill={c1} opacity="0.4" />
        </svg>
      );
    } else if (variant === 1) {
      return (
        <svg key={k} viewBox="0 0 400 400" preserveAspectRatio="xMidYMid slice">
          <rect width="400" height="400" fill={c2} />
          <rect x="50" y="80" width="300" height="56" rx="14" fill={c1} />
          <rect x="50" y="160" width="220" height="56" rx="14" fill={c1} opacity="0.7" />
          <rect x="50" y="240" width="160" height="56" rx="14" fill={c1} opacity="0.5" />
        </svg>
      );
    }
    return (
      <svg key={k} viewBox="0 0 400 400" preserveAspectRatio="xMidYMid slice">
        <rect width="400" height="400" fill={c2} />
        <path d="M200 60 L340 340 L60 340 Z" fill={c1} />
        <circle cx="200" cy="260" r="38" fill={c2} />
      </svg>
    );
  }

  function formatRelative(iso, nowTs) {
    const ts = nowTs || Date.now();
    const diff = ts - new Date(iso).getTime();
    if (diff < MIN) return "방금 전";
    if (diff < HOUR) return `${Math.floor(diff / MIN)}분 전`;
    if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 전`;
    if (diff < 7 * DAY) return `${Math.floor(diff / DAY)}일 전`;
    return new Date(iso).toLocaleDateString("ko-KR", { month: "long", day: "numeric" });
  }

  Object.assign(window, {
    POST_DETAILS, BIDDERS, getPostDetail,
    formatPriceWon, formatAbsTime, formatCountdownLong, thumbBigSvg,
    formatRelative,
  });
})();
