/* admin-data.jsx — Mock admin data (S42~S53) */
(function () {
  const now = Date.now();
  const MIN = 60 * 1000, HOUR = 60 * MIN, DAY = 24 * HOUR;

  /* ---------- 회원 ---------- */
  const ADMIN_MEMBERS = [
    { memberId: 1001, email: "user1@example.com", nickname: "유저1", region: "송파구", status: "ACTIVE", temperature: 38.4, tradeCount: 11, role: "MEMBER", joinedAt: new Date(now - 124 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1002, email: "minji@example.com", nickname: "민지네집", region: "강남구", status: "ACTIVE", temperature: 36.8, tradeCount: 24, role: "MEMBER", joinedAt: new Date(now - 240 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1003, email: "books@example.com", nickname: "도서맘", region: "송파구", status: "ACTIVE", temperature: 41.2, tradeCount: 56, role: "MEMBER", joinedAt: new Date(now - 320 * DAY).toISOString(), reportCount: 1 },
    { memberId: 1004, email: "hansol@example.com", nickname: "한솔이맘", region: "송파구", status: "ACTIVE", temperature: 42.8, tradeCount: 24, role: "MEMBER", joinedAt: new Date(now - 180 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1005, email: "jiyoon@example.com", nickname: "지윤맘1", region: "강동구", status: "ACTIVE", temperature: 39.5, tradeCount: 9, role: "MEMBER", joinedAt: new Date(now - 86 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1006, email: "spam.user@example.com", nickname: "특가판매왕", region: "기타", status: "SUSPENDED", temperature: 33.4, tradeCount: 2, role: "MEMBER", joinedAt: new Date(now - 14 * DAY).toISOString(), reportCount: 7, suspendedReason: "광고/스팸 반복 게시", suspendedUntil: new Date(now + 30 * DAY).toISOString() },
    { memberId: 1007, email: "soldout@example.com", nickname: "박재현", region: "성남시", status: "ACTIVE", temperature: 36.5, tradeCount: 18, role: "MEMBER", joinedAt: new Date(now - 410 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1008, email: "doseo@example.com", nickname: "도서모임지영", region: "광진구", status: "ACTIVE", temperature: 45.6, tradeCount: 31, role: "MEMBER", joinedAt: new Date(now - 220 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1009, email: "soo@example.com", nickname: "수아맘", region: "송파구", status: "ACTIVE", temperature: 37.2, tradeCount: 4, role: "MEMBER", joinedAt: new Date(now - 65 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1010, email: "withdraw@example.com", nickname: "(탈퇴회원)", region: "—", status: "WITHDRAWN", temperature: 36.5, tradeCount: 0, role: "MEMBER", joinedAt: new Date(now - 90 * DAY).toISOString(), reportCount: 0 },
    { memberId: 1011, email: "fake.id@example.com", nickname: "꿀딜만따라", region: "기타", status: "SUSPENDED", temperature: 34.0, tradeCount: 1, role: "MEMBER", joinedAt: new Date(now - 8 * DAY).toISOString(), reportCount: 4, suspendedReason: "사기 의심 거래", suspendedUntil: new Date(now + 60 * DAY).toISOString() },
    { memberId: 1012, email: "admin@gyeongmae.kr", nickname: "관리자", region: "본사", status: "ACTIVE", temperature: 50, tradeCount: 0, role: "ADMIN", joinedAt: new Date(now - 500 * DAY).toISOString(), reportCount: 0 },
  ];

  const PALETTES = [
    ["#d8b89a","#f5ece0"],["#a8d4e8","#e9f3f8"],["#a8d4a8","#e7f0db"],
    ["#e8b896","#f6e9dc"],["#c9c9cf","#ededf0"],["#f4d99c","#fbeed1"],
  ];
  function thumbFor(seed, v) { return { palette: PALETTES[seed % PALETTES.length], variant: v ?? (seed % 3) }; }

  /* ---------- 게시글 ---------- */
  const ADMIN_POSTS = [
    { postId: 2001, title: "다이슨 V11 무선청소기 — 박스, 부속품 모두", tradeType: "AUCTION", author: "민지네집", region: "강남구", status: "OPEN", currentPrice: 285000, viewCount: 1240, reportCount: 0, createdAt: new Date(now - 6 * HOUR).toISOString(), thumb: thumbFor(1, 0) },
    { postId: 2002, title: "유아용 영어책 30권 세트 통째로 드려요", tradeType: "DONATION", author: "도서맘", region: "송파구", status: "RESERVED", viewCount: 380, reportCount: 0, createdAt: new Date(now - 5 * HOUR).toISOString(), thumb: thumbFor(0, 1) },
    { postId: 2003, title: "맥북 에어 M1 13인치", tradeType: "AUCTION", author: "민지네집", region: "마포구", status: "OPEN", currentPrice: 720000, viewCount: 920, reportCount: 0, createdAt: new Date(now - 12 * HOUR).toISOString(), thumb: thumbFor(3, 1) },
    { postId: 2004, title: "[광고] 강남 명품 특가 떨이 ☎ 010-1234-5678", tradeType: "AUCTION", author: "특가판매왕", region: "기타", status: "HIDDEN", viewCount: 24, reportCount: 12, createdAt: new Date(now - 1 * DAY).toISOString(), thumb: thumbFor(4, 2), hiddenReason: "광고/스팸 (관리자 처리)" },
    { postId: 2005, title: "원목 식탁 4인용 — 직접 가져가실 분", tradeType: "DONATION", author: "한솔이맘", region: "송파구", status: "OPEN", viewCount: 220, reportCount: 0, createdAt: new Date(now - 2 * DAY).toISOString(), thumb: thumbFor(2, 2) },
    { postId: 2006, title: "겨울 패딩 — 사이즈 95", tradeType: "AUCTION", author: "수아맘", region: "송파구", status: "CANCELED", currentPrice: 32000, viewCount: 47, reportCount: 0, createdAt: new Date(now - 14 * DAY).toISOString(), thumb: thumbFor(5, 1) },
    { postId: 2007, title: "사기 의심 — 입금 유도", tradeType: "AUCTION", author: "꿀딜만따라", region: "기타", status: "HIDDEN", currentPrice: 1, viewCount: 14, reportCount: 8, createdAt: new Date(now - 4 * DAY).toISOString(), thumb: thumbFor(1, 2), hiddenReason: "사기 의심" },
    { postId: 2008, title: "캠핑 의자 2개 — 튼튼해요", tradeType: "AUCTION", author: "유저1", region: "송파구", status: "COMPLETED", currentPrice: 28000, viewCount: 89, reportCount: 0, createdAt: new Date(now - 5 * DAY).toISOString(), thumb: thumbFor(0, 2) },
    { postId: 2009, title: "닌텐도 스위치 OLED", tradeType: "AUCTION", author: "박재현", region: "성남시", status: "COMPLETED", currentPrice: 245000, viewCount: 410, reportCount: 0, createdAt: new Date(now - 40 * DAY).toISOString(), thumb: thumbFor(1, 2) },
    { postId: 2010, title: "헌책 한 박스 — 직접 보고 골라가세요", tradeType: "DONATION", author: "도서모임지영", region: "광진구", status: "COMPLETED", viewCount: 540, reportCount: 0, createdAt: new Date(now - 26 * DAY).toISOString(), thumb: thumbFor(5, 2) },
  ];

  /* ---------- 경매 ---------- */
  const ADMIN_AUCTIONS = [
    { postId: 2001, title: "다이슨 V11 무선청소기", seller: "민지네집", status: "OPEN", currentPrice: 285000, bidCount: 23, endAt: new Date(now + 2 * HOUR + 14 * MIN).toISOString(), startPrice: 150000 },
    { postId: 2003, title: "맥북 에어 M1 13인치", seller: "민지네집", status: "OPEN", currentPrice: 720000, bidCount: 14, endAt: new Date(now + 18 * HOUR).toISOString(), startPrice: 500000 },
    { postId: 2011, title: "에어팟 프로 2세대", seller: "도서맘", status: "OPEN", currentPrice: 165000, bidCount: 5, endAt: new Date(now + 6 * HOUR).toISOString(), startPrice: 100000 },
    { postId: 2009, title: "닌텐도 스위치 OLED", seller: "박재현", status: "SOLD", currentPrice: 245000, bidCount: 9, endAt: new Date(now - 40 * DAY).toISOString(), startPrice: 180000 },
    { postId: 2008, title: "캠핑 의자 2개", seller: "유저1", status: "SOLD", currentPrice: 28000, bidCount: 4, endAt: new Date(now - 5 * DAY).toISOString(), startPrice: 15000 },
    { postId: 2012, title: "캠핑 텐트 4인용", seller: "수아맘", status: "FAILED", currentPrice: 0, bidCount: 0, endAt: new Date(now - 7 * DAY).toISOString(), startPrice: 80000, failReason: "유찰 (입찰자 없음)" },
    { postId: 2006, title: "겨울 패딩 — 사이즈 95", seller: "수아맘", status: "CANCELED", currentPrice: 32000, bidCount: 6, endAt: new Date(now - 14 * DAY).toISOString(), startPrice: 20000 },
    { postId: 2013, title: "오디오 인터페이스 Scarlett 2i2", seller: "도서모임지영", status: "SOLD", currentPrice: 145000, bidCount: 17, endAt: new Date(now - 18 * DAY).toISOString(), startPrice: 80000 },
  ];

  /* ---------- 결제 ---------- */
  const ADMIN_PAYMENTS = [
    { paymentId: "PAY20260520-001", buyer: "유저1", seller: "민지네집", title: "다이슨 V11", amount: 285000, method: "CARD", status: "PAID", paidAt: new Date(now - 3 * HOUR).toISOString() },
    { paymentId: "PAY20260520-002", buyer: "한솔이맘", seller: "박재현", title: "닌텐도 스위치 OLED", amount: 245000, method: "EASY", status: "PAID", paidAt: new Date(now - 4 * HOUR).toISOString() },
    { paymentId: "PAY20260520-003", buyer: "지윤맘1", seller: "민지네집", title: "맥북 에어 M1", amount: 720000, method: "CARD", status: "PAID", paidAt: new Date(now - 6 * HOUR).toISOString() },
    { paymentId: "PAY20260518-014", buyer: "한솔이맘", seller: "유저1", title: "캠핑 의자 2개", amount: 28000, method: "BANK", status: "PAID", paidAt: new Date(now - 5 * DAY).toISOString() },
    { paymentId: "PAY20260516-022", buyer: "수아맘", seller: "여행왕민지", title: "여행 캐리어 26인치", amount: 45000, method: "EASY", status: "FAILED", paidAt: new Date(now - 6 * DAY).toISOString(), failReason: "카드 한도 초과" },
    { paymentId: "PAY20260506-009", buyer: "유저1", seller: "수아맘", title: "겨울 패딩", amount: 32000, method: "CARD", status: "CANCELED", paidAt: new Date(now - 14 * DAY).toISOString() },
    { paymentId: "PAY20260411-031", buyer: "유저1", seller: "박재현", title: "닌텐도 스위치 OLED", amount: 245000, method: "CARD", status: "PAID", paidAt: new Date(now - 40 * DAY).toISOString() },
    { paymentId: "PAY20260411-032", buyer: "꿀딜만따라", seller: "도서맘", title: "사기 의심 결제", amount: 50000, method: "CARD", status: "FAILED", paidAt: new Date(now - 4 * DAY).toISOString(), failReason: "관리자 차단" },
  ];

  /* ---------- 신고 ---------- */
  const ADMIN_REPORTS = [
    { reportId: "R20260520-007", targetType: "POST", target: "[광고] 강남 명품 특가 떨이", targetId: 2004, reporter: "도서맘", reason: "SPAM", reasonLabel: "광고·홍보·도배", detail: "같은 글이 3번째 올라왔어요. 외부 번호로 유도하는 글이에요.", status: "ACCEPTED", createdAt: new Date(now - 1 * DAY).toISOString(), resolvedAt: new Date(now - 20 * HOUR).toISOString() },
    { reportId: "R20260520-008", targetType: "USER", target: "꿀딜만따라", targetId: 1011, reporter: "수아맘", reason: "SCAM", reasonLabel: "사기·금전 피해", detail: "선입금을 요구하길래 의심돼요. 거래 외 송금 요청도 했어요.", status: "PENDING", createdAt: new Date(now - 2 * HOUR).toISOString() },
    { reportId: "R20260519-016", targetType: "POST", target: "사기 의심 — 입금 유도", targetId: 2007, reporter: "유저1", reason: "SCAM", reasonLabel: "사기·금전 피해", detail: "터무니없는 가격에 외부 송금 유도", status: "ACCEPTED", createdAt: new Date(now - 4 * DAY).toISOString(), resolvedAt: new Date(now - 3 * DAY).toISOString() },
    { reportId: "R20260519-017", targetType: "CHAT", target: "한솔이맘 ↔ 민이아빠", targetId: null, reporter: "한솔이맘", reason: "ABUSE", reasonLabel: "욕설·괴롭힘", detail: "약속 시간 늦었다고 욕설을 했어요.", status: "PENDING", createdAt: new Date(now - 6 * HOUR).toISOString() },
    { reportId: "R20260518-021", targetType: "POST", target: "겨울 패딩 — 사이즈 95", targetId: 2006, reporter: "도서맘", reason: "FAKE", reasonLabel: "허위·과장 정보", detail: "사진과 실제 색이 너무 달라요.", status: "REJECTED", createdAt: new Date(now - 6 * DAY).toISOString(), resolvedAt: new Date(now - 5 * DAY).toISOString(), resolveNote: "사용감 사진 추가 권고로 갈음" },
    { reportId: "R20260517-005", targetType: "USER", target: "특가판매왕", targetId: 1006, reporter: "지윤맘1", reason: "SPAM", reasonLabel: "광고·홍보·도배", detail: "광고 글이 계속 올라옵니다.", status: "ACCEPTED", createdAt: new Date(now - 8 * DAY).toISOString(), resolvedAt: new Date(now - 7 * DAY).toISOString() },
    { reportId: "R20260516-012", targetType: "POST", target: "오디오 인터페이스", targetId: 2013, reporter: "박재현", reason: "INAPPROPRIATE", reasonLabel: "부적절한 내용", detail: "—", status: "REJECTED", createdAt: new Date(now - 10 * DAY).toISOString(), resolvedAt: new Date(now - 9 * DAY).toISOString(), resolveNote: "검토 결과 정상 게시글로 판단" },
    { reportId: "R20260520-019", targetType: "CHAT", target: "유저1 ↔ 꿀딜만따라", targetId: null, reporter: "유저1", reason: "SCAM", reasonLabel: "사기 의심", detail: "다른 사이트로 유도하려 해요.", status: "PENDING", createdAt: new Date(now - 30 * MIN).toISOString() },
  ];

  /* ---------- 공지사항 ---------- */
  const ADMIN_NOTICES = [
    { noticeId: 1, title: "5월 정기 점검 안내 (5월 24일 02:00~04:00)", body: "안녕하세요, 경매나눔입니다. 5월 24일 새벽 2시부터 4시까지 서버 정기 점검이 진행됩니다...", published: true, pinned: true, viewCount: 1240, createdAt: new Date(now - 2 * DAY).toISOString(), updatedAt: new Date(now - 2 * DAY).toISOString() },
    { noticeId: 2, title: "[이벤트] 첫 거래 완료 시 매너 온도 +1°C 추가 지급", body: "신규 가입 후 첫 거래를 완료하시면 보너스 매너 온도가 추가로 지급됩니다.", published: true, pinned: false, viewCount: 2480, createdAt: new Date(now - 10 * DAY).toISOString(), updatedAt: new Date(now - 10 * DAY).toISOString() },
    { noticeId: 3, title: "이용약관 개정 안내 (2026.06.01 시행)", body: "개인정보 처리방침 일부 항목이 개정됩니다. 자세한 내용은 본문을 확인해주세요.", published: true, pinned: false, viewCount: 980, createdAt: new Date(now - 20 * DAY).toISOString(), updatedAt: new Date(now - 18 * DAY).toISOString() },
    { noticeId: 4, title: "[안내] 사기 의심 거래 신고 가이드", body: "최근 사기 의심 거래가 증가하고 있습니다. 다음과 같은 경우 반드시 신고해주세요.", published: true, pinned: false, viewCount: 1820, createdAt: new Date(now - 30 * DAY).toISOString(), updatedAt: new Date(now - 30 * DAY).toISOString() },
    { noticeId: 5, title: "[작성중] 6월 신기능 프리뷰", body: "내용 작성 중...", published: false, pinned: false, viewCount: 0, createdAt: new Date(now - 1 * DAY).toISOString(), updatedAt: new Date(now - 1 * HOUR).toISOString() },
  ];

  /* ---------- 대시보드 KPI + 트렌드 ---------- */
  const ADMIN_KPI = {
    totalMembers: 8432,
    newMembersToday: 24,
    membersDelta: +12,
    totalPosts: 12480,
    postsDelta: +84,
    activeAuctions: ADMIN_AUCTIONS.filter(a => a.status === "OPEN").length,
    auctionsDelta: +3,
    pendingReports: ADMIN_REPORTS.filter(r => r.status === "PENDING").length,
    reportsDelta: -1,
    paymentToday: 4_280_000,
    paymentDelta: +18,
  };

  // Daily trend (last 14 days) for new members + posts
  const TREND = (() => {
    const out = [];
    for (let i = 13; i >= 0; i--) {
      out.push({
        date: new Date(now - i * DAY),
        members: Math.round(15 + Math.sin(i * 0.7) * 8 + Math.random() * 8),
        posts: Math.round(50 + Math.cos(i * 0.5) * 18 + Math.random() * 15),
      });
    }
    return out;
  })();

  const RECENT_ACTIVITY = [
    { id: 1, kind: "report", text: "사기 신고가 접수됐어요 (꿀딜만따라)", at: new Date(now - 30 * MIN).toISOString() },
    { id: 2, kind: "post", text: "광고 게시글이 자동 숨김 처리됐어요", at: new Date(now - 2 * HOUR).toISOString() },
    { id: 3, kind: "member", text: "특가판매왕 회원이 30일 정지 처리됐어요", at: new Date(now - 4 * HOUR).toISOString() },
    { id: 4, kind: "payment", text: "720,000원 결제 1건 성공", at: new Date(now - 6 * HOUR).toISOString() },
    { id: 5, kind: "post", text: "신규 게시글 84건 등록", at: new Date(now - 12 * HOUR).toISOString() },
    { id: 6, kind: "report", text: "신고 1건 반려 처리", at: new Date(now - 18 * HOUR).toISOString() },
  ];

  function formatPriceWon(n) { return (n || 0).toLocaleString("ko-KR") + "원"; }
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
  function formatDateTime(iso) {
    const d = new Date(iso);
    return `${d.getFullYear()}.${String(d.getMonth() + 1).padStart(2, "0")}.${String(d.getDate()).padStart(2, "0")} ${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  }
  const PALETTES2 = PALETTES;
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
      </svg>
    );
    return (
      <svg viewBox="0 0 100 100" preserveAspectRatio="xMidYMid slice">
        <rect width="100" height="100" fill={c2} />
        <path d="M50 14 L86 86 L14 86 Z" fill={c1} />
      </svg>
    );
  }

  Object.assign(window, {
    ADMIN_MEMBERS, ADMIN_POSTS, ADMIN_AUCTIONS, ADMIN_PAYMENTS,
    ADMIN_REPORTS, ADMIN_NOTICES, ADMIN_KPI, TREND, RECENT_ACTIVITY,
    admFormatPrice: formatPriceWon,
    admFormatRel: formatRel,
    admFormatDate: formatDate,
    admFormatDateTime: formatDateTime,
    admThumbSvg: sharedThumbSvg,
  });
})();
