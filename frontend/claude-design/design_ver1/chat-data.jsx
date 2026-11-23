/* chat-data.jsx — Mock chat rooms + messages per ERD.
   chat_room: trade_id, seller_id, buyer_id, status, last_message
   message:   sender_id (NULL if SYSTEM), content, message_type, created_at
   trade.status: CREATED | IN_TRADE | PAYMENT_READY | COMPLETED | CANCELED
*/

(function () {
  const now = Date.now();
  const MIN = 60 * 1000;
  const HOUR = 60 * MIN;
  const DAY = 24 * HOUR;

  // me = nickname "유저1" — buyer in auction rooms, applicant in donation rooms
  const ME = "유저1";

  const ROOMS = [
    {
      roomId: 1,
      tradeId: 1,
      tradeType: "AUCTION",
      tradeStatus: "PAYMENT_READY", // seller requested payment, buyer can pay
      roomStatus: "ACTIVE",
      counterpart: { nickname: "민지네집", regionShort: "강남구", temperature: 36.8 },
      iAm: "buyer",
      post: {
        postId: 201,
        title: "다이슨 V11 무선청소기 — 박스, 부속품 모두 있어요. 사용감 적음.",
        thumb: { palette: ["#a8d4e8", "#e9f3f8"], variant: 0 },
        finalPrice: 285000,
      },
      lastMessageAt: new Date(now - 12 * MIN).toISOString(),
      unread: 1,
    },
    {
      roomId: 2,
      tradeId: 2,
      tradeType: "DONATION",
      tradeStatus: "IN_TRADE",
      roomStatus: "ACTIVE",
      counterpart: { nickname: "도서맘", regionShort: "송파구", temperature: 41.2 },
      iAm: "buyer", // 받는 사람
      post: {
        postId: 102,
        title: "유아용 영어책 30권 세트 통째로 드려요",
        thumb: { palette: ["#d8b89a", "#f5ece0"], variant: 1 },
        finalPrice: 0,
      },
      lastMessageAt: new Date(now - 45 * MIN).toISOString(),
      unread: 0,
    },
    {
      roomId: 3,
      tradeId: 3,
      tradeType: "AUCTION",
      tradeStatus: "IN_TRADE",
      roomStatus: "ACTIVE",
      counterpart: { nickname: "한솔이맘", regionShort: "송파구", temperature: 42.8 },
      iAm: "seller", // 내가 판매자
      post: {
        postId: 301,
        title: "헤르만 밀러 에어론 의자 (중고)",
        thumb: { palette: ["#c9c9cf", "#ededf0"], variant: 2 },
        finalPrice: 720000,
      },
      lastMessageAt: new Date(now - 3 * HOUR).toISOString(),
      unread: 2,
    },
    {
      roomId: 4,
      tradeId: 4,
      tradeType: "AUCTION",
      tradeStatus: "COMPLETED",
      roomStatus: "COMPLETED",
      counterpart: { nickname: "박재현", regionShort: "성남시", temperature: 36.5 },
      iAm: "buyer",
      post: {
        postId: 207,
        title: "아이패드 프로 12.9 (5세대) + 매직키보드",
        thumb: { palette: ["#a8d4e8", "#e9f3f8"], variant: 1 },
        finalPrice: 980000,
      },
      lastMessageAt: new Date(now - 2 * DAY).toISOString(),
      unread: 0,
    },
    {
      roomId: 5,
      tradeId: 5,
      tradeType: "DONATION",
      tradeStatus: "COMPLETED",
      roomStatus: "COMPLETED",
      counterpart: { nickname: "지윤맘1", regionShort: "강동구", temperature: 39.5 },
      iAm: "seller",
      post: {
        postId: 108,
        title: "다육이 화분 5개",
        thumb: { palette: ["#a8d4a8", "#e7f0db"], variant: 0 },
        finalPrice: 0,
      },
      lastMessageAt: new Date(now - 5 * DAY).toISOString(),
      unread: 0,
    },
    {
      roomId: 6,
      tradeId: 6,
      tradeType: "AUCTION",
      tradeStatus: "CANCELED",
      roomStatus: "CANCELED",
      counterpart: { nickname: "수아맘", regionShort: "송파구", temperature: 37.2 },
      iAm: "buyer",
      post: {
        postId: 205,
        title: "한정판 운동화 사이즈 270",
        thumb: { palette: ["#e8b896", "#f6e9dc"], variant: 2 },
        finalPrice: 145000,
      },
      lastMessageAt: new Date(now - 8 * DAY).toISOString(),
      unread: 0,
    },
  ];

  // Pre-built message threads per roomId
  const MESSAGES = {
    1: [
      sys(now - 6 * HOUR, "경매가 낙찰되어 거래가 시작됐어요. 직접 만나 거래 장소와 시간을 조율해주세요."),
      m(now - 6 * HOUR + 3 * MIN, "민지네집", "안녕하세요 :) 낙찰 축하드려요. 강남역 1번 출구에서 만나면 어떠실까요?"),
      mMe(now - 5 * HOUR + 50 * MIN, "안녕하세요. 강남역 좋습니다. 내일 저녁 7시 가능할까요?"),
      m(now - 5 * HOUR + 52 * MIN, "민지네집", "네 가능합니다! 그럼 내일 19시 강남역 1번 출구에서 뵐게요."),
      mMe(now - 4 * HOUR, "감사합니다."),
      sys(now - 30 * MIN, "물품을 만나서 확인했어요. 판매자가 결제를 요청했습니다."),
      pay(now - 12 * MIN, 285000, "PAYMENT_READY"),
    ],
    2: [
      sys(now - 10 * HOUR, "나눔자가 회원님을 선택했어요. 따뜻한 거래 부탁드려요."),
      m(now - 10 * HOUR + 4 * MIN, "도서맘", "안녕하세요. 선택해드렸어요 :) 내일 잠실역에서 전달드릴 수 있을 것 같아요."),
      mMe(now - 10 * HOUR + 30 * MIN, "와 감사합니다!! 내일 시간 알려주시면 맞춰서 갈게요."),
      m(now - 9 * HOUR, "도서맘", "내일 저녁 8시 잠실역 2번 출구 어떠세요?"),
      mMe(now - 8 * HOUR, "네 좋습니다! 작은 답례로 차 한 잔 사드릴게요 :)"),
      m(now - 45 * MIN, "도서맘", "방금 도착했어요. 출구로 나오시면 보일 거예요."),
    ],
    3: [
      sys(now - 1 * DAY, "경매가 낙찰되어 거래가 시작됐어요."),
      m(now - 1 * DAY + 10 * MIN, "한솔이맘", "낙찰 받았어요. 직접 보고 가져갈 수 있을까요?"),
      mMe(now - 1 * DAY + 12 * MIN, "네, 송파구 잠실동입니다. 차로 오시면 1층 주차 가능해요."),
      m(now - 1 * DAY + 14 * MIN, "한솔이맘", "주말 토요일 오후 2시 괜찮으세요?"),
      mMe(now - 4 * HOUR, "네 가능합니다. 토요일 뵐게요."),
      m(now - 3 * HOUR + 30 * MIN, "한솔이맘", "지금 출발해도 될까요? 약속보다 조금 일찍 도착할 것 같아요."),
      m(now - 3 * HOUR, "한솔이맘", "혹시 보세요?"),
    ],
    4: [
      sys(now - 7 * DAY, "경매가 낙찰되어 거래가 시작됐어요."),
      m(now - 7 * DAY + 5 * MIN, "박재현", "낙찰 감사합니다."),
      mMe(now - 7 * DAY + 6 * MIN, "안녕하세요 :)"),
      sys(now - 3 * DAY, "결제 요청이 발송됐어요."),
      paySnapshot(now - 3 * DAY + 1 * MIN, 980000, "PAID"),
      sys(now - 2 * DAY, "결제가 완료되어 거래가 마무리됐어요."),
      m(now - 2 * DAY + 1 * MIN, "박재현", "잘 받았습니다. 감사해요!"),
      mMe(now - 2 * DAY + 2 * MIN, "안전하게 사용하세요 :)"),
    ],
    5: [
      sys(now - 7 * DAY, "나눔자가 회원님을 선택했어요."),
      m(now - 7 * DAY + 10 * MIN, "지윤맘1", "감사합니다!"),
      mMe(now - 6 * DAY, "이번 주말에 잠시 들러주세요."),
      sys(now - 5 * DAY, "나눔이 완료됐어요."),
      m(now - 5 * DAY + 10 * MIN, "지윤맘1", "잘 받았습니다 :) 따뜻한 마음 감사해요."),
    ],
    6: [
      sys(now - 9 * DAY, "경매가 낙찰되어 거래가 시작됐어요."),
      m(now - 9 * DAY + 5 * MIN, "수아맘", "안녕하세요 :)"),
      mMe(now - 9 * DAY + 6 * MIN, "안녕하세요"),
      sys(now - 8 * DAY, "구매자의 요청으로 거래가 취소됐어요. (사유: 단순 변심)"),
    ],
  };

  function m(ts, sender, text) {
    return { id: Math.random(), createdAt: new Date(ts).toISOString(), sender, type: "TEXT", content: text, mine: false };
  }
  function mMe(ts, text) {
    return { id: Math.random(), createdAt: new Date(ts).toISOString(), sender: ME, type: "TEXT", content: text, mine: true, read: true };
  }
  function sys(ts, text) {
    return { id: Math.random(), createdAt: new Date(ts).toISOString(), sender: null, type: "SYSTEM", content: text };
  }
  function pay(ts, amount, status) {
    return { id: Math.random(), createdAt: new Date(ts).toISOString(), sender: null, type: "PAY_CARD", amount, payStatus: status };
  }
  function paySnapshot(ts, amount, status) {
    return { id: Math.random(), createdAt: new Date(ts).toISOString(), sender: null, type: "PAY_CARD", amount, payStatus: status };
  }

  // Last message for room list — derived from the most recent message
  ROOMS.forEach((room) => {
    const msgs = MESSAGES[room.roomId] || [];
    const last = msgs[msgs.length - 1];
    if (last) {
      room.lastMessage = {
        type: last.type,
        content: last.type === "PAY_CARD"
          ? (last.payStatus === "PAID" ? "결제가 완료됐어요" : "결제 요청이 도착했어요")
          : last.content,
        createdAt: last.createdAt,
      };
    }
  });

  function getRoom(id) {
    return ROOMS.find((r) => r.roomId === Number(id)) || ROOMS[0];
  }
  function getMessages(id) {
    return MESSAGES[Number(id)] || [];
  }

  const TRADE_STATUS_LABEL = {
    CREATED: "거래 시작 대기",
    IN_TRADE: "거래 진행 중",
    PAYMENT_READY: "결제 대기 중",
    COMPLETED: "거래 완료",
    CANCELED: "거래 취소됨",
  };

  Object.assign(window, {
    ROOMS, MESSAGES, ME,
    getRoom, getMessages,
    TRADE_STATUS_LABEL,
  });
})();
