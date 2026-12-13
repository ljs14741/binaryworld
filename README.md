# 바이너리월드 메인 (binaryworld)
binaryworld.kr 첫 화면과 소개·문의·개인정보처리방침, 그리고 **모든 서브도메인이 같이 쓰는 공용 header·footer·방명록·오류 화면 CSS/JS** 를 서빙함. · https://binaryworld.kr

## 실행
- 필요: Java 17, 로컬 MySQL 의 `bitcoin` DB
- 설정: `SPRING_DATASOURCE_URL`·`SPRING_DATASOURCE_USERNAME`·`SPRING_DATASOURCE_PASSWORD`, 관리자 화면은 `ADMIN_SECRET` 환경변수 (값은 여기 안 적음. `application.yml` 기본값은 로컬 MySQL 이고 운영에서는 compose 환경변수가 덮어씀)
- `./gradlew bootRun` → http://localhost:8080
- 공용 CSS 다시 만들기: `npm install` 후 `npm run build:common` (아래 '알아 둘 것')

## 배포
master 에 push → Jenkins `binaryworld-main` 잡이 `./gradlew clean build -x test` 후 Dockerfile 로 이미지 빌드 → `/home/binary/binaryworld/infra/docker-compose.yml` 의 `binaryworld` 서비스(컨테이너 `binaryworld-app`, 호스트 8080) 재시작. **push = 바로 실서비스 반영.**
운영 비밀값은 서버 `/home/binary/binaryworld/infra/.env` → compose → 환경변수. 이 저장소의 `docker-compose.yml` 은 예전 서버용이라 운영에 안 씀.

## 폴더 지도
| 기능 | 주소 | 코드 |
|---|---|---|
| 첫 화면 (3D 장난감) | `/` | `controller/MainController` · `templates/main.html` · `css/home*.css` · `js/home-toys.js`·`tilt.js` |
| 소개·문의·개인정보처리방침 | `/about` `/contact` `/privacy-policy` | `templates/common/*.html` (다른 서브도메인의 같은 주소는 여기로 301) |
| 서버 구성 소개 | `/infra` | `templates/infra.html` |
| 방명록 API | `/api/guestbook` | `controller/GuestbookController` · `service/GuestbookService`·`GuestbookPassword` (공용 복사본) |
| 방명록 관리자 답변 | `/admin` | `controller/AdminController` · `templates/admin/` |
| 방문자 수 | `/api/visit/today` `/total` | `controller/VisitorController` · `service/VisitorService` (공용 복사본) |
| **공용 header·footer** | `binaryworld.kr/common/header.*` `footer.*` | `static/common/` (원본 CSS 는 `src/main/tailwind/`) |
| **공용 방명록 화면** | `binaryworld.kr/common/guestbook.*` | `static/common/guestbook.js` — 각 사이트의 `/api/guestbook` 을 부름 |
| **공용 서비스 디자인** | `binaryworld.kr/common/service.*` | `static/common/service.css`·`service.js` |
| **공용 오류 화면** | `binaryworld.kr/common/error*` | `static/common/error*.css`·`error.js` · `templates/error/` |

## 알아 둘 것
- DB 설정은 `ddl-auto: validate`: 엔티티와 테이블이 다르면 **앱이 안 켜짐**. 테이블·칸을 바꾸려면 `src/main/resources/db/{날짜}_{내용}.sql` 을 만들어 **배포 전에 DB 에 먼저 실행** (코딩 표준 2.4)
- `static/common/` 의 header·footer·legal·guestbook **CSS 는 Tailwind 로 만든 결과물**. 직접 고치지 말고 `src/main/tailwind/*.css` 를 고친 뒤 `npm run build:common`
- `static/common/` 을 바꾸면 **모든 서브도메인 화면이 같이 바뀜**. 사이트 앞 Cloudflare 가 CSS·JS 를 4시간 캐시하니 배포 직후엔 예전 파일이 섞여 보일 수 있음
- 방명록은 binaryworld·game·vote·food·quiz·face 6곳이 bitcoin DB 의 `Guestbook`(대문자) 테이블 하나를 같이 씀. 방명록·방문자 자바 클래스는 6곳에 같은 내용으로 복사돼 있어 **고칠 때 6곳을 같이 고침**. 예전 평문 비밀번호를 해시로 바꾸는 일은 이 저장소만 함

## 규칙
binary 코딩 표준: [CODING-STANDARD.md](CODING-STANDARD.md)
