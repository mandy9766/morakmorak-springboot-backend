/* notify-data.jsx — Mock data for S39~S41 */
(function () {
  const now = Date.now();
  const MIN = 60 * 1000;
  const HOUR = 60 * MIN;
  const DAY = 24 * HOUR;

  /* ---------- 알림 목록 (S39, S40) ---------- */
  const NOTIFICATIONS = [
    {
      id: 1, type: "BID", read: false,
      title: "내 입찰이 다른 사람에게 밀렸어요",
      desc: "다이슨 V11 무선청소기 — 현재 720,000원",
      meta: "맥북 에어 M1 13인치 · 입찰",
      at: new Date(now - 12 * MIN).toISOString(),
      href: "AuctionDetail.html?id=1003",
    },
    {
      id: 2, type: "CHAT", read: false,
      title: "한솔이맘님이 메시지를 보냈어요",
      desc: "오후 6시에 잠실역에서 만나뵐 수 있을까요?",
      meta: "유아용 영어책 30권 세트",
      at: new Date(now - 28 * MIN).toISOString(),
      href: "ChatRoom.html",
    },
    {
      id: 3, type: "TRADE", read: false,
      title: "거래가 완료됐어요",
      desc: "민지네집님과의 거래가 완료되어 매너 온도가 +0.5°C 올랐어요.",
      meta: "다이슨 V11 무선청소기",
      at: new Date(now - 3 * HOUR).toISOString(),
      href: "TradeComplete.html",
    },
    {
      id: 4, type: "PAYMENT", read: true,
      title: "결제가 완료됐어요",
      desc: "285,000원 결제가 정상 처리됐어요.",
      meta: "PAY20260520-001",
      at: new Date(now - 3 * HOUR - 5 * MIN).toISOString(),
      href: "MyPayments.html",
    },
    {
      id: 5, type: "BID", read: true,
      title: "찜한 상품의 경매가 1시간 남았어요",
      desc: "에어팟 프로 2세대 — 현재가 165,000원",
      meta: "경매 마감 임박",
      at: new Date(now - 5 * HOUR).toISOString(),
      href: "AuctionDetail.html?id=1011",
    },
    {
      id: 6, type: "REPORT", read: true,
      title: "신고가 처리됐어요",
      desc: "신고하신 게시글이 검토 결과 숨김 처리됐어요.",
      meta: "신고 #R20260520-007",
      at: new Date(now - 1 * DAY).toISOString(),
      href: "MyPage.html",
    },
    {
      id: 7, type: "SYSTEM", read: true,
      title: "[공지] 5월 정기 점검 안내",
      desc: "5월 24일 새벽 2~4시 점검이 진행돼요.",
      meta: "공지사항",
      at: new Date(now - 2 * DAY).toISOString(),
      href: "NoticeDetail.html",
    },
    {
      id: 8, type: "TRADE", read: true,
      title: "새 감사 메시지가 도착했어요",
      desc: "박재현님: 케이스랑 충전기까지 챙겨주셔서 감동이었습니다 :)",
      meta: "닌텐도 스위치 OLED",
      at: new Date(now - 3 * DAY).toISOString(),
      href: "ReceivedThanks.html",
    },
    {
      id: 9, type: "BID", read: true,
      title: "내가 등록한 경매가 마감됐어요",
      desc: "5건의 입찰 중 최종가 28,000원에 낙찰됐어요.",
      meta: "캠핑 의자 2개",
      at: new Date(now - 5 * DAY).toISOString(),
      href: "AuctionDetail.html?id=503",
    },
    {
      id: 10, type: "CHAT", read: true,
      title: "지윤맘1님과의 채팅방이 열렸어요",
      desc: "전기 주전자 거래 채팅을 시작해보세요.",
      meta: "전기 주전자",
      at: new Date(now - 9 * DAY).toISOString(),
      href: "ChatRoom.html",
    },
  ];

  /* ---------- 신고 사유 (S41) ---------- */
  const REPORT_REASONS_POST = [
    { id: "SPAM", label: "광고·홍보·도배", desc: "반복적인 상업 글, 외부 링크 유도" },
    { id: "PROHIBITED", label: "금지·불법 거래", desc: "주류, 의약품 등 거래 금지 품목" },
    { id: "FAKE", label: "허위·과장 정보", desc: "사진과 다름, 가짜 상품, 정보 누락" },
    { id: "INAPPROPRIATE", label: "부적절한 내용", desc: "선정적, 폭력적, 혐오 표현" },
    { id: "SCAM", label: "사기·금전 피해", desc: "거래 후 잠적, 위조품, 입금 후 미발송" },
    { id: "ETC", label: "기타", desc: "직접 입력" },
  ];

  const REPORT_REASONS_USER = [
    { id: "RUDE", label: "비매너 거래", desc: "약속 불이행, 무성의한 응대" },
    { id: "ABUSE", label: "욕설·괴롭힘", desc: "공격적·차별적 발언" },
    { id: "SCAM", label: "사기·금전 피해", desc: "거래 후 연락 두절, 위조품 등" },
    { id: "FAKE_PROFILE", label: "허위 프로필", desc: "닉네임, 지역 정보 도용·왜곡" },
    { id: "ETC", label: "기타", desc: "직접 입력" },
  ];

  const REPORT_REASONS_CHAT = [
    { id: "ABUSE", label: "욕설·괴롭힘" , desc: "공격적·차별적 발언"},
    { id: "SPAM", label: "스팸·외부 유도", desc: "광고, 외부 사이트·계좌 유도" },
    { id: "SCAM", label: "사기 의심", desc: "선입금 요구, 거래 외 송금 요청" },
    { id: "INAPPROPRIATE", label: "성적·불쾌한 메시지", desc: "선정적, 불쾌한 발언" },
    { id: "ETC", label: "기타", desc: "직접 입력" },
  ];

  /* ---------- 신고 대상 mock ---------- */
  const REPORT_TARGETS = {
    POST: {
      type: "POST",
      label: "게시글 신고",
      title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요",
      sub: "민지네집 · 강남구",
      thumb: { palette: ["#a8d4e8", "#e9f3f8"], variant: 0 },
      reasons: REPORT_REASONS_POST,
    },
    USER: {
      type: "USER",
      label: "유저 신고",
      title: "민지네집",
      sub: "강남구 · 매너 36.8°C · 거래 24회",
      thumb: null,
      reasons: REPORT_REASONS_USER,
    },
    CHAT: {
      type: "CHAT",
      label: "채팅 신고",
      title: "한솔이맘과의 채팅",
      sub: "유아용 영어책 30권 세트",
      thumb: null,
      reasons: REPORT_REASONS_CHAT,
    },
  };

  Object.assign(window, { NOTIFICATIONS, REPORT_TARGETS });
})();
