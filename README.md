# 역삼언니 Backend

- Spring Boot 4.1 / Java 25 / Maven
- MyBatis / MySQL
- 세션 로그인 (Spring Session, MySQL에 저장)

## 구조
```
src/main/java/com/yeoksamunni
├─ member/        회원가입·로그인 (controller / service / dao / dto)
├─ auth/          이메일 인증번호 (발송, 확인, 한도)
├─ guest/         둘러보기(게스트) 로그인, AI 횟수 제한, 정리
├─ catalog/       매핑표 조회: 부위 → 필터 → 시술·가격
├─ face/          Python AI 서버 호출 (AiEngineClient), 얼굴 분석·보정, 관상
├─ report/        상담 리포트 CRUD (추천·추구미·요약은 AI 결과를 저장)
├─ chat/          리포트 챗봇, 피부과에서 물어볼 질문
├─ credit/        AI 크레딧 원장, 차감·환불
├─ gmskey/        내 GMS 키 (메모리에만 보관, 크레딧 대신 사용)
├─ payment/       크레딧 충전 (토스 테스트 결제)
├─ schedule/      시술 캘린더
├─ post/          수다방 게시판과 댓글, 발표 질문함
├─ recommend/     예전 추천 규칙 (리포트는 이제 AI 레포의 recommend.py 결과를 씀)
├─ health/        서버 상태 확인
└─ common/        config(WebConfig), interceptor(LoginInterceptor), exception
src/main/resources
├─ application.yml
├─ schema.sql     실행 시 테이블 자동 생성
├─ data.sql       매핑표 기초 데이터 (노션 매핑표 기준, 실행마다 덮어씀)
└─ mapper/        MyBatis XML
postman/          API 테스트 컬렉션
docs/AUTH.md      로그인 구조, JWT 전환 방법
```

## API
| Method | URL | 설명 | 로그인 |
| --- | --- | --- | --- |
| GET | /api/health | 상태 확인 | X |
| POST | /api/auth/email/send | 인증번호 보내기 {email, purpose: SIGNUP 또는 PASSWORD_RESET} | X |
| GET | /api/auth/email/status | 이 세션에서 보낸 메일의 발송 상태 (NONE, PENDING, SENT, FAILED) | X |
| POST | /api/auth/email/verify | 인증번호 확인 {email, purpose, code} | X |
| POST | /api/reports/{id}/email | 리포트 링크를 이메일로 받기 {email: 게스트만}, `Idempotency-Key` 필수 | O |
| GET | /api/shared-reports | 메일로 받은 링크로 리포트 보기 (`X-Report-Token` 헤더, 24시간) | X |
| POST | /api/members/signup | 회원가입 (이메일 인증 뒤, 바로 로그인됨) | X |
| POST | /api/members/password/reset | 새 비밀번호 (이메일 인증 뒤) | X |
| POST | /api/members/guest | 둘러보기: 게스트로 로그인 | X |
| POST | /api/members/login | 로그인 (JSESSIONID 발급) | X |
| POST | /api/members/logout | 로그아웃 | X |
| GET | /api/members/me | 내 정보 | O |
| GET, PUT | /api/members/me/phone | 내 전화번호 보기, 바꾸기 {phone} (게스트 불가) | O |
| POST | /api/members/me/withdraw | 회원 탈퇴 {password}. 기록까지 모두 삭제 (게스트 불가) | O |
| GET, PUT, DELETE | /api/members/me/gms-key | 내 GMS 키 보기(앞뒤 4자리), 넣기 {key}, 지우기 | O |
| GET | /api/catalog/regions | 부위 전체 + 부위별 필터 | X |
| GET | /api/catalog/regions/{regionCode}/filters | 부위별 필터 | X |
| GET | /api/catalog/filters/{filterCode}/procedures | 필터에 연결된 시술 (가중치·조건) | X |
| GET | /api/catalog/procedures | 시술 목록 | X |
| GET | /api/catalog/procedures/{id} | 시술 상세 + 가격 옵션 | X |
| POST | /api/faces/analyze | 사진 → 얼굴 점 468개 (AI 서버) | O |
| POST | /api/faces/render | 필터·강도 → 보정한 사진 (AI 서버) | O |
| POST | /api/faces/chugumi | 추구미 사진 → 편집 시작값 | O |
| POST | /api/faces/fortune | 재미로 보는 관상 | O |
| POST | /api/recommendations | 추천 미리보기 (예전 규칙) | X |
| POST | /api/reports | 리포트 만들기 (AI 추천·추구미·요약) | O |
| GET | /api/reports | 내 리포트 목록 | O |
| GET | /api/reports/{id} | 리포트 상세 | O |
| PATCH | /api/reports/{id} | 소제목·메모 수정 | O |
| PUT | /api/reports/{id}/pursuit | 추구미 분위기·문장 바꾸기 | O |
| DELETE | /api/reports/{id} | 리포트 삭제 | O |
| GET, POST | /api/reports/{id}/chat | 챗봇 대화 보기, 질문하기 (크레딧 차감) | O |
| POST | /api/reports/{id}/questions | 피부과에서 물어볼 질문 정리 | O |
| GET | /api/credits | 크레딧 잔액, 기능별 비용 | O |
| GET | /api/credits/ledger | 크레딧 사용 내역 (?before=마지막 id) | O |
| GET | /api/payments/products | 충전 상품 | O |
| POST | /api/payments/orders | 충전 주문 {productCode}. 금액은 서버가 정함 (게스트 불가) | O |
| GET | /api/payments/orders/{orderId} | 내 주문 상태 (READY, CONFIRMING, DONE, FAILED) | O |
| POST | /api/payments/confirm | 결제 승인 {paymentKey, orderId, amount} | X |
| GET, POST | /api/schedules | 일정 보기(?month=2026-12), 추가 | O |
| PUT, DELETE | /api/schedules/{id} | 일정 수정, 삭제 | O |
| GET, POST | /api/posts | 글 목록(?procedureId=, ?mine=true, ?page=, ?board=QUESTION), 쓰기 {board: QUESTION이면 발표 질문함} | O |
| GET, PUT, DELETE | /api/posts/{id} | 글 상세, 수정, 삭제 | O |
| POST | /api/posts/{id}/comments | 댓글 쓰기 | O |
| DELETE | /api/posts/{id}/comments/{commentId} | 댓글 삭제 | O |

IntelliJ HTTP 테스트: `http/member.http`, `http/report.http`, `http/community.http`

## 실행 (서버 3개)
백엔드 레포와 AI 레포를 **같은 폴더 안에** 나란히 두고, 스크립트 하나로 전부 켭니다.
```
역삼언니/
├─ yeoksamunni-backend/   (이 레포)
└─ yeoksamunni-AI/        (없으면 스크립트가 받음)
```
- 맥: `scripts/start.command` 더블클릭
- 윈도우: `scripts\start.bat` 더블클릭

처음 실행하면 AI 레포 받기, 파이썬 가상환경과 패키지, 얼굴 모델, GMS 키와 Gmail 앱 비밀번호 입력(.env, git에 안 올라감)까지 자동으로 합니다.
MySQL은 켜진 것이 있으면 그대로 쓰고(ssafy/ssafy), 없으면 `docker-compose.yml`로 띄웁니다. 브라우저는 http://localhost:5173

JDK 25, Node.js, Python 3.12, git이 없으면 물어보고 설치합니다 (맥 Homebrew, 윈도우 winget). MySQL이 없으면 Docker Desktop만 직접 설치하세요.
따로 켜기: `docker compose up -d` → AI 레포에서 `uvicorn engine_server:app --port 8000` → `./mvnw spring-boot:run` (윈도우 `mvnw.cmd`) → `frontend`에서 `npm run dev`

## 이메일 인증 (Gmail)
환경변수 `MAIL_USERNAME`(Gmail 주소), `MAIL_PASSWORD`(앱 비밀번호 16자리)로만 설정합니다. 시작 스크립트가 물어보고 이 폴더의 `.env`에 저장합니다.
- 앱 비밀번호: Google 계정 → 보안 → 2단계 인증 켜기 → 앱 비밀번호. 로그인 비밀번호가 아닙니다
- 없으면 회원가입, 비밀번호 찾기, 이메일로 리포트 받기가 안 되고, 로그인과 둘러보기는 됩니다
- 예비 계정(선택): `MAIL2_USERNAME`, `MAIL2_PASSWORD`. 평소에는 기본 계정만 쓰고, 기본 계정이 인증 실패·한도 초과·연결 오류일 때만 예비 계정으로 다시 보냅니다
- 리포트 메일의 링크 주소는 `APP_URL`(기본 http://localhost:5173, 배포는 `DOMAIN`으로 자동 설정). 로컬에서 보낸 링크는 그 컴퓨터에서만 열립니다
- IntelliJ나 `./mvnw`로 직접 켤 때는 `.env`를 읽지 않으니 환경변수를 넣어주세요
- 메일 없이 개발할 때: `SPRING_PROFILES_ACTIVE=local ./mvnw spring-boot:run` → 인증번호가 Spring 로그에 나옵니다. **배포와 시작 스크립트에서는 켜지 마세요** (인증을 건너뛰는 테스트용 API도 같이 켜짐)

## 크레딧과 테스트 결제 (토스페이먼츠)
- 비용·기본 지급량·상품은 `application.yml`의 `yeoksam.credit`, `yeoksam.payment`
- **테스트 모드만** 씁니다. 실제 돈은 오가지 않습니다
- 환경변수 `TOSS_CLIENT_KEY`(`test_gck_...`), `TOSS_SECRET_KEY`(`test_gsk_...`). 토스 [결제창형](https://docs.tosspayments.com/guides/v2/payment-widget/integration-window)에 쓰는 **주문서형, 결제창형 연동 키**이고, 내 상점 키는 전자결제를 신청해야 나옵니다. 구버전 결제창 키(`test_ck_`, `test_sk_`)는 안 됩니다
- 로컬은 시작 스크립트가 이 폴더의 `.env`를 읽습니다. 두 줄이 모두 없으면 토스 개발 문서에 공개된 테스트 키를 자동으로 넣고, 이미 있으면 건드리지 않습니다(구버전 키만 주석으로 바꾸고 새 키를 넣음). IntelliJ나 `./mvnw`로 켤 때는 환경변수로 넣어주세요
- 다른 키를 넣으면 서버가 켜지지 않습니다. 둘 다 비우면 충전만 안 되고 나머지는 됩니다

## 내 GMS 키
- 사용자가 마이페이지에 본인 GMS 키를 넣으면 크레딧 대신 그 키로 AI를 부릅니다. 키는 서버 메모리에만 있고 DB·로그에 남지 않습니다
- 기본은 꺼져 있습니다. AI 서버가 `X-GMS-Key` 헤더를 받은 뒤(`docs/AI_BYOK_REQUEST.md`) 환경변수 `OWN_GMS_KEY_ENABLED=true`로 켜세요

## 아이폰 홈 화면 앱
- 설치: 사파리로 배포 주소(https)를 열고 공유 → "홈 화면에 추가". 주소창 없이 앱처럼 열립니다
- 이름·색·아이콘은 `frontend/public/manifest.webmanifest`와 `frontend/index.html`. 아이콘 원본은 `icon.svg`이고 PNG는 여기서 뽑은 것이라, 그림을 바꾸면 PNG 5개도 다시 만들어야 합니다 (`apple-touch-icon.png`는 모서리 없이 꽉 채움, `icon-maskable-*`는 그림을 84%로 줄임)
- 아이콘이나 이름을 바꾸면 이미 추가한 앱에는 반영되지 않을 수 있으니 지우고 다시 추가하세요

### 로그인
- 사파리 "홈 화면에 추가"로 만든 앱은 **사파리와 쿠키를 따로 씁니다.** 사파리에서 로그인했어도 앱에서 다시 로그인해야 하고, 사파리에서 둘러보던 게스트 기록도 앱으로 넘어오지 않습니다
- 로그인은 14일 유지됩니다. 앱을 완전히 닫거나 서버를 다시 켜도 풀리지 않습니다
- 메일의 링크를 누르면 앱이 아니라 사파리가 열려서, 링크 대신 6자리 인증번호를 씁니다. 메일 앱에 다녀와도 인증번호 입력 화면부터 이어집니다

## 테스트
```bash
./mvnw test
```
API 테스트는 켜져 있는 MySQL(ssafy/ssafy)에 `yeoksam_test` DB를 만들어 씁니다. 개발용 `yeoksam` DB는 건드리지 않습니다. 메일, AI 서버, 토스는 가짜라서 실제로 부르지 않습니다.

## 배포
오라클 서버에 Docker로 올립니다. 순서는 [deploy/README.md](deploy/README.md)

## 예전 추천 규칙 (recommend/service/RecommendCalculator)
1. 편집 기록(필터, 강도 0~10)마다 `filter_procedure`에서 조건이 맞는 줄만 사용
   - `STRENGTH_GTE` / `STRENGTH_LT`: 강도 기준, `BUDGET`: 예산 선호 기준
2. 점수 = 가중치 × 강도. 같은 시술이 여러 필터에 걸리면 합산
3. `pick_group`이 같은 시술은 대표 1개만, 나머지는 대안
   - EFFECT(효과 위주, 기본값): 점수 최고
   - VALUE(가성비): 그룹 최고 점수의 50% 이상 중 최저가
4. 점수 높은 순 정렬. 리포트 저장 시 그 시점 결과를 `report_procedure`에 스냅샷으로 저장

Postman: `postman/yeoksam-unni.postman_collection.json` Import → **회원** 폴더 순서대로 실행

## 컨벤션
- 브랜치: `main` ← `develop` ← `feat/기능명`, `fix/…`
- 커밋: `feat` `fix` `docs` `refactor` `test` `chore` (예: `feat: 회원가입 API 구현`)
