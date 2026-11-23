/* flows-data.jsx — Mock data for S12~S18 flow screens.
   Exposes window.{APPLICANTS, BIDS_FULL, getDonationPost, getAuctionPost,
                    avatarColor, postThumbSvg}
*/

(function () {
  const now = Date.now();
  const HOUR = 3600 * 1000;
  const MIN = 60 * 1000;
  const DAY = 24 * HOUR;

  /* ---------- Donation post (referenced by S12~S14) ---------- */
  function getDonationPost() {
    return {
      postId: 102,
      tradeType: "DONATION",
      title: "유아용 영어책 30권 세트 통째로 드려요",
      category: "도서·음반",
      regionShort: "송파구",
      applicationCount: 12,
      maxApplicants: 0,
      thumb: { palette: ["#d8b89a", "#f5ece0"], variant: 1 },
      seller: { nickname: "도서맘", regionShort: "송파구", temperature: 41.2 },
      receiveMethod: "DIRECT", // DIRECT | DELIVERY | BOTH
      createdAt: new Date(now - 5 * HOUR).toISOString(),
    };
  }

  /* ---------- Auction post (S15~S18) ---------- */
  function getAuctionPost() {
    return {
      postId: 201,
      tradeType: "AUCTION",
      title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요. 사용감 적음.",
      category: "가전·디지털",
      regionShort: "강남구",
      thumb: { palette: ["#a8d4e8", "#e9f3f8"], variant: 0 },
      seller: { nickname: "민지네집", regionShort: "강남구", temperature: 36.8 },
      startPrice: 150000,
      currentPrice: 285000,
      buyNowPrice: 450000,
      minIncrement: 5000,
      bidCount: 23,
      viewCount: 1240,
      watcherCount: 87,
      auctionEndAt: new Date(now + 2 * HOUR + 14 * MIN).toISOString(),
      createdAt: new Date(now - 6 * HOUR).toISOString(),
    };
  }

  /* ---------- Applicants for the donation (S13) ---------- */
  const APPLICANTS = [
    {
      id: 1,
      nickname: "한솔이맘",
      regionShort: "송파구",
      temperature: 42.8,
      tradeCount: 24,
      appliedAt: new Date(now - 12 * MIN).toISOString(),
      message: "안녕하세요. 두 살 아이 키우고 있어요. 영어책 종류별로 천천히 읽혀주려 합니다. 직거래 가능해서 잠실역으로 갈 수 있어요 :)",
      status: "PENDING",
    },
    {
      id: 2,
      nickname: "지윤맘1",
      regionShort: "강동구",
      temperature: 39.5,
      tradeCount: 9,
      appliedAt: new Date(now - 1 * HOUR).toISOString(),
      message: "둘째가 곧 영어 시작할 시기여서요. 형편이 빠듯해서 책 사는 게 부담이었는데 너무 감사합니다. 약속 주신 시간에 맞춰 갈게요.",
      status: "PENDING",
    },
    {
      id: 3,
      nickname: "민이아빠",
      regionShort: "송파구",
      temperature: 36.5,
      tradeCount: 1,
      appliedAt: new Date(now - 2 * HOUR).toISOString(),
      message: "퇴근 후 가능합니다.",
      status: "PENDING",
    },
    {
      id: 4,
      nickname: "도서모임지영",
      regionShort: "광진구",
      temperature: 45.6,
      tradeCount: 31,
      appliedAt: new Date(now - 3 * HOUR).toISOString(),
      message: "동네 도서 모임을 운영하고 있어요. 모임에서 함께 돌려 읽고 싶어 신청합니다. 직거래 가능하고, 보답으로 차 한 잔 사드리고 싶어요!",
      status: "PENDING",
    },
    {
      id: 5,
      nickname: "수아맘",
      regionShort: "송파구",
      temperature: 37.2,
      tradeCount: 4,
      appliedAt: new Date(now - 4 * HOUR).toISOString(),
      message: "와아 너무 좋은 책들이네요. 첫째 다섯 살 아이가 영어 책 좋아해요. 잘 읽혀줄게요.",
      status: "PENDING",
    },
    {
      id: 6,
      nickname: "박재현",
      regionShort: "성남시",
      temperature: 36.5,
      tradeCount: 0,
      appliedAt: new Date(now - 5 * HOUR).toISOString(),
      message: "주말에 차로 가지러 갈 수 있습니다.",
      status: "PENDING",
    },
  ];

  /* ---------- Full bid history (S15 feed + S18) ---------- */
  /* 23 bids across the past 6 hours. Most recent first.
     Includes price evolution, mine-flag, and minor delta. */
  const BIDS_FULL = (function () {
    const arr = [];
    let p = 150000;
    const points = [
      150000, 155000, 160000, 170000, 180000, 185000,
      190000, 200000, 205000, 215000, 220000, 225000,
      230000, 235000, 240000, 245000, 250000, 260000,
      265000, 270000, 275000, 280000, 285000
    ];
    const names = [
      "k****a", "m****o", "s****1", "p****k", "j****8",
      "you", "h****b", "n****c", "k****a", "j****8",
      "you", "y****t", "m****o", "s****1", "h****b",
      "p****k", "y****t", "k****a", "m****o", "s****1",
      "j****8", "k****a", "k****a"
    ];
    for (let i = points.length - 1; i >= 0; i--) {
      const idx = points.length - 1 - i;
      arr.push({
        rank: i + 1, // bottom rank 1 (oldest = highest rank num? actually higher rank = better)
        price: points[i],
        name: names[i],
        isMine: names[i] === "you",
        time: new Date(now - (idx * 14 * MIN) - 5 * MIN).toISOString(),
        delta: i === 0 ? 0 : points[i] - points[i - 1],
      });
    }
    // Now order properly: rank should be 1 = highest price (top).
    arr.sort((a, b) => b.price - a.price);
    arr.forEach((b, i) => { b.rank = i + 1; });
    return arr;
  })();

  /* ---------- Helpers ---------- */
  const AVATAR_PALETTE = [
    "#d8b89a", "#a8d4e8", "#a8d4a8", "#e8b896",
    "#c9c9cf", "#e8a8a8", "#f4d99c",
  ];
  function avatarColor(seed) {
    const s = typeof seed === "string"
      ? seed.split("").reduce((a, c) => a + c.charCodeAt(0), 0)
      : (seed || 0);
    return AVATAR_PALETTE[s % AVATAR_PALETTE.length];
  }

  function postThumbSvg(thumb) {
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

  Object.assign(window, {
    APPLICANTS, BIDS_FULL,
    getDonationPost, getAuctionPost,
    avatarColor, postThumbSvg,
  });
})();
