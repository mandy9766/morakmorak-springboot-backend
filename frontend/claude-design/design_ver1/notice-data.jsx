/* notice-data.jsx — Notice list + detail mock data.
   Exposes window.{NOTICES, NOTICE_TYPES, getNoticeById, formatNoticeDate}
*/

(function () {
  const now = Date.now();
  const DAY = 24 * 3600 * 1000;

  /* Notice categories — used for badge + filter */
  const NOTICE_TYPES = [
    { id: "ALL",       label: "전체" },
    { id: "IMPORTANT", label: "중요" },
    { id: "UPDATE",    label: "업데이트" },
    { id: "EVENT",     label: "이벤트" },
    { id: "GENERAL",   label: "일반" },
  ];

  /* Notices — newest first, with `pinned` for sticky-on-top */
  const NOTICES = [
    {
      id: 12,
      type: "IMPORTANT",
      pinned: true,
      title: "[안내] 경매 마감 시간 5분 자동연장 정책 변경",
      summary: "경매 마감 직전 5분 이내 입찰 시 마감이 5분 연장되도록 변경됩니다.",
      author: "운영팀",
      createdAt: new Date(now - 1 * DAY).toISOString(),
      viewCount: 1342,
      isNew: true,
      body: [
        { type: "p", text: "안녕하세요, 경매나눔입니다." },
        { type: "p", text: "최근 경매 마감 직전 입찰이 몰리면서 결제 처리에 어려움을 겪는 사례가 늘어나, 다음과 같이 마감 정책을 변경하게 되었습니다." },
        { type: "h", text: "변경 내용" },
        { type: "list", items: [
          "경매 마감 5분 전 이내에 새로운 입찰이 들어오면, 마감 시각이 5분 자동 연장됩니다.",
          "연장은 마지막 입찰 시점을 기준으로 다시 5분이 더해지며, 추가 입찰이 없으면 그대로 마감됩니다.",
          "즉시구매가 발생한 경우에는 즉시 마감 처리됩니다."
        ]},
        { type: "h", text: "시행 일정" },
        { type: "p", text: "2026년 6월 1일 00시부터 적용됩니다. 등록된 모든 진행 중인 경매에 동일하게 적용됩니다." },
        { type: "callout", text: "이미 입찰한 경매도 6월 1일 이후의 마감 시점부터 변경된 정책의 적용을 받습니다. 입찰 전 마감 시각을 다시 한 번 확인해주세요." },
        { type: "p", text: "더 공정한 거래를 위한 변경입니다. 양해 부탁드리며, 문의는 1:1 문의를 이용해주세요." },
      ],
    },
    {
      id: 11,
      type: "UPDATE",
      pinned: true,
      title: "v1.4 업데이트 — 매너 온도 시스템 도입",
      summary: "거래 완료 후 받은 감사 메시지와 거래 횟수에 따라 매너 온도가 변동합니다.",
      author: "개발팀",
      createdAt: new Date(now - 2 * DAY).toISOString(),
      viewCount: 982,
      isNew: true,
      body: [
        { type: "p", text: "6월 정기 업데이트로 매너 온도 시스템이 새로 도입되었습니다." },
        { type: "h", text: "어떻게 동작하나요?" },
        { type: "list", items: [
          "모든 사용자는 36.5°C에서 시작합니다.",
          "거래를 완료하고 감사 메시지를 받으면 온도가 올라갑니다.",
          "거래 취소나 신고가 누적되면 온도가 내려갑니다.",
          "마이페이지 > 온도 변화 이력에서 자세한 내역을 확인할 수 있습니다.",
        ]},
        { type: "h", text: "신뢰도가 어디에 표시되나요?" },
        { type: "p", text: "프로필과 게시글 상세, 채팅방 헤더에서 상대방의 매너 온도를 확인할 수 있습니다. 따뜻한 거래 문화를 위해 도입된 지표인 만큼, 거래 후 감사 메시지를 꼭 남겨주세요." },
      ],
    },
    {
      id: 10,
      type: "EVENT",
      pinned: false,
      title: "첫 거래 완료 시 매너 온도 +2°C 이벤트",
      summary: "6월 한 달간 첫 거래를 완료한 회원께 매너 온도 +2°C 보너스를 드립니다.",
      author: "운영팀",
      createdAt: new Date(now - 3 * DAY).toISOString(),
      viewCount: 712,
      isNew: true,
      body: [
        { type: "p", text: "경매나눔 첫 거래를 따뜻하게 시작하실 수 있도록 6월 한정 이벤트를 진행합니다." },
        { type: "h", text: "이벤트 기간" },
        { type: "p", text: "2026년 6월 1일 ~ 6월 30일" },
        { type: "h", text: "참여 방법" },
        { type: "list", items: [
          "이벤트 기간 동안 첫 거래(나눔 또는 경매)를 완료합니다.",
          "거래 상대로부터 감사 메시지를 받으면 매너 온도 +2°C가 자동 지급됩니다.",
          "1인 1회만 적용되며, 부정 거래는 지급에서 제외됩니다.",
        ]},
        { type: "callout", text: "자기 자신과의 거래, 동일 IP 간 거래 등 부정 거래로 판단되는 경우 보너스 온도가 회수될 수 있습니다." },
      ],
    },
    {
      id: 9,
      type: "GENERAL",
      pinned: false,
      title: "안전 거래를 위한 7가지 체크리스트",
      summary: "직거래·택배 거래 시 꼭 확인해야 할 항목을 정리했습니다.",
      author: "운영팀",
      createdAt: new Date(now - 6 * DAY).toISOString(),
      viewCount: 488,
      isNew: false,
      body: [
        { type: "p", text: "안전한 거래는 작은 확인에서 시작됩니다. 거래 전후로 다음 항목을 한 번씩 점검해주세요." },
        { type: "list", items: [
          "상대방의 매너 온도와 거래 횟수를 확인합니다.",
          "직거래 장소는 공공장소(지하철역, 카페 등)를 권장합니다.",
          "결제 전 물건의 상태와 사진을 다시 한 번 비교합니다.",
          "거래 대화는 앱 내 채팅에서만 진행합니다.",
          "외부 송금 유도, URL 클릭 요청은 즉시 신고해주세요.",
          "택배 거래 시 안심번호 + 송장 추적 가능한 발송 방식을 이용합니다.",
          "거래 완료 후에는 잊지 말고 감사 메시지를 남겨주세요.",
        ]},
      ],
    },
    {
      id: 8,
      type: "UPDATE",
      pinned: false,
      title: "v1.3 업데이트 — 카테고리 + 지역 필터 개편",
      summary: "메인 화면 상단의 필터가 새 디자인으로 개편되었습니다.",
      author: "개발팀",
      createdAt: new Date(now - 11 * DAY).toISOString(),
      viewCount: 401,
      isNew: false,
      body: [
        { type: "p", text: "메인 화면의 카테고리/지역 필터를 더 직관적인 드롭다운 형태로 개편했습니다." },
        { type: "list", items: [
          "카테고리 8개, 지역 8개로 정리되었습니다.",
          "필터 적용 상태가 칩에 활성 색상으로 표시됩니다.",
          "URL에 필터 상태가 반영되어 공유가 가능해졌습니다.",
        ]},
      ],
    },
    {
      id: 7,
      type: "GENERAL",
      pinned: false,
      title: "회원 약관 일부 개정 안내 (시행 2026.04.01)",
      summary: "개인정보 처리방침과 거래 분쟁 조정 절차 일부가 개정되었습니다.",
      author: "법무팀",
      createdAt: new Date(now - 32 * DAY).toISOString(),
      viewCount: 248,
      isNew: false,
      body: [
        { type: "p", text: "회원 약관 일부가 다음과 같이 개정되어 안내드립니다." },
        { type: "list", items: [
          "제 12조(분쟁 처리): 분쟁 조정 위원회 명칭이 '거래 조정 위원회'로 변경됩니다.",
          "제 18조(개인정보 보관 기간): 거래 완료일 기준 5년에서 3년으로 단축됩니다.",
          "그 외 자구 표현 일부가 수정되었습니다.",
        ]},
        { type: "p", text: "개정 약관 전문은 마이페이지 > 약관 및 정책에서 확인하실 수 있습니다." },
      ],
    },
    {
      id: 6,
      type: "EVENT",
      pinned: false,
      title: "친구 초대하고 매너 온도 올리기",
      summary: "친구가 가입 후 첫 거래를 하면 두 분 모두 +1°C를 받습니다.",
      author: "운영팀",
      createdAt: new Date(now - 45 * DAY).toISOString(),
      viewCount: 612,
      isNew: false,
      body: [
        { type: "p", text: "친구를 초대하고 함께 따뜻한 거래를 만들어보세요." },
        { type: "list", items: [
          "마이페이지 > 친구 초대에서 내 초대 링크를 복사합니다.",
          "친구가 해당 링크로 가입 후 첫 거래를 완료하면 양쪽 모두 +1°C를 받습니다.",
          "초대 가능 인원에 제한은 없으나, 최대 +10°C까지만 누적 적용됩니다.",
        ]},
      ],
    },
    {
      id: 5,
      type: "GENERAL",
      pinned: false,
      title: "서비스 점검 안내 (2026.03.15 02:00 ~ 04:00)",
      summary: "DB 정기 점검으로 일부 기능이 일시 제한됩니다.",
      author: "운영팀",
      createdAt: new Date(now - 68 * DAY).toISOString(),
      viewCount: 156,
      isNew: false,
      body: [
        { type: "p", text: "안정적인 서비스 제공을 위한 정기 점검을 다음과 같이 진행합니다." },
        { type: "list", items: [
          "일시: 2026년 3월 15일(일) 02:00 ~ 04:00 (2시간)",
          "영향: 글 작성, 입찰, 결제 등 쓰기 기능 일시 중단",
          "조회 기능은 정상적으로 이용 가능합니다.",
        ]},
        { type: "p", text: "이용에 불편을 드려 죄송합니다." },
      ],
    },
  ];

  function getNoticeById(id) {
    const n = NOTICES.find((x) => String(x.id) === String(id));
    return n || NOTICES[0];
  }

  function formatNoticeDate(iso) {
    const d = new Date(iso);
    const pad = (n) => (n < 10 ? "0" + n : "" + n);
    return `${d.getFullYear()}.${pad(d.getMonth() + 1)}.${pad(d.getDate())}`;
  }

  Object.assign(window, { NOTICES, NOTICE_TYPES, getNoticeById, formatNoticeDate });
})();
