# Sprint W-C 구현 스펙 — 지갑 eager 생성 전환 (lazy 생성/INSERT IGNORE 제거)

## 목표
- **근본 목적**: 지갑 lazy 생성(`INSERT IGNORE`)에서 발생하던 **S락 승격(lock upgrade) 데드락**을 구조적으로 제거한다.
- **도메인 불변식 확립**: "회원이 존재하면 지갑도 반드시 존재한다(member ⇒ wallet, 1:1)".
- **수단**: 회원 생성 경로에서 지갑을 함께 생성(eager) + 기존 회원 Flyway 백필 + 런타임 `ensureWallet`/`INSERT IGNORE` 전면 제거.
- **유지**: 두 지갑 동시 X락(`FOR UPDATE`) 정산 경로의 `lockWalletsInOrder`(member_id 오름차순)는 **그대로 유지**한다 — eager 생성은 S락만 없앨 뿐, X-X 교차 데드락은 순서 통일로 계속 막아야 한다.
- 관련 R##: R20(보관 성립), R22(환불), 정산 정합성 — 잔액 이동 로직 자체는 변경 없음. 이번 작업은 **지갑 존재 보장 + 데드락 원인 제거**에 한정.
- 기술 스택 제약: MyBatis (JPA 금지), Flyway (Liquibase 금지), Testcontainers MySQL (H2 금지).

## 배경 (왜 이 작업인가)
현재 `WalletService`는 충전/조회/정산 시점에 지갑이 없으면 `insertIfAbsent`(=`INSERT IGNORE`)로 lazy 생성한다. 이미 존재하는 행에 `INSERT IGNORE`가 실행되면 중복 검사 중 **S락**이 잡히고, 정산(`settleTrade`)에서 두 지갑을 X락으로 승격할 때 양쪽 트랜잭션이 S락을 공존시킨 채 승격을 시도해 **lock upgrade deadlock**이 발생했다. 임시로 `ensureWalletsInOrder`(INSERT 순서 정렬) + `ensureWallet` 내 존재 선확인(스킵)으로 막아 두었으나, `INSERT IGNORE` 구조적 함정과 "락 순서 규칙을 개발자가 계속 지켜야 하는" 암묵적 컨벤션 의존이 남아 있다. 이를 **회원가입 시 eager 생성**이라는 도메인적으로 옳은 방식으로 대체한다.

---

## 태스크 목록

### T01: 기존 회원 지갑 백필 마이그레이션
**레이어**: DB / Flyway
**파일 경로**: `src/main/resources/db/migration/V10__backfill_wallet.sql`
**구현 내용**:
- 지갑이 없는 모든 기존 회원(`V2__seed_admin.sql`로 시드된 admin 포함)에 대해 잔액 0 지갑을 생성한다.
```sql
INSERT INTO wallet (member_id, available, held, version)
SELECT m.member_id, 0, 0, 0
FROM member m
WHERE NOT EXISTS (
    SELECT 1 FROM wallet w WHERE w.member_id = m.member_id
);
```
**완료 기준**:
  - [ ] `./gradlew flywayInfo` 에서 V10 인식
  - [ ] 마이그레이션 후 `member` 행 수 == `wallet` 행 수
  - [ ] 멱등성: 재실행해도(이미 백필됨) 신규 INSERT 0건 (`NOT EXISTS` 보장)

---

### T02: 지갑 생성 전용 Mapper 메서드 추가 (INSERT IGNORE 제거)
**레이어**: Repository (단순 도메인 wallet)
**파일 경로**: `src/main/java/com/ssafy/nanum/wallet/repository/WalletMapper.java`, `src/main/resources/mapper/wallet/WalletMapper.xml`
**구현 내용**:
- `insertIfAbsent`(=`INSERT IGNORE`)를 **제거**하고, 신규 회원 생성 시점에만 호출되는 일반 INSERT `insertWallet`를 추가한다.
```java
int insertWallet(@Param("memberId") Long memberId);
```
```xml
<insert id="insertWallet">
    INSERT INTO wallet (member_id, available, held, version)
    VALUES (#{memberId}, 0, 0, 0)
</insert>
```
**주의**: `INSERT IGNORE` 가 아닌 일반 `INSERT`. 회원 생성과 같은 트랜잭션에서 1회만 실행되므로 중복 위험 없음(member PK 유일 → wallet PK도 유일). 만약 중복이면 즉시 예외로 드러나는 게 정상(불변식 위반 감지).
**완료 기준**:
  - [ ] `insertIfAbsent` 및 XML `<insert id="insertIfAbsent">` 완전 삭제
  - [ ] `INSERT IGNORE` 가 wallet 도메인 어디에도 남아있지 않음 (grep `INSERT IGNORE` → 0건)

---

### T03: 회원 생성 시 지갑 eager 생성
**레이어**: Service (member → wallet, Service-to-Service 호출)
**파일 경로**: `src/main/java/com/ssafy/nanum/member/service/MemberService.java`
**구현 내용**:
- `MemberService.create(...)` 가 회원 INSERT 직후, **같은 트랜잭션 안에서** 지갑을 생성하도록 `WalletService`에 신설할 `createWallet(memberId)`를 호출한다.
- 회원 생성의 **단일 길목**이므로 여기에 두면 회원가입(`AuthService.signup`)·관리자 생성 등 모든 코드 경로가 지갑을 보장받는다.
```java
@Transactional
public Member create(String email, String encodedPassword, String nickname) {
    // ...중복 검증 동일...
    Member member = Member.createUser(email, encodedPassword, nickname);
    memberMapper.insert(member);
    walletService.createWallet(member.getMemberId()); // 같은 트랜잭션에서 지갑 보장
    return member;
}
```
**의존성**: `MemberService → WalletService` (단방향). `WalletService`는 `member`를 의존하지 않으므로 순환 없음. 생성자 주입에 `WalletService` 추가.
**비즈니스 규칙**: 도메인 불변식 — member ⇒ wallet.
**완료 기준**:
  - [ ] 신규 회원 가입(`POST /api/auth/signup`) 직후 wallet 1건 존재
  - [ ] member 생성 트랜잭션 롤백 시 wallet도 함께 롤백(원자성)
  - [ ] `MemberService` 단위/통합 테스트 그린

---

### T04: WalletService에서 lazy 생성 제거 + createWallet 신설
**레이어**: Service (wallet)
**파일 경로**: `src/main/java/com/ssafy/nanum/wallet/service/WalletService.java`
**구현 내용**:
1. **신설**: `createWallet(Long memberId)` — `walletMapper.insertWallet(memberId)` 1회 호출. `@Transactional`(쓰기). 회원 생성 트랜잭션에 합류.
2. **제거**: `ensureWallet`, `ensureWalletsInOrder`, `insertIfAbsent` 호출 전부 삭제.
3. `deposit`/`hold`/`release` 의 `ensureWallet(memberId)` 호출 삭제 — 지갑은 항상 존재(불변식). 없으면 `findByMemberIdForUpdate` 의 `orElseThrow(WALLET_NOT_FOUND)` 가 정상적으로 위반을 드러냄.
4. `settleTrade`: `ensureWalletsInOrder(...)` 호출 삭제. **`lockWalletsInOrder(buyerId, sellerId)` 는 유지** (X락 순서 통일로 X-X 교차 데드락 방지).
5. `getWalletOrCreate` → 생성 책임 제거. `getBalance`/`listLedger` 등 조회 경로는 `getWallet`(없으면 `WALLET_NOT_FOUND`)으로 대체. `getWalletOrCreate` 의 모든 호출처를 `getWallet`/`getBalance` 로 교체 후 메서드 삭제.
**수정 후 settleTrade 예시**:
```java
@Transactional
public void settleTrade(Long buyerId, Long sellerId, Long amount, Long tradeId) {
    validateAmount(amount);
    // 두 지갑 X락은 항상 member_id 오름차순 — X-X 교차 데드락 방지 (eager 생성으로 S락 원인은 이미 제거됨)
    lockWalletsInOrder(buyerId, sellerId);
    ensureUpdated(walletMapper.settleToSeller(buyerId, sellerId, amount));
    insertLedger(buyerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
    insertLedger(sellerId, PointLedger.Type.SETTLE, amount, "TRADE", tradeId);
}
```
**완료 기준**:
  - [ ] `ensureWallet`/`ensureWalletsInOrder`/`insertIfAbsent`/`getWalletOrCreate` 잔재 0건
  - [ ] `lockWalletsInOrder`/`lockWallet` 유지
  - [ ] `getWalletOrCreate` 호출처(예: `WalletService.getBalance`, `WalletChargeService`, 테스트) 모두 교체 완료, 컴파일 그린

---

### T05: getWalletOrCreate 호출처 정리
**레이어**: Service / Test (영향 범위 추적)
**파일 경로**: (Codex가 grep으로 확정) `getWalletOrCreate` 참조 전부
**구현 내용**:
- `getBalance`는 `getWallet` 기반으로 단순화(생성 안 함).
- `WalletChargeService` 등 충전 경로가 `getWalletOrCreate`에 의존하면 `getWallet`으로 교체 (충전 대상 회원은 이미 가입자 → 지갑 보장).
- 충전 webhook/recovery 경로도 동일.
**완료 기준**:
  - [ ] `grep -r getWalletOrCreate` → 0건
  - [ ] 충전 흐름 통합 테스트(`WalletChargeIntegrationTest`) 그린

---

### T06: 동시성 회귀 테스트 갱신
**레이어**: Test
**파일 경로**: `src/test/java/com/ssafy/nanum/wallet/WalletConcurrencyTest.java`
**구현 내용**:
- `newMemberWithWallet` 헬퍼에서 `walletService.getWalletOrCreate(...)` 호출 **삭제** — `memberService.create(...)` 만으로 지갑이 eager 생성되므로 불필요. 잔액 세팅 `UPDATE` 는 유지.
- `settleTrade_거래방향이_엇갈려도_데드락이_없다()` 테스트는 **유지** — eager 생성 후에도 X락 순서 통일이 데드락 0을 보장하는지 검증(회귀 방지의 핵심).
- (선택) eager 생성 검증 테스트 추가: `memberService.create` 직후 `walletMapper.findByMemberId(id).isPresent()` == true.
**완료 기준**:
  - [ ] `settleTrade_거래방향이_엇갈려도_데드락이_없다` deadlocks == 0 (그린)
  - [ ] 헬퍼에서 명시적 지갑 생성 제거 후에도 전체 테스트 그린
  - [ ] (추가 시) eager 생성 단언 테스트 그린

---

## Mapper XML 대상 SQL 목록
- `insertWallet` (신규, 일반 INSERT) — T02
- `insertIfAbsent` (`INSERT IGNORE`) — **삭제** — T02
- (변경 없음) `findByMemberId`, `findByMemberIdForUpdate`, `deposit`, `deduct`, `restore`, `settleToSeller`

## DB 마이그레이션
- `V10__backfill_wallet.sql` (신규) — T01. **[설계 결정 필요] 없음** (순수 백필, 파괴적 변경 아님). 단 운영 적용 전 `member`/`wallet` 카운트 일치 검증 권장.

## 주의사항 (함정 포인트 · CLAUDE.md §14 기준)
- **충전형 지갑 전환(Sprint W)**: 실제 잔액 이동은 `WalletService` 책임 — 본 작업은 잔액 이동 로직을 건드리지 않는다. `settleToSeller`/`deduct`/`restore` SQL 변경 금지.
- **다중 지갑 락 순서**: 정산 시 `member_id` 오름차순 고정(`lockWalletsInOrder`)은 데드락 방지의 핵심 규칙 — eager 전환 후에도 **반드시 유지**. 제거하면 X-X 교차 데드락이 재발한다.
- **도메인 간 호출**: `MemberService`가 `WalletMapper`를 직접 호출하지 말 것 — 반드시 `WalletService.createWallet`을 통한다(CLAUDE.md §10 금지패턴②).
- **트랜잭션 원자성**: 회원 생성과 지갑 생성은 같은 `@Transactional` 경계 안에 있어야 한다(회원만 생성되고 지갑이 누락되는 부분 실패 금지).
- **Testcontainers**: 락/데드락 검증은 실제 MySQL에서만 유효 — H2 금지.

## 완료 후 동기화 (DoD)
- [ ] `docs/구현_체크리스트.md` Sprint W 항목에 W-C(eager 전환) 추가/체크
- [ ] `docs_taesun/구현_체크리스트_최태선.md` 동기화
- [ ] `docs/code-graph.md` wallet 앵커 갱신 (lazy 생성 → eager 생성, member→wallet 호출 엣지 추가)
- [ ] `./gradlew test --tests "com.ssafy.nanum.wallet.*"` 그린
