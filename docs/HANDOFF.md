# 작업 인계 (2026-12-22 기준)

Claude Code에서 이어서 작업할 때 먼저 읽을 문서. 기능별 화면·API·테이블·담당은 [FEATURES.md](FEATURES.md). 새 세션에서 "docs/HANDOFF.md 읽고 이어서 하자"로 시작.

## 프로젝트
- 역삼언니: 얼굴 사진 보정 → 시술 추천 → 상담 리포트(PDF) → 챗봇, 수다방·캘린더·관상
- 2인 팀: 기림(백엔드·화면, 이 레포), 주미(AI, `yeoksam-unni/yeoksamunni-AI`, 공개 레포)
- 두 레포를 같은 폴더에 나란히 둠: `역삼언니/yeoksamunni-backend`, `역삼언니/yeoksamunni-AI`
- 스택: Java 25, Spring Boot 4.1.3, MyBatis, MySQL 8, 세션 로그인 / Vue 3 + vue-router(hash) + Vite 8 (`frontend/`) / AI는 FastAPI(8000)
- 흐름: 화면(5173) → Spring(8080) `/api/**` → AI 서버(8000, `X-Engine-Key` 헤더). 화면은 AI를 직접 부르지 않음

## 실행
- 로컬: `scripts/start.command`(맥), `scripts\start.bat`(윈도우). JDK·Node·Python·git이 없으면 물어보고 설치, AI 레포·가상환경·모델·GMS 키(.env)까지 처리
- MySQL: 켜진 것이 있으면 사용(ssafy/ssafy), 없으면 `docker-compose.yml`
- Spring만: `./mvnw spring-boot:run` (윈도우 `mvnw.cmd`). `schema.sql`이 테이블·컬럼을 자동 생성/변경, `data.sql`이 매핑표를 매번 덮어씀
- 배포: `deploy/` (MySQL + AI + Spring(화면 포함) + Caddy https). 순서는 `deploy/README.md`. 맥(ARM)에서 `docker compose up -d --build`로 4개 모두 정상 확인함

## 키·비밀값 (git에 올리지 않음)
- 로컬 GMS 키: `../yeoksamunni-AI/.env` (GMS_KEY, GMS_MODEL, RAG_GMS_ENABLED)
- 배포 값: `deploy/.env` (`.env.example` 복사). 서버에서는 DB 비밀번호·ENGINE_KEY를 `openssl rand -hex 24`로
- `application.yml`에는 로컬 기본값만 있음

## 이번에 끝낸 것 (커밋 전 — 확인 후 커밋)
1. **캘린더 일정 이름**: 직접 쓴 이름만 `schedule.title`(NULL 가능)에 저장, 비우면 조회할 때 `COALESCE(title, 시술 이름 + ' 상담')`. 응답에 `title`(표시용), `customTitle`(직접 쓴 것). 시술을 바꾸거나 시술 이름이 바뀌어도 따라감. 기존 DB는 `schema.sql`이 자동 변경
2. **회복 기간 달력 표시**: `frontend/src/downtime.js`가 `downtime_text`를 해석(`2~7일`→7, `하루`→1, `며칠`→3, `효과는 ~뒤`는 제외, `거의 없음`→0=표시 안 함). 시술 날이 1일째, 앞 60%(반올림) 진하게, 나머지 연하게. 지난달 일정도 불러옴. 입력 중인 일정은 저장 전에 미리 표시. 33개 시술 문구로 해석 결과 확인함
3. **start.command**: MySQL 감지를 `lsof` → 포트 접속(`nc`)으로 변경 (설치판 MySQL은 다른 사용자로 돌아서 lsof로 안 보였음)
- 위 1~3은 컴파일·실행 확인 전. `./mvnw test`, 화면에서 일정 추가/수정으로 확인 필요

## 이메일 인증 + 게스트 (2026-12-23, PROMPTS 3번)
구조는 [AUTH.md](AUTH.md), 설정은 README. `ReportServiceImpl`은 건드리지 않음.
- 이메일 6자리 인증번호로 회원가입·비밀번호 찾기, 둘러보기(게스트)와 회원 전환, 세션 MySQL 저장(14일)
- k6를 돌릴 때는 `SPRING_PROFILES_ACTIVE=local`을 붙여서 Spring을 켜야 함 (`tools/README.md`). 수정 전과 같은 결과(20개 저장, AI 80번) 확인
- `./mvnw test`에 켜져 있는 MySQL이 필요해짐 (`yeoksam_test` DB를 만들어 씀)
- 인증 메일 발송 상태(PENDING/SENT/FAILED)를 기록하고 화면에 보여줌. 가짜 메일 서버로 실패 → 다시 보내기 → 가입까지 확인
- **아직 확인 못 함**
  - [ ] 실제 Gmail 발송: `MAIL_USERNAME`, `MAIL_PASSWORD`를 넣고 가입해 보기. 스팸함으로 가는지도
  - [ ] 아이폰 홈 화면 앱에서 인증번호 입력, 앱을 닫았다 열었을 때 로그인 유지
  - [ ] 배포(Docker)에서 caddy 고정 IP와 접속자 IP. 게스트를 만들고 IP별로 따로 세는지
  - [ ] 윈도우 `start.ps1`의 Gmail 입력 부분 (맥 `start.command`는 확인함)
- 처음 켤 때 `schema.sql`이 `member`를 자동 변경하고, 예전 로그인은 한 번 풀림

## 아이폰 홈 화면 앱 (2026-12-23, PROMPTS 4번)
- manifest, 아이콘(`icon.svg` → PNG 5개), 아이폰용 메타 태그 추가. 설치 방법은 README
- 아래 안전 영역: 탭바·하단 버튼·오프닝·카메라는 이미 있었고, 로그인·가입·비밀번호 화면만 추가
- 폰 크기에서 바탕색을 앱과 같게 맞춤 (열 때 색이 바뀌지 않게). 오프닝 코드는 그대로
- Spring이 `.webmanifest`를 `application/manifest+json`으로 보내도록 `application.yml`에 추가
- 크롬에서 아이폰 크기(393×793, 375×647)로 오프닝과 로그인 화면만 확인함
- **아이폰에서 확인할 것** (이 맥에는 Xcode가 없어 시뮬레이터로도 못 봄)
  - [ ] 홈 화면에 추가했을 때 아이콘·이름, 첫 실행 오프닝, 탭바 아래 여백
  - [ ] 상단 상태 표시줄 색 (`theme_color` 진분홍이 어떻게 보이는지)
  - [ ] 홈 화면 앱에서 리포트 PDF 받기 (`a[download]` 방식이라 사파리와 다르게 동작할 수 있음)

## 회원가입 전화번호 (2026-12-23)
- 카카오톡 리포트 전송(PROMPTS 12번)에 쓰려고 가입할 때 필수로 받음. `member.phone`에 숫자만 저장, 응답·로그에는 넣지 않음
- 게스트는 NULL이고 가입할 때 입력. 전화번호 추가 전에 가입한 회원은 고려하지 않음(NULL)
- **문자 인증은 하지 않기로 함.** 대신 가입 버튼을 누르면 번호 확인 창을 보여줌(`PhoneConfirm.vue`). 마이페이지에서 확인·수정
- 개인정보 수집·이용 동의(필수), 동의 시각은 `member.privacy_agreed_at`
- **회원 탈퇴**: 마이페이지 맨 아래. 비밀번호 확인 후 회원·리포트·일정·글·댓글·인증번호·모든 기기의 세션을 바로 삭제. 내 글에 달린 남의 댓글도 지워짐
  - 메일 발송 횟수(`email_send_limit`의 이메일)는 한도를 피해 가입·탈퇴를 반복하지 못하게 남기고, 이틀 안에 자동 정리됨
  - 회원과 연결된 표를 새로 만들면 `ON DELETE CASCADE`를 꼭 붙일 것 (12번 리포트 임시 파일도 탈퇴할 때 삭제)
- 암호화 저장과 중복 번호 제한은 아직 없음 (12번에서 정하기)

## 부위 영역 확인 (2026-12-23, PROMPTS 5번)
- 형식: AI `/analyze`의 `regions`는 `image`와 같은 크기의 RGB PNG(base64), `labels`는 `{ 이름: [r, g, b] }`(background 제외). 기준 파일이 없으면 `null`, `{}`
- Spring은 바이트 그대로 넘김 (예시 얼굴 7장에서 AI 직접 응답과 같음)
- 라벨과 `region.code`: `mouth`→`lips`, `chin`→`jaw`, 나머지 6개는 같은 이름. `face`(얼굴 전체)는 AI가 보내지 않아 항상 얼굴 점으로 만들고 버튼으로만 고름
- 외곽선·클릭 판정·브러시 마스크가 모두 `face.areas` 하나를 씀. regions가 없으면 9개 부위 모두 얼굴 점으로 대체
- **고친 것**: 앞머리로 이마가 여러 조각일 때 조각마다 위로 늘어나 머리카락까지 칠해지던 문제 (`areas.js`의 `liftForehead`, 이마 전체 높이로 판단)
- AI 레포에 요청할 변경 없음
- 실제 사진으로 확인: `localhost:8000/health`가 `regions: true`인지 보고 → 얼굴 디자인에서 사진 올리고 "눌러서 부위 나누기" → 부위를 하나씩 눌러 색칠된 곳 확인. 앞머리 있는 사진, 이마를 드러낸 사진, 살짝 돌린 얼굴로. 대체 동작은 AI 폴더의 `IMG_3096.*`, `labelmap.txt`, `reference_masks`를 잠시 다른 곳으로 옮기고 AI 서버를 다시 켜서 확인
- 아직 안 본 것: 아이폰 사파리, 고개를 많이 돌린 사진

## 수정 전후 측정 (2026-12-23 완료, `tools/README.md` 방식)
| 시나리오 | 수정 전 | 수정 후 |
| --- | --- | --- |
| 같은 리포트 생성 20건 동시 | 20개 저장, AI 호출 80번 | 같은 키: 1개 저장, AI 호출 4번 (201 1건, 409 19건) |
| 다른 문장 보기(한도 3) 20건 동시 | 20건 모두 통과, DB 남은 횟수 2 (갱신 손실) | 3건 통과, 17건 거절, DB 남은 횟수 0, AI 호출 3번 |
| 지금 분위기(`/mood/now`) 실패 (1건) | 리포트 전체 503, 저장 0 | 201, 1개 저장, 지금 분위기만 비어 있음 |

- 비교용으로 서로 다른 키 20건도 측정: 20개 저장, AI 호출 80번, 5xx 0건. 중복을 막는 것은 요청 키이고, 다른 요청은 막지 않음
- 리포트 하나를 만드는 시간은 약 10초 (최대: 같은 키 10.23초, 다른 키 10.15초). 같은 키의 p(95) 0.27초는 409가 바로 돌아온 값이라 속도 개선이 아님
- 환경: Apple M1 Pro, 메모리 16GB, macOS 26.5.1, MySQL 8.4.9, Hikari 기본 10, 가짜 AI 서버 지연 5초

## 재시도 한도·장애 격리·요청 키 (2026-12-23, PROMPTS 6·7번)
노션 "7번 구현" 초안을 기준으로 Claude가 적용함. 재현 테스트는 `ReportConcurrencyApiTest`(AI 서버만 WireMock, 응답 지연 1초), 키 상태별 처리는 `ReportRequestKeyApiTest`.

| 테스트 | 수정 전 | 수정 후 |
| --- | --- | --- |
| 같은 `Idempotency-Key`로 리포트 생성 20건 동시 | 20개 저장, AI `/report` 20번 | 1개, 1번 |
| 다른 문장 보기 20건 동시 | 20건 통과, `pursuit_retry` 1 | 3건 통과, 17건 400, `pursuit_retry` 3 |
| `/mood/now`만 500 | 503, 저장 0 | 201, `now_mood`만 null |

- 다른 문장 보기: AI를 부르기 전에 조건부 UPDATE로 +1, 실패하면 -1. 되돌리기 전에 서버가 죽으면 1번 덜 남음
- 요청 키(`report_request`): 처리 중 409, 완료면 처음 리포트, 실패나 5분 넘게 멈춘 키는 1건만 다시 처리, 같은 키 다른 내용 422. 키가 없으면 예전처럼 매번 생성
- 리포트 저장과 키 완료 처리는 한 트랜잭션(`ReportSaver`). 화면은 내용이 바뀌면 새 키를 씀(`ResultView.vue`)

### 리뷰에서 남긴 것 (2026-12-23, PROMPTS 8번. 높음 없음)
- [ ] 중간: AI 서버가 GMS 실패로 준비된 문장(`source: fallback`)을 200으로 주면 다른 문장 보기 횟수가 줄어듦 (예외일 때만 되돌림)
- [ ] 중간: 분위기를 번갈아 바꾸면(A→B→A) 한도 3번에 안 걸리고 AI를 계속 부름. 의도한 정책인지 정하기
- [ ] 중간: 지금 분위기가 실패가 아니라 느리면 리포트가 최대 60초 기다림. 선택 항목만 제한 시간을 짧게
- [ ] 중간: 만드는 중에 서버가 죽으면 같은 내용으로는 5분 동안 409. 안내는 "만들고 있어요"라 실제와 다름
- [ ] 중간: 게스트는 끝난 요청을 같은 키로 다시 보내도 횟수가 줄고, 한도를 다 썼으면 처음 리포트 대신 403 (`GuestInterceptor`가 키를 보기 전에 셈)
- [ ] 낮음: `/mood/now`가 빈 본문으로 200을 주면 리포트 전체가 500 (`AiEngineException`만 잡음)
- [ ] 낮음: 5분 넘게 걸린 원래 요청이 실패하면 다시 잡은 요청의 키까지 FAILED로 바꿔 AI를 한 번 더 부를 수 있음. 리포트는 하나만 저장됨
- [ ] 낮음: 문장을 받은 뒤 DB 저장이 실패하면 다른 문장 보기 횟수를 안 돌려줌
- [ ] 낮음: `AiEngineClient`가 연결 오류의 원인을 로그에 남기지 않음
- [ ] 낮음: `report_request`의 오래된 줄 정리가 없음

## AI 크레딧 + 테스트 결제 (2026-12-23, PROMPTS 9번)
- **차감**: `credits.use(회원, 기능, 요청 키, () -> AI 호출)` 하나로 차감 → 호출 → 실패하면 환불. 챗봇(`ChatService`), 리포트(`ReportServiceImpl`)에 연결함
- **동시성**: 회원 행을 `SELECT ... FOR UPDATE`로 잠그고 합계를 확인한 뒤 USE를 넣고 커밋. AI는 그 뒤에 부름. 조건부 INSERT는 기본 격리 수준에서 데드락이 날 수 있고, READ COMMITTED에서는 음수가 될 수 있어서 쓰지 않음
- `credit_use`: 차감한 뒤 서버가 죽은 것을 찾으려고 둠. 10분 넘게 PROCESSING이면 자동 환불
- **결제**: 주문 READY → CONFIRMING → DONE/FAILED. 결과를 모르면(타임아웃 등) 실패로 하지 않고 1분마다 토스에 조회. 승인은 로그인 없이도 받고 크레딧은 주문한 회원에게
- 기존 회원에게는 서버를 켤 때 기본 크레딧을 한 번 지급

### `ReportServiceImpl` 차감 연결 (2026-12-23 완료)
- 리포트 생성 10, 다른 문장 보기·분위기 바꾸기 2. 직접 쓴 문장은 무료
- 같은 요청 키 재전송, 409, COMPLETED 재반환은 차감 전에 끝남. 잔액 부족(402)이면 요청 키가 FAILED로 풀려서 충전 후 같은 키로 다시 가능
- AI나 저장이 실패하면 환불. 다른 문장 보기는 횟수도 같이 돌려줌. 준비된 문장(`fallback`)이면 크레딧만 돌려줌
- 확인: `ReportCreditApiTest`(상태별), `ReportConcurrencyApiTest`(같은 키 20건 → 차감 1번, 잔액 15에서 20건 → 1건 통과·잔액 5)

### 아직 확인 못 함, 남은 한계
- [ ] 실제 토스 테스트 키로 결제창부터 충전까지
- [ ] 아이폰 홈 화면 앱에서 결제하고 돌아오기 (카드사 앱을 거쳐 사파리로 돌아오는 경우 포함)
- [ ] 다른 문장 보기는 요청 키가 없어서 재전송하면 다시 차감됨
- [ ] 리포트와 챗봇은 AI 서버가 준비된 문장으로 답해도 차감됨 (Spring이 구분할 값을 받지 않음)

## 내 GMS 키 (2026-12-23, PROMPTS 10번)
- **지금은 꺼져 있음** (`OWN_GMS_KEY_ENABLED=false`, 마이페이지에도 안 보임). AI 서버가 `X-GMS-Key`를 읽기 전에 켜면 차감은 0인데 서버 키로 호출되기 때문
- 키는 서버 메모리에만 둠(`GmsKeyStore`). 세션 값은 MySQL에 저장되므로 세션에는 임의의 번호만 넣음. 로그아웃·다시 로그인·탈퇴·서버 재시작·하루 동안 안 쓰면 사라짐. Spring을 여러 대로 늘리면 바꿔야 함
- 요청마다 키를 한 번만 정하고(`GmsKeyInterceptor`) 가격(`CreditPricing`, 0과 `own-key`)과 AI 호출(`AiEngineClient`)이 같은 값을 봄. 다른 스레드로 넘길 때는 `CurrentGmsKey.carry()`를 꼭 쓸 것
- Claude를 부르는 5개 경로에만 헤더를 보냄. 입력할 때는 GMS에 1토큰 요청으로 확인
- 유출 검사(`OwnGmsKeyApiTest`): DEBUG 로그, 모든 응답, 예외 스택, DB 모든 테이블(세션 BLOB 포함). 일부러 흘리게 바꾸면 실패하는 것도 확인함
- 남은 것
  - [ ] 주미님께 [AI_BYOK_REQUEST.md](AI_BYOK_REQUEST.md) 보내기 → 반영되면 `OWN_GMS_KEY_ENABLED=true`
  - [ ] 진짜 GMS 키로 확인 (틀린 키가 401인 것만 실제 GMS로 확인함)
  - [ ] 내 키가 중간에 만료되면 AI가 준비된 문장으로 답하고, 사용자에게 따로 알려주지 않음

## 토스페이로 바로 열기 (2026-12-23)
- `payment.js`: `method: 'CARD'` + `card: { flowMode: 'DIRECT', easyPay: 'TOSSPAY' }` ([공식 문서](https://docs.tosspayments.com/guides/v2/payment-window/integration-direct)). 서버 코드는 그대로
- [ ] **실제 창은 아직 못 봄.** 확인하던 맥이 핫스팟이라 싱가포르 IP로 나가서, 토스 API가 `API_KEY_ACCESS_DENIED`(403)로 막음. 이때는 예전 카드 결제창도 안 열렸음. 한국 IP로 나가는 와이파이에서 충전을 눌러 확인
- 한국에서도 403이면 토스 상점관리자의 "API 키 접근 정책" 확인. 토스페이만 안 열리면 이 줄을 지우면 예전처럼 결제수단 선택 창이 열림

## 이메일로 리포트 받기 + 예비 Gmail (2026-12-23)
- **보내기**: `POST /api/reports/{id}/email`. 회원은 가입한 이메일, 게스트는 입력한 이메일. 메일에는 링크만 있고 이름·시술·사진은 없음. 다 보낼 때까지 기다렸다가 답함
- **한 번만**: 회원 줄을 잠그고 요청 키 → 같은 리포트 1분 → 하루 한도(회원 10, 게스트 3, 받는 주소 5, 서비스 전체 300) 순서로 확인한 뒤 `report_send`에 PENDING을 넣고 커밋, 그다음 발송. 같은 키는 결과만 다시 알려줌
- **링크**: `/#/r/토큰`. 토큰은 256비트 임의 값이고 DB에는 SHA-256만. `#` 뒤라서 접속 기록에 남지 않고, 화면은 헤더(`X-Report-Token`)로 보냄. 만료·위조·삭제된 리포트는 모두 같은 404. 메모는 빼고 보여줌
- **알림톡을 붙일 때**: `ReportSender`를 구현한 `AlimtalkSender`를 만들고, `ReportSendService`에서 채널을 고르게 할 것 (지금은 구현이 하나라 바로 주입받음)
- **예비 계정**: `mail/MailGateway`. 인증번호와 리포트 메일이 같이 씀. 어떤 실패에 넘어가는지는 `MailFailure`. 받는 주소가 잘못된 것은 넘어가지 않음
- 메일 본문을 보낸 직후 연결이 끊기면 실제로는 갔을 수도 있어서, 예비 계정으로 한 통 더 갈 수 있음 (링크는 같음)
- 인증 메일에서는 둘 다 실패하면 예전 문구 그대로 (가입 전이라 "내 리포트" 안내가 맞지 않음)
- 확인: `MailGatewayUnitTest`, `ReportSendApiTest`(가짜 메일 서버 `FakeSmtp`). 실제 Gmail은 두 계정 모두 로그인되는 것만 확인하고 메일은 보내지 않음
- [ ] 실제로 받아 보기: 버튼 모양, 스팸함으로 가는지
- [ ] 윈도우 `start.ps1`의 예비 Gmail 입력

## 남은 일
- [x] **수정 후 측정** (PROMPTS 8번): 완료 (2026-12-23, 위 "수정 전후 측정")
- [x] **화면 `areas.js`를 AI 응답 regions로 바꾸기**: 확인 완료 (2026-12-23, 위 "부위 영역 확인")
- [ ] **portrait.jpg** (배포 전에 꼭): git에 없어서 새로 받은 환경에서는 `npm run build`가 실패함(`HomeView.vue`가 가져옴). 배포 서버에서 이미지도 못 만듦. 메인(`HomeView`)과 디자인 화면(`DesignView`) 예시 얼굴로 쓰는데 git에서 빠져 있음(.gitignore). 출처 확인 후 다시 넣거나 무료 라이선스 사진으로 교체 + 없을 때 깨지지 않게 처리. `public/guide/1~4.jpg`도 출처 확인
- [ ] **data.sql 근거**: 노션 "Data- 포토샵 매핑표 / 시술 정리 > DB 참고용"(주미) 그대로. 그 표의 "원문" 출처가 없음 → 주미님께 확인, 주석에 출처·조사 날짜, 화면에 "일반적인 범위, 병원·개인마다 다름" 안내
- [x] **부위 영역**: AI 응답의 regions(부위 그림)·labels(labelmap.txt 색 표)를 `frontend/src/face/regions.js`가 읽어서 씀. 라벨 `mouth`→`lips`, `chin`→`jaw`. AI 폴더에 `IMG_3096.jpeg`, `IMG_3096.png`, `labelmap.txt`가 있으면 시작 스크립트가 켬 (`localhost:8000/health`의 `regions: true`). 없으면 예전처럼 `areas.js`(얼굴 점 묶음)로 그림
- [ ] **배포에서 부위 영역**: 기준 사진이 이미지에 안 들어가서(`ai.Dockerfile.dockerignore`) 배포에서는 아직 얼굴 점 방식. 서버에 파일을 따로 올려 volume으로 연결할지 정하기
- [ ] **이마·미간 비율(wrinkle_share)**: 손으로 칠하는 기능이 생기면 `/render`에 regions·labels를 보내고 `/report`로 전달. 지금은 부위 전체를 칠한 것으로 보내서, 연결하면 좁은 미간의 보톡스 점수가 항상 낮아짐
- [ ] **GMS 실제 문구 확인**: 리포트 요약·챗봇이 기본 문장이 아닌지. 오라클(오사카) 서버에서 GMS 연결되는지
- [ ] **오라클 배포**: 홈 리전 오사카(ap-osaka-1), Ampere A1(Always Free 표시 확인). 서버 생기면 `deploy/README.md` 순서대로. 포트는 콘솔 Security List + 서버 iptables 둘 다
- [ ] **QR로 폰 사진 올리기**: PC가 5분짜리 일회용 코드 생성 → QR(`https://주소/#/upload/코드`) → 폰이 로그인 없이 업로드(메모리, 짧은 TTL) → PC가 폴링해서 가져가고 서버는 삭제. https 배포 후
- [x] **비밀번호 찾기**: 이메일 인증번호로 구현 (2026-12-23)
- [ ] JWT는 시연 전에는 안 하기로(세션 유지). 바꿀 때는 `docs/AUTH.md`
- [ ] 협업 규칙: main 보호 + feature 브랜치 + PR, AI 응답 형식 바뀌면 미리 공유

## 주의
- 얼굴 사진·마스크는 공개 AI 레포에 올리지 않기 (메신저로 주고받기)
- 키·비밀번호는 파일·커밋·채팅에 넣지 않기
- 윈도우 스크립트(`start.ps1`, `mvnw.cmd`)는 실제 윈도우에서 아직 안 돌려봄
