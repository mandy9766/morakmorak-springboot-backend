# Nanum 프로젝트 초기 세팅 가이드

이 문서는 팀원이 로컬 PC에서 현재 프로젝트와 같은 개발 환경을 시작하기 위한 안내서입니다.

## 필요한 프로그램

- Git
- Docker Desktop
- Java 17
- IntelliJ IDEA 또는 원하는 IDE


## 현재 프로젝트 참고 사항

- 기본 서버 포트는 `8081`입니다.
- 개발 DB는 Docker MySQL `localhost:3307/nanum`입니다.
- 테스트는 기본적으로 H2를 사용합니다.
- DB 스키마는 Flyway SQL 파일로 관리합니다.
- `V1__init_schema.sql`은 ERD 문서의 최종 실행 순서대로 작성되어 있습니다.
- `NanumApplication`에는 `@SpringBootApplication`, `@EnableScheduling`, `@MapperScan("com.ssafy.nanum")`이 적용되어 있습니다.
- MyBatis mapper가 아직 없으면 실행 로그에 `No MyBatis mapper was found` 경고가 나올 수 있습니다. 현재 단계에서는 정상입니다.
- 개인별 작업 체크리스트는 `docs/team/이름.md` 형태로 나눠 관리하는 것을 권장합니다.

## 로컬 실행 환경변수

프로젝트 실행에 필요한 로컬 환경값은 `.env`로 관리합니다. 각자 로컬의 `.env`에 실제 값을 채워 실행하세요.

```bash
./gradlew bootRun
```

토스페이먼츠를 실제로 연동할 때는 `.env`에서 아래 값을 설정합니다.

```text
APP_PG_PROVIDER=toss
APP_PG_SECRET_KEY=토스_시크릿_키
APP_PG_CLIENT_KEY=토스_클라이언트_키
APP_PG_BASE_URL=https://api.tosspayments.com
```

`APP_PG_PROVIDER=toss` 상태에서 `APP_PG_SECRET_KEY` 또는 `APP_PG_CLIENT_KEY`가 비어 있으면 애플리케이션 시작 시점에 실패합니다.

## Flyway와 DB 스키마

테이블은 직접 MySQL에 수동 생성하지 않습니다.

스키마 SQL 파일:

```text
src/main/resources/db/migration/V1__init_schema.sql
```

Spring 실행 시 Flyway가 이 파일을 자동으로 실행해서 DB 테이블을 생성합니다.

현재 생성되는 주요 테이블:

```text
member
post
post_image
post_favorite
donation_candidate
auction
bid
trade
chat_room
chat_room_read
message
payment
temperature_history
thanks_message
notification
report
notice
```

Flyway 실행 이력은 DB의 `flyway_schema_history` 테이블에 저장됩니다.


## 테스트 실행

기본 테스트는 Docker MySQL이 아니라 H2 인메모리 DB를 사용합니다.

테스트 설정 파일:

```text
src/test/resources/application-test.yaml
```

현재 테스트 DB:

```text
jdbc:h2:mem:nanum_test
```

이유:

- `./gradlew build`가 Docker 실행 여부와 무관하게 통과해야 함
- 팀원 PC의 로컬 DB 상태에 영향을 받지 않아야 함
- 테스트 실행 후 데이터가 남지 않아야 함
