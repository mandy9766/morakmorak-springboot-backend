/* main-data.jsx — Mock data + helpers for the Main screen prototype.
   Exposes to window:
     - CATEGORIES, REGIONS
     - DONATION_POSTS, AUCTION_POSTS
     - thumbSvg(category, seed)
     - formatCountdown(targetISO, now)
     - formatPrice(n), formatRelative(iso)
*/

const CATEGORIES = ["전체", "의류", "가전·디지털", "도서·음반", "가구·생활", "유아·아동", "스포츠·취미", "기타"];
const REGIONS = ["전체", "강남구", "서초구", "송파구", "마포구", "용산구", "종로구", "성북구", "동작구"];

const now = Date.now();
const HOUR = 3600 * 1000;
const DAY = 24 * HOUR;

/* ---------- 나눔 posts (8 items) ---------- */
const DONATION_POSTS = [
  {
    postId: 101,
    title: "이사하면서 더 이상 안 입는 겨울 코트 나눔합니다. 깨끗하게 세탁한 상태입니다.",
    tradeType: "DONATION",
    status: "OPEN",
    category: "의류",
    region: "강남구",
    thumbnailUrl: null,
    favoriteCount: 24,
    viewCount: 312,
    applicationCount: 5,
    createdAt: new Date(now - 2 * HOUR).toISOString(),
  },
  {
    postId: 102,
    title: "유아용 영어책 30권 세트 통째로 드려요. 자녀가 다 커서 쓸 일이 없어요.",
    tradeType: "DONATION",
    status: "OPEN",
    category: "도서·음반",
    region: "송파구",
    thumbnailUrl: null,
    favoriteCount: 41,
    viewCount: 488,
    applicationCount: 12,
    createdAt: new Date(now - 5 * HOUR).toISOString(),
  },
  {
    postId: 103,
    title: "신생아 옷 박스째로",
    tradeType: "DONATION",
    status: "RESERVED",
    category: "유아·아동",
    region: "마포구",
    thumbnailUrl: null,
    favoriteCount: 18,
    viewCount: 245,
    applicationCount: 8,
    createdAt: new Date(now - 18 * HOUR).toISOString(),
  },
  {
    postId: 104,
    title: "캠핑 의자 2개 — 한 번 쓰고 안 써요",
    tradeType: "DONATION",
    status: "OPEN",
    category: "스포츠·취미",
    region: "용산구",
    thumbnailUrl: null,
    favoriteCount: 9,
    viewCount: 132,
    applicationCount: 2,
    createdAt: new Date(now - 1 * DAY).toISOString(),
  },
  {
    postId: 105,
    title: "원목 식탁 — 직접 가지고 가실 분",
    tradeType: "DONATION",
    status: "IN_TRADE",
    category: "가구·생활",
    region: "서초구",
    thumbnailUrl: null,
    favoriteCount: 33,
    viewCount: 612,
    applicationCount: 14,
    createdAt: new Date(now - 2 * DAY).toISOString(),
  },
  {
    postId: 106,
    title: "토스터기 멀쩡한데 안 써요",
    tradeType: "DONATION",
    status: "OPEN",
    category: "가전·디지털",
    region: "성북구",
    thumbnailUrl: null,
    favoriteCount: 6,
    viewCount: 88,
    applicationCount: 1,
    createdAt: new Date(now - 3 * HOUR).toISOString(),
  },
  {
    postId: 107,
    title: "초등학생용 책상 + 의자 세트",
    tradeType: "DONATION",
    status: "COMPLETED",
    category: "가구·생활",
    region: "동작구",
    thumbnailUrl: null,
    favoriteCount: 27,
    viewCount: 401,
    applicationCount: 9,
    createdAt: new Date(now - 4 * DAY).toISOString(),
  },
  {
    postId: 108,
    title: "다육이 화분 5개 — 키우다가 너무 많아져서요",
    tradeType: "DONATION",
    status: "OPEN",
    category: "기타",
    region: "종로구",
    thumbnailUrl: null,
    favoriteCount: 52,
    viewCount: 743,
    applicationCount: 21,
    createdAt: new Date(now - 8 * HOUR).toISOString(),
  },
];

/* ---------- 경매 posts (8 items) ---------- */
const AUCTION_POSTS = [
  {
    postId: 201,
    title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요. 사용감 적음.",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "가전·디지털",
    region: "강남구",
    thumbnailUrl: null,
    favoriteCount: 87,
    viewCount: 1240,
    bidCount: 23,
    currentPrice: 285000,
    buyNowPrice: 450000,
    auctionEndAt: new Date(now + 2 * HOUR + 14 * 60 * 1000).toISOString(),
    createdAt: new Date(now - 6 * HOUR).toISOString(),
  },
  {
    postId: 202,
    title: "닌텐도 스위치 OLED + 게임 4종",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "가전·디지털",
    region: "서초구",
    thumbnailUrl: null,
    favoriteCount: 142,
    viewCount: 2103,
    bidCount: 41,
    currentPrice: 320000,
    buyNowPrice: 480000,
    auctionEndAt: new Date(now + 38 * 60 * 1000).toISOString(),
    createdAt: new Date(now - 12 * HOUR).toISOString(),
  },
  {
    postId: 203,
    title: "헤르만 밀러 에어론 의자 (중고)",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "가구·생활",
    region: "마포구",
    thumbnailUrl: null,
    favoriteCount: 64,
    viewCount: 832,
    bidCount: 12,
    currentPrice: 720000,
    buyNowPrice: 1200000,
    auctionEndAt: new Date(now + 1 * DAY + 4 * HOUR).toISOString(),
    createdAt: new Date(now - 6 * HOUR).toISOString(),
  },
  {
    postId: 204,
    title: "캐논 EOS R6 바디 + 24-105mm 렌즈킷",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "가전·디지털",
    region: "용산구",
    thumbnailUrl: null,
    favoriteCount: 38,
    viewCount: 522,
    bidCount: 7,
    currentPrice: 1850000,
    buyNowPrice: null,
    auctionEndAt: new Date(now + 3 * DAY).toISOString(),
    createdAt: new Date(now - 1 * DAY).toISOString(),
  },
  {
    postId: 205,
    title: "한정판 운동화 사이즈 270",
    tradeType: "AUCTION",
    status: "RESERVED",
    category: "의류",
    region: "송파구",
    thumbnailUrl: null,
    favoriteCount: 91,
    viewCount: 1450,
    bidCount: 28,
    currentPrice: 145000,
    buyNowPrice: 200000,
    auctionEndAt: new Date(now - 4 * HOUR).toISOString(),
    createdAt: new Date(now - 2 * DAY).toISOString(),
  },
  {
    postId: 206,
    title: "빈티지 카메라 (필름)",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "스포츠·취미",
    region: "종로구",
    thumbnailUrl: null,
    favoriteCount: 19,
    viewCount: 234,
    bidCount: 3,
    currentPrice: 65000,
    buyNowPrice: 120000,
    auctionEndAt: new Date(now + 6 * HOUR + 22 * 60 * 1000).toISOString(),
    createdAt: new Date(now - 18 * HOUR).toISOString(),
  },
  {
    postId: 207,
    title: "아이패드 프로 12.9 (5세대) + 매직키보드",
    tradeType: "AUCTION",
    status: "SOLD",
    category: "가전·디지털",
    region: "강남구",
    thumbnailUrl: null,
    favoriteCount: 156,
    viewCount: 2890,
    bidCount: 67,
    currentPrice: 980000,
    buyNowPrice: 1100000,
    auctionEndAt: new Date(now - 2 * DAY).toISOString(),
    createdAt: new Date(now - 5 * DAY).toISOString(),
  },
  {
    postId: 208,
    title: "엘피판 100장 일괄 — 80~90년대 가요/팝",
    tradeType: "AUCTION",
    status: "OPEN",
    category: "도서·음반",
    region: "성북구",
    thumbnailUrl: null,
    favoriteCount: 22,
    viewCount: 318,
    bidCount: 5,
    currentPrice: 85000,
    buyNowPrice: null,
    auctionEndAt: new Date(now + 12 * HOUR).toISOString(),
    createdAt: new Date(now - 1 * DAY).toISOString(),
  },
];

/* ---------- Helpers ---------- */
function formatPrice(n) {
  if (n == null) return "";
  return "₩" + n.toLocaleString("ko-KR");
}

function pad2(n) { return n < 10 ? "0" + n : "" + n; }

function formatCountdown(targetISO, nowTs = Date.now()) {
  if (!targetISO) return { text: "—", urgent: false, ended: false };
  const diff = new Date(targetISO).getTime() - nowTs;
  if (diff <= 0) return { text: "종료", urgent: false, ended: true };
  const d = Math.floor(diff / DAY);
  const h = Math.floor((diff % DAY) / HOUR);
  const m = Math.floor((diff % HOUR) / (60 * 1000));
  const s = Math.floor((diff % (60 * 1000)) / 1000);
  let text;
  if (d > 0) text = `${d}일 ${pad2(h)}:${pad2(m)}:${pad2(s)}`;
  else text = `${pad2(h)}:${pad2(m)}:${pad2(s)}`;
  return { text, urgent: diff < HOUR, ended: false };
}

function formatRelative(iso, nowTs = Date.now()) {
  const diff = nowTs - new Date(iso).getTime();
  if (diff < 60 * 1000) return "방금 전";
  if (diff < HOUR) return `${Math.floor(diff / 60000)}분 전`;
  if (diff < DAY) return `${Math.floor(diff / HOUR)}시간 전`;
  if (diff < 7 * DAY) return `${Math.floor(diff / DAY)}일 전`;
  return new Date(iso).toLocaleDateString("ko-KR", { month: "long", day: "numeric" });
}

/* ---------- SVG thumb generator (deterministic by seed) ---------- */
const THUMB_PALETTES = {
  "의류":        ["#e8b896", "#f8eeda"],
  "가전·디지털": ["#a8d4e8", "#e9f3f8"],
  "도서·음반":   ["#d8b89a", "#f8eeda"],
  "가구·생활":   ["#b8975c", "#fbe9bd"],
  "유아·아동":   ["#e8a8a8", "#fbe6e6"],
  "스포츠·취미": ["#a8d4a8", "#e7f0db"],
  "기타":        ["#9a8a78", "#f0e8d8"],
};
function thumbSvg(category, seed) {
  const [c1, c2] = THUMB_PALETTES[category] || THUMB_PALETTES["기타"];
  // Use seed to choose a layout (3 variants)
  const v = seed % 3;
  if (v === 0) {
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <circle cx="32" cy="38" r="22" fill={c1} />
        <circle cx="70" cy="64" r="14" fill={c1} opacity="0.6" />
      </svg>
    );
  } else if (v === 1) {
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <rect x="10" y="20" width="80" height="14" rx="4" fill={c1} />
        <rect x="10" y="42" width="60" height="14" rx="4" fill={c1} opacity="0.7" />
        <rect x="10" y="64" width="40" height="14" rx="4" fill={c1} opacity="0.5" />
      </svg>
    );
  } else {
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <path d="M50 14 L86 86 L14 86 Z" fill={c1} />
        <circle cx="50" cy="64" r="10" fill={c2} />
      </svg>
    );
  }
}

/* expose */
Object.assign(window, {
  CATEGORIES, REGIONS, DONATION_POSTS, AUCTION_POSTS,
  thumbSvg, formatCountdown, formatPrice, formatRelative,
});
