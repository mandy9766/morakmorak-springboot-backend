/* mypage-app.jsx — S29 마이페이지 메인 (F04) */
const { useState } = React;
const { Avatar, TempMeter, StatStrip, MenuRow, BottomTabBar, MPI } = window;

function ProfileHero({ me, onEdit }) {
  return (
    <section className="profile-hero">
      <div className="profile-hero__top">
        <Avatar name={me.nickname} size="lg" />
        <div style={{ minWidth: 0, flex: 1 }}>
          <div className="profile-hero__name">{me.nickname}</div>
          <div className="profile-hero__meta">
            <span>{me.regionShort}</span>
            <span className="profile-hero__meta-dot" />
            <span>{me.email}</span>
          </div>
        </div>
        <button className="profile-hero__edit-btn" onClick={onEdit}>
          <MPI.Edit /> 프로필 수정
        </button>
      </div>
      <TempMeter value={me.temperature} delta={0.5} />
    </section>
  );
}

function App() {
  const [tweaks, setTweak] = useTweaks(window.TWEAK_DEFAULTS);
  const me = window.ME;
  const onEdit = () => { window.location.href = "EditProfile.html"; };

  const onTab = (key) => {
    if (key === "home") window.location.href = "Main.html";
    else if (key === "chat") window.location.href = "ChatRoomList.html";
    else if (key === "write") window.location.href = "TradeType.html";
  };

  return (
    <>
      <div className="shell shell--mypage">
        <ProfileHero me={me} onEdit={onEdit} />

        {tweaks.showStatStrip && (
          <StatStrip
            items={[
              { value: me.tradeCount, label: "거래 완료", onClick: () => window.location.href = "MyTrades.html" },
              { value: me.bidCount, label: "참여 경매", onClick: () => window.location.href = "MyBids.html" },
              { value: me.favoriteCount, label: "찜한 글", onClick: () => window.location.href = "MyFavorites.html" },
            ]}
          />
        )}

        {window.MENU_ITEMS.map((g) => (
          <section key={g.group} className="menu-group">
            <div className="menu-group__head">{g.group}</div>
            {g.items.map((it) => (
              <MenuRow
                key={it.id}
                label={it.label}
                count={it.count}
                badge={it.badge}
                danger={it.danger}
                href={it.id}
              />
            ))}
          </section>
        ))}

        <div style={{ padding: "20px", textAlign: "center", color: "var(--color-mute)", fontSize: 11.5 }}>
          가입일 {window.formatDate(me.joinedAt)} · 회원번호 #{me.memberId}
        </div>

        <BottomTabBar active="profile" onTab={onTab} loggedIn={true} />
      </div>

      <TweaksPanel title="Tweaks">
        <TweakSection label="구성">
          <TweakToggle
            label="활동 통계 스트립"
            value={tweaks.showStatStrip}
            onChange={(v) => setTweak("showStatStrip", v)}
          />
        </TweakSection>
      </TweaksPanel>
    </>
  );
}

ReactDOM.createRoot(document.getElementById("app")).render(<App />);
