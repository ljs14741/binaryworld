# binary 코딩 표준

> binaryworld.kr 사이트 9개 저장소(binaryworld·binary_game·binary_vote·binary_food·binary_quiz·binary_face·binary_map·binary_wedding·binary_star)가 같이 따르는 규칙. **정본은 이 파일 하나.**
> 목표: 처음 보는 사람(사장·새 개발자·Claude)이 10분 안에 "어디에 뭐가 있고 어떻게 고치는지" 안다.
> 우선순위: 사람이 읽기 쉬움 > 짧음 > 멋짐. 이 문서보다 길게 설명해야 하는 코드는 코드가 잘못된 것.
> 적용: **새로 쓰는 코드는 바로, 기존 코드는 그 파일을 고칠 때.** 정리만을 위한 대수술은 하지 않음.

---

## 1. 모든 저장소 공통

- 저장소 맨 위에는 `README.md` 하나. 틀은 6장. 처음 보는 사람은 README 의 **폴더 지도**만 보고 기능을 찾을 수 있어야 함
- 비밀값(비밀번호·API 키·토큰·OAuth secret)은 **git 에 절대 올리지 않음** (저장소가 공개라 올리는 순간 전 세계 공개, 지워도 기록에 남음)
  - 운영: 서버 `/home/binary/binaryworld/infra/.env` (권한 600, git 아님) → docker-compose 가 `${이름}` 으로 넘김 → 코드는 환경변수로 읽음 (Spring `${KAKAO_REST_KEY}`, Next `process.env.KAKAO_REST_KEY`)
  - 로컬: 각 저장소 `.env.local` (gitignore). 저장소엔 이름만 적은 `.env.example`
  - 커밋 전 `~/.config/git/hooks/pre-commit` 이 비밀값처럼 보이는 줄을 막음. 진짜 비밀값이 아닐 때만 `--no-verify`
  - 실수로 올렸으면 커밋을 지우는 게 아니라 **그 키를 재발급**
- 커밋 하나 = 기능(또는 정리) 하나. 정리 커밋과 기능 커밋은 섞지 않음
- 지운 코드는 git 에 남음. **주석으로 남겨 두지 말고 지움**

---

## 2. 자바 (Spring Boot + Thymeleaf)

### 2.1 패키지 구조 — **계층별**로 정함

```
com.example.{사이트}
├── controller/   주소(URL) 받는 곳. 얇게
├── service/      일 하는 곳 (계산·검증·저장 순서)
├── repository/   DB 읽고 쓰기 (JPA)
├── entity/       DB 테이블과 1:1 + 테이블 칸에 저장되는 enum
├── dto/          화면·API 로 오가는 데이터 (record)
├── config/       Spring 설정·필터·보안, 로그인·세션·쿠키 도우미
└── {사이트}Application.java
```

**왜 계층별인가** (기능별 `guestbook/`, `vote/` 대신)
1. 사이트가 작음: food 25개·quiz 23개 클래스. 기능별로 나누면 폴더당 2~3개라 오히려 찾기 어려움
2. 7개 사이트가 이미 이 모양이고, 사장이 처음 잡은 MVC 와 같음 → 바꾸는 비용만 큼
3. 7개 사이트가 같은 모양이라 한 곳을 알면 나머지도 앎

**예외 — 큰 기능은 계층 안에 하위 폴더**: 한 기능이 서비스 5개를 넘으면 `service/{기능}/` 으로 묶음. 이미 있는 좋은 예: game `service/smash/` (9개)
**`common/`·`util/`·`support/` 같은 "아무거나 서랍" 폴더는 만들지 않음.** 설정이면 `config/`, 일이면 `service/`
**DB 에 저장 안 되는 값 목록(enum·record)** 은 `entity/` 가 아니라 쓰는 쪽(`service/`)에 둠. `@ControllerAdvice` 는 `controller/`

### 2.2 계층마다 할 일

| 계층 | 한다 | 안 한다 |
|---|---|---|
| controller | 요청 받기 → 서비스 한 번 부르기 → 화면 이름/응답 돌려주기 | 계산·정렬·색 목록 만들기 (예: vote `viewVoteResults` 의 승자 계산 → 서비스로) |
| service | 검증·계산·여러 저장의 순서, `@Transactional` | HTTP(쿠키·요청 객체) 다루기는 최소로 |
| repository | 쿼리 | 비즈니스 판단 |

컨트롤러 메서드는 **15줄 안**을 목표로.

### 2.3 엔티티 ↔ DTO 경계

- **엔티티는 컨트롤러 밖(JSON 응답)으로 내보내지 않음.** API 응답은 DTO. Thymeleaf 화면에 엔티티를 넘기는 건 허용 (지금 방식, 읽기 전용으로만)
- 새 DTO 는 **Java `record`** (map 방식). 짧고, 바뀌지 않고, Lombok 필요 없음
  ```java
  // 방명록 글 쓰기 요청
  public record GuestbookRequest(String nickname, String content, String password) {}
  ```
- 이름: 들어오는 건 `~Request`, 나가는 건 `~Response`. 기존 `~DTO` 는 그대로 둠 (손댈 때 바꿔도 되고 안 바꿔도 됨)
- 엔티티는 지금처럼 Lombok `@Getter @Builder @NoArgsConstructor @AllArgsConstructor`. `@Setter` 는 꼭 필요한 칸만 (CLAUDE.md 예시에서 바뀌는 점, 7장)

### 2.4 데이터 접근 — **JPA 하나가 기본**

위에서부터 순서대로 쓰고, 아래로 내려갈 때는 **클래스 맨 위에 이유 한 줄**:

1. **JPA 메서드 이름 쿼리** `findByPageNameAndDate(...)` — 거의 다 이걸로
2. **`@Query` (JPQL)** — 이름이 너무 길어지거나 조인이 필요할 때
3. **`@Query(nativeQuery = true)`** — MySQL 전용 기능이 필요할 때만
4. **JdbcTemplate** — 엔티티 없는 집계·순위 SQL (예: game 스매시 순위). 같은 기능 안에서는 섞지 않음
5. **MyBatis 는 쓰지 않음** (지금 0건. 두 가지를 같이 배우게 만들 이유 없음)

DB 모양 바꾸기:
- 자바 7개 사이트 모두 **`ddl-auto: validate`** (앱이 켜질 때 엔티티와 테이블을 비교만 함. 다르면 **앱이 안 켜짐 = 사이트 다운**). `update`·`create` 는 운영에서 금지
- 테이블·칸 변경 순서
  1. `src/main/resources/db/{날짜}_{내용}.sql` 로 SQL 을 남김: `2026-12-13_vote_add_deadline.sql`
  2. 엔티티를 그 SQL 에 맞게 고침
  3. **배포 전에** 운영 DB 에 SQL 을 손으로 실행 (새 칸은 NULL 허용 또는 기본값으로 → 옛 코드도 계속 돎)
  4. 배포
- 공용 테이블(bitcoin `Guestbook`·`daily_visitors`·`total_visitors`)은 6개 사이트 엔티티를 같은 커밋 메시지로 같이 고침
- 앱이 켜질 때 ALTER TABLE 하는 코드(옛 map `MapSchemaPatch` 류) 금지
- 테스트는 운영 DB 에 붙지 않음: `src/test/resources/application.yml` 이 H2 메모리 DB 를 씀 (`@SpringBootTest` 가 켜지는지만 봄)

### 2.5 이름

| 무엇 | 규칙 | 예 |
|---|---|---|
| 클래스 | PascalCase, 명사 | `VoteService`, `GameScore` |
| 메서드 | camelCase, **동사로 시작** | `countVisit()`, `findTodayVisitors()` |
| 불린 | `is/has/can` | `hasVisitedToday()` |
| 상수 | UPPER_SNAKE | `MAX_NICKNAME_LENGTH` |
| 새 DB 테이블·칸 | 단수 snake_case, `@Table`·`@Column` 으로 **명시** | `@Table(name = "game_score")` |
| 템플릿·정적 파일 | 소문자 케밥 | `vote-list.html`, `horse-race.js` |
| 새 URL | 소문자 케밥 | `/vote/check-password` |
| 로그 문구 | 한글 | `log.warn("투표 없음 id={}", id)` |

- 약어도 단어처럼: `RequestUpbitUrl` ✗ → `UpbitClient` ✓
- **기존 테이블·URL 이름은 바꾸지 않음** (데이터·검색 유입이 걸려 있음). 대문자 `Guestbook` 테이블처럼 이상한 건 엔티티에 `@Table(name = "Guestbook")` 으로 드러내기만
- `@Entity(name = "...")` 로 테이블 이름 정하지 않음 → `@Table(name = "...")`

### 2.6 크기 상한 (넘으면 "나눌 때가 됐다" 신호)

| 대상 | 상한 |
|---|---|
| 자바 클래스 | 300줄 |
| 메서드 | 40줄 (화면 한 번에 보이는 정도) |
| 템플릿 html | 300줄 |
| JS·TS·TSX 파일 | 500줄 |
| CSS 파일 | 800줄 |

기존 큰 파일은 **기능 때문에 그 파일을 고칠 때** 한 덩어리씩 떼어 냄.

### 2.7 파일 안 순서 (위에서 아래로 읽히게)

```
상수 → 필드(의존성) → 생성자 → 공개 메서드(호출되는 순서대로) → 비공개 도우미
```
공개 메서드 바로 아래에 그 메서드가 쓰는 비공개 메서드를 두어도 됨 (같이 읽히는 게 우선).

### 2.8 템플릿·정적 파일

```
src/main/resources/
├── templates/
│   ├── fragments/head.html   광고·GA·폰트·공용 header/footer (모든 페이지가 th:replace 로 씀)
│   ├── {기능}/...            화면이 3개 넘는 기능은 폴더
│   └── error/                오류 화면
├── static/{css,js,img}/      파일 이름 = 템플릿 이름 (vote-list.html ↔ css/vote-list.css)
└── db/                       DB 변경 SQL
```
- `<head>` 를 페이지마다 복사하지 않음 → `fragments/head.html` 하나 (GA·광고 ID 를 한 곳에서)
- 공용 디자인: 서비스 화면은 `binaryworld.kr/common/service.css·service.js` 를 기본으로. 게임 플레이 화면·map 은 예외
- binaryworld `static/common/` 의 header·footer·legal·guestbook CSS 는 **만들어진 결과물**. 원본 `src/main/tailwind/` 을 고치고 `npm run build:common`

### 2.9 사이트 사이 복사본

방명록·방문자 클래스는 6개 사이트에 **같은 내용으로** 복사돼 있음 (같은 DB 테이블을 씀).
- 복사본 맨 위에 `// 공용 복사본: binaryworld·game·vote·food·quiz·face 6곳 같이 고침` 한 줄
- 하나를 고치면 6곳 모두 같은 커밋 메시지로. 6곳이 같은지 diff 로 확인
- 새 공용 기능은 복사하지 말고 binaryworld 한 곳에 두고 다른 사이트는 `binaryworld.kr/common/*.js` 로 부름 (방명록 JS 가 이미 이 방식)

---

## 3. 주석

**사장 원칙: 간결하게, 이게 뭐 하는 건지(왜)만. 코드가 말하는 건 주석으로 반복하지 않음.**
한글, 음슴체(`~함`, `~임`).

### 3.1 쓰는 곳

| 어디 | 무엇을 | 예 |
|---|---|---|
| 클래스 맨 위 | 한 줄: 이 클래스가 하는 일. 고칠 때 주의할 게 있으면 한 줄 더 | 아래 좋은 예 1 |
| 공개 메서드 위 | 이름만으로 모자랄 때만 한 줄 | `// 오늘 처음 온 사람만 셈 (봇·쿠키 있는 사람 제외)` |
| 순서가 중요한 흐름 | **번호 붙여 단계별로** (배포·결제·검증·여러 단계 저장) | 아래 좋은 예 2 |
| 이상해 보이는 코드 | 왜 이렇게 했는지 | `// 리눅스 MySQL 은 대소문자 구분이라 Guestbook 그대로 씀` |
| 숫자 | 상수 이름으로 안 되면 단위·근거 | `// 1년 (초)` |

### 3.2 쓰지 않는 것 (금지)

1. 코드를 그대로 읽어 주는 주석 — `// 글 삭제` 위에 `delete()`
2. 주석 처리된 옛 코드 — git 에 있음. 지움
3. 날짜·작업 일지·"되돌렸다"·"사용자 결정 2026-09-19"·"Claude 가 고침" — git 커밋 메시지 몫
4. 설계 일기 — "앞선 판들은 물총으로…" 같은 기획 배경은 기획서(회사 폴더)로
5. 저장소에 없는 문서 가리키기 — "(규격 8-17)", "docs/plans/x.md"
6. 장식선 `/* ---------- HUD ---------- */` — 필요하면 파일을 나눔. 꼭 쓰면 `// ── HUD` 한 줄 형식만
7. 영어 주석·한영 섞기 (라이브러리 이름·고유명사는 예외)

### 3.3 TODO

- 형식: `// TODO(2026-12-31): 무엇을 — 왜 아직 안 했나` (날짜 = 이때까지 처리)
- 날짜 지난 TODO 는 주석 정리 때 처리하거나 지움
- 저장소당 5개 넘기지 않음 (지금 9개 저장소 모두 0개)

### 3.4 나쁜 예 → 좋은 예 (우리 코드)

**나쁜 예** — face `FaceEvaluateService` (2026-12 정리 전)
```java
// 계산된 금액을 사용해 DB의 잔액을 업데이트하는 메서드
public void updateRemainingBalance(BigDecimal usageCost) {
    ...
    // 로그로 현재 상태 출력
    log.info("Current Balance: {}", currentBalance);
    // 변경된 값 설정
    faceEvaluate.setRemainingBalance(newBalance);
    // 변경 사항 저장
    faceEvaluateRepository.save(faceEvaluate);
```
**좋은 예** — 같은 코드
```java
// OpenAI 사용료만큼 남은 잔액을 깎음 (잔액 행은 하나뿐)
public void updateRemainingBalance(BigDecimal usageCost) {
    ...
    log.info("잔액 {} → {} (사용 {})", currentBalance, newBalance, usageCost);
    faceEvaluate.setRemainingBalance(newBalance);
    faceEvaluateRepository.save(faceEvaluate);
```

**좋은 예 1** — binaryworld `GuestbookPassword` (모범)
```java
/**
 * 방명록 삭제용 비밀번호를 해시로 저장하고 확인함.
 * 6개 서비스가 같은 guestbook 테이블을 쓰니 형식을 똑같이 맞춰야 함
 */
```
→ 무엇 + 고칠 때 주의. 두 줄로 끝.

**좋은 예 2** — 순서가 중요한 흐름은 번호로 (형식 예시, 단계 내용은 가상)
```java
// 투표 한 표 저장
public void submit(Long voteId, List<Long> options, String voterId) {
    // 1. 마감·중복 투표 허용 여부 확인
    // 2. 이미 투표한 사람이면 이전 표 지움
    // 3. 새 표 저장
}
```

**나쁜 예** — game `roulette.js` 맨 위 25줄 설계 일기 → **좋은 예**
```js
/*
 * 물풍선 룰렛: 차례마다 펌프 3번, 터지면 그 사람이 벌칙.
 * 터질 지점은 그리기 코드가 읽지 않음. 풍선은 크기·흔들림만 보고 그림
 */
```

---

## 4. 정리 잘하는 개발자의 습관 (우리 규모 핵심만)

1. **메서드는 한 가지 일만.** "그리고" 가 들어가는 이름(`saveAndNotify`)이면 나눔
2. **이름으로 설명.** 주석이 필요하면 먼저 이름을 바꿀 수 있는지 봄 (`check()` → `isPasswordCorrect()`)
3. **매직 넘버는 상수로.** `60 * 60 * 24 * 365` → `VOTE_COOKIE_MAX_AGE_SECONDS`
4. **위에서 아래로 읽히게.** 큰 흐름 메서드가 위, 세부 도우미가 아래
5. **일찍 돌려보내기.** `if (봇) return;` 을 맨 위에 두고 본문은 들여쓰기 한 단계로
6. **고친 김에 하나만 더.** 기능 고치러 들어간 파일에서 이 표준에 어긋난 것 하나만 같이 정리 (전부 다 하지 않음)
7. **안 쓰면 지움.** 클래스·CSS·의존성·설정. "나중에 쓸지도" 는 git 이 기억함

---

## 5. Next.js (wedding·star)

```
app/
├── (화면)/page.tsx          주소 = 폴더. 화면 전용 부품은 app/{화면}/_components/
├── api/{기능}/route.ts      외부·JS 에서 부르는 API
└── actions/{기능}.ts        서버 액션 ("use server"), 기능별 파일
components/                  여러 화면이 같이 쓰는 부품 (PascalCase.tsx)
lib/                         DB·계산·도우미 (camelCase.ts), 클라이언트에서 쓰면 안 되는 건 server 전용으로
prisma/                      스키마·마이그레이션 (DB 변경은 항상 마이그레이션)
tests/                       vitest
```
- 서버 쪽 코드는 **한 저장소에서 한 방식을 주로**: 폼 제출 = 서버 액션, 실시간·외부 호출 = API route. 같은 기능을 두 방식으로 만들지 않음
- 서버 액션 파일 하나에 기능 하나 (wedding `actions.ts` 839줄 → `actions/invitation.ts`·`guestbook.ts`·`review.ts`)
- `any` 쓰지 않음 (star 0곳이 기준). 공용 타입은 `lib/types.ts` 또는 그 기능 파일 안에
- 이름: 컴포넌트 `PascalCase.tsx`, 그 외 `camelCase.ts`, 폴더 소문자 케밥
- 크기 상한·주석·습관은 2.6·3·4장 그대로
- `lint`, (있으면) `test` 통과 후 커밋

---

## 6. 문서 (md 파일)

**저장소(공개 GitHub)에는 사람이 볼 문서만 둠.**

| 둔다 | 두지 않는다 → 회사 폴더 `/home/binary/company/` (git 아님) |
|---|---|
| `README.md` 1개 (아래 틀, 200줄 안) | Claude 용 "다음 세션 시작점"·작업 목록·회차 기록 |
| 꼭 필요할 때만 1개 더: DB 스키마 설명처럼 README 에 넣기엔 길고 **사람이 코드 고칠 때 보는** 것 → `docs/` 에 | 기획서·밸런스 메모·검토 기록·분석 |
| | 저장소별 `CLAUDE.md`·`AGENTS.md` — **만들지 않음.** 규칙은 이 표준 하나, 사이트 사정은 README 에. Claude 도 README 를 읽으면 됨 (같은 걸 두 번 쓰면 반드시 어긋남) |

**새 md 를 만들기 전 질문 3개** (하나라도 "아니오" 면 만들지 않음 / README 에 몇 줄로)
1. 6개월 뒤 **사람**이 이 코드를 고칠 때 이 글이 필요한가?
2. README 의 한 장으로 넣을 수 없을 만큼 긴가?
3. 코드가 바뀔 때 누가 이 글도 같이 고칠지 정해져 있나?

### README 표준 틀

```markdown
# {서비스 이름} ({저장소})
{한 줄: 무엇을 하는 사이트인지} · https://{주소}

## 실행
- 필요: Java 17 (또는 Node 22), 로컬 MySQL
- 설정: 환경변수 SPRING_DATASOURCE_URL 등 (값은 infra docker-compose.yml 참고, 여기 안 적음)
- `./gradlew bootRun` → http://localhost:8080

## 배포
master 에 push → Jenkins `binaryworld-{이름}` 잡이 이미지 빌드 → infra docker-compose 의 `{서비스}` 재시작.
push = 바로 실서비스 반영.

## 폴더 지도
| 기능 | 주소 | 코드 |
|---|---|---|
| 투표 목록 | `/` | controller/VoteController · templates/vote-list.html · css/vote-ui.css |
| 방명록 | `/api/guestbook` | 공용 복사본 (6곳 같이 고침) |

## 알아 둘 것
- (이 사이트만의 함정 3줄 이내: 공유 테이블, 만들어진 CSS, 두 Phaser 버전 등)

## 규칙
binary 코딩 표준: https://github.com/ljs14741/binaryworld/blob/master/CODING-STANDARD.md
```

---

## 7. 이 문서

- 위치: `binaryworld` 저장소 루트 `CODING-STANDARD.md` 하나. 다른 저장소는 README 맨 아래 링크만 둠 (사본을 두면 반드시 어긋남)
- 고칠 때: 이 파일을 고쳐 binaryworld 에 커밋 (`[binaryworld] 코딩 표준에 ~를 더한다.`). 이력은 git 에 남음
- 커밋 메시지: `[저장소] ~한다.` 한글, 끝에 마침표. 주석은 음슴체(`~함`), 커밋은 `~한다.`
