# Claude Code 작업 프롬프트

사용법: 단계마다 **새 세션**을 열고 이렇게만 입력
```
docs/PROMPTS.md의 N번을 진행해줘
```
- 시작할 때 항상 docs/HANDOFF.md를 먼저 읽는다
- 끝날 때 docs/HANDOFF.md에 한 일과 남은 일을 업데이트한다
- 커밋은 각 단계에 적힌 대로. 병합은 fast-forward 가능하면 그걸로
- 단계가 끝나면 main에 병합하고 push한다. 단, 6번(실패하는 재현 테스트)은 7번에서 통과할 때까지 push하지 않는다
- "직접"이라고 적힌 단계(7번)는 Claude가 코드를 고치지 않는다

| # | 할 일 | 비고 |
| --- | --- | --- |
| 1 | 기능 정리 | |
| 3 | 이메일 인증 + 게스트 로그인 | 설계 확인 후 구현. Gmail 앱 비밀번호 필요 |
| 4 | 아이폰 홈 화면 앱 | |
| 5 | 부위 영역 AI 결과: 확인과 빠진 부분 보완 | 연결은 이미 구현됨(`9e8c835`) |
| 6 | 동시성 재현 테스트 | 실패하는 상태로 커밋 |
| 7 | 재시도 한도·멱등성·장애 격리 | **기림 직접 구현** (Claude는 질문에만 답함) |
| 8 | 리뷰 + k6 수정 | 서비스 코드는 리뷰만. 측정은 터미널에서 |
| 9 | AI 크레딧 + 테스트 결제 | 여유 있으면. 설계 확인 후 구현 |
| 10 | 내 GMS 키 입력 | 여유 있으면. 주미님 합의 후 |
| 12 | 카카오톡으로 리포트 보내기 | 배포(11번) 후. 사업자 인증·카카오 채널 필요. 설계 확인 후 구현 |

(2번 Gmail 준비, 11번 배포는 터미널 작업이라 여기 없음)

---

## 1. 기능 정리
지금 코드 기준으로 docs/FEATURES.md를 만들어줘.
- 기능별: 화면 경로, API, 테이블, 외부 호출(AI/GMS), 담당(기림/주미/공동, git log와 레포로 판단, 애매하면 "확인 필요")
- 알려진 한계와 TODO
- HANDOFF.md "남은 일"에서 끝난 항목 체크하고, 아래 내용을 HANDOFF.md에 추가:
  - 수정 전 측정 완료(2026-12-23, tools/README.md 방식): 리포트 20건→20개 저장·AI 80번, 다른 문장 보기 20건→20건 통과·DB 남은 횟수 2(갱신 손실), 지금 분위기 실패→리포트 전체 503·저장 0
  - ReportServiceImpl의 재시도 한도·멱등성·지금 분위기 실패 처리는 기림이 직접 구현 예정. 건드리지 말 것
  - AI 레포에 부위 기준 파일이 들어와 region masks가 켜짐 → 화면 areas.js를 AI 응답 regions로 바꾸는 작업 남음
코드는 고치지 마. 커밋해줘.

## 3. 이메일 인증 + 게스트 로그인
이메일 인증과 게스트 로그인을 추가해줘. 세션 로그인 구조는 유지해.
최종 사용 환경은 아이폰 사파리 "홈 화면에 추가" 웹앱이야. 설계에 반영해줘.

[메일]
- spring-boot-starter-mail, Gmail SMTP(smtp.gmail.com:587, STARTTLS)
- MAIL_USERNAME, MAIL_PASSWORD 환경변수로만 (application.yml에는 ${...}만). deploy/.env.example, deploy/docker-compose.yml, README, scripts/start.command·start.ps1 안내에 추가
- 발송이 요청을 오래 잡지 않게. 실패하면 다시 보내기 안내

[이메일 인증: 링크 말고 6자리 코드]
- 홈 화면 앱에서 메일 링크를 누르면 사파리가 열려 앱과 이어지지 않으니 코드 입력 방식
- email_verification: email, purpose(SIGNUP/PASSWORD_RESET), code_hash, expires_at(10분), attempts, used_at, created_at
- POST /api/auth/email/send: 같은 메일 1분 내 재요청 차단, 하루 발송 한도
- POST /api/auth/email/verify: 5번 틀리면 코드 폐기, 성공 시 세션에 인증된 이메일 저장
- 회원가입은 세션에 인증된 이메일이 있을 때만. 화면: 이메일 → 코드 → 비밀번호·닉네임·성별
- 코드 입력칸 inputmode="numeric", autocomplete="one-time-code"
- 가입된 메일인지 응답으로 드러내지 않기
- 비밀번호 찾기도 같은 코드 인증(PASSWORD_RESET). 로그인 화면에 링크

[게스트]
- 오프닝과 로그인 화면에 "둘러보기(게스트)"
- member에 게스트 행 생성(is_guest, email NULL 허용) → 기존 member_id 기능 그대로
- 세션 끝나면 다시 못 들어온다는 안내
- 게스트가 가입하면 같은 member 행을 정식 회원으로 전환 (리포트·일정 유지)
- 24시간 지난 게스트 정리 @Scheduled
- 게스트는 AI 기능 횟수를 낮게 제한, 넘으면 가입 유도. 수다방 글쓰기는 정식 회원만

[홈 화면 앱]
- 앱을 완전히 닫으면 세션 쿠키가 사라질 수 있음 → JSESSIONID Max-Age 14일, 세션 timeout도 맞춤
- 쿠키 HttpOnly, SameSite=Lax, 배포에서는 Secure (기존 설정과 충돌 없이)
- 홈 화면 앱은 사파리와 쿠키를 따로 쓴다는 점 README에

[진행]
- 먼저 member, 로그인, LoginInterceptor 구조를 보고 바꿀 파일과 설계를 보여줘. 내가 확인하면 구현
- ReportServiceImpl은 건드리지 마
- tools/k6/lib.js의 login()이 새 가입 흐름에서도 동작하게 맞춰줘 (테스트용 인증 우회는 로컬 프로필에서만, 배포에서는 꺼져 있는지 확인)
- 테스트: 만료, 5회 실패, 재전송 제한, 게스트→회원 전환 데이터 유지
- ./mvnw test, npm run build. 기능 단위로 커밋

## 4. 아이폰 홈 화면 앱
아이폰 사파리 "홈 화면에 추가"로 앱처럼 쓰게 해줘. frontend 기준.
- public/manifest.webmanifest: name/short_name "역삼언니", display standalone, start_url "/", background_color "#FAF8F6", theme_color "#C2255C", icons 192·512(maskable 포함)
- 아이콘: 연분홍(#FCE8EF) 둥근 사각형, 턱선 path "M 34 28 V 92 Q 34 116 58 116 H 112"(stroke #C2255C 7), 눈 (64,62)(98,62) r5.5, ^ 코·입, 볼터치. public/icon.svg → apple-touch-icon.png(180, 모서리 없이 꽉 채움), icon-192.png, icon-512.png
- index.html: manifest, apple-touch-icon, theme-color, apple-mobile-web-app-capable, apple-mobile-web-app-title, status-bar-style default, viewport-fit=cover
- 탭바·화면 아래 env(safe-area-inset-bottom)
- standalone으로 처음 열 때 오프닝이 자연스러운지 확인
- npm run build, 커밋

## 5. 부위 영역 AI 결과: 확인과 빠진 부분 보완
화면은 이미 AI 응답의 regions(부위 마스크)로 부위를 그려(`9e8c835`: frontend/src/face/detect.js → regions.js → areas.js의 buildFace). 새로 만들지 말고, 제대로 되는지 확인하고 빠진 부분만 보완해줘.
- AI 레포 engine_server.py와 face/face_segment.py에서 /analyze의 regions 응답 형식을 확인하고, regions.js가 그 형식에 맞게 읽는지 정리해서 보여줘
- Spring FaceController가 regions를 그대로 넘기는지 확인
- 부위 클릭 판정과 외곽선이 regions 기준인지, regions가 비어 있으면(기준 파일 없는 환경) areas.js 얼굴 점으로 대체되는지 확인
- 부위 이름이 매핑표 region 코드(forehead, eye, nose, cheek, lips, jaw 등)와 어떻게 맞는지 표로 보여주고, 안 맞는 것만 고쳐줘 (mouth→lips, chin→jaw는 이미 있음)
- 확인 결과 문제가 없으면 코드는 고치지 마
- AI 레포는 고치지 마. 필요한 변경이 있으면 docs/AI_REQUEST.md에 주미님께 보낼 요청으로
- 실제 사진으로 확인하는 방법 알려줘. 코드를 고쳤으면 npm run build, 커밋

## 6. 동시성 재현 테스트
ReportServiceImpl의 동시성 문제를 재현하는 통합 테스트를 만들어줘. 서비스 코드는 고치지 마.
- AI 서버는 테스트 안에서 가짜로(MockRestServiceServer 또는 WireMock), 응답 지연 1초
- 테스트 1: 같은 회원이 같은 리포트 생성 요청을 20개 스레드로 동시에 → 기대 "리포트 1개, AI /report 1번" (요청 키는 아직 없으니, 나중에 들어갈 Idempotency-Key 헤더를 같은 값으로 보내는 형태로)
- 테스트 2: 같은 리포트에 추구미 다시 쓰기 20개 동시 → 기대 "3개 통과, 17개 거절, pursuit_retry = 3"
- 테스트 3: /mood/now만 500 → 기대 "리포트 저장됨, now_mood는 null"
- 지금 코드에서는 셋 다 실패하는 게 맞아. 실패하는 상태로 "문제 재현 테스트" 커밋 하나만
- 테스트 DB는 지금 MySQL 설정을 쓰되, 테스트 데이터는 끝나면 지워지게

## 7. 재시도 한도·멱등성·장애 격리 (기림 직접 구현)
**이 단계에서 Claude는 코드를 고치지 않는다.** 기림이 질문하면 개념·방향·에러 원인만 설명한다.
- 노션 작업 페이지 체크리스트 기준. 6번 테스트가 하나씩 통과하는지가 진행 상황
- 순서: 재시도 한도(조건부 UPDATE) → 지금 분위기 실패 처리 → 요청 키(멱등성)

## 8. 리뷰 + k6 수정
ReportServiceImpl의 재시도 한도(조건부 UPDATE), 리포트 생성 멱등성(요청 키), 지금 분위기 실패 처리를 내가 직접 바꿨어.
1) 서비스 코드는 고치지 말고 리뷰만. 문제가 있으면 위치와 이유만
   - 동시 20건에서 재시도 정확히 3건, AI 실패 시 횟수 복구, 되돌리기 전에 서버가 죽으면?
   - 요청 키: PROCESSING/COMPLETED/FAILED에서 같은 키, 같은 키 다른 본문, PROCESSING 중 서버 다운
   - 트랜잭션 범위, DuplicateKeyException 처리, 커넥션을 AI 호출 동안 잡고 있지 않은지
2) ./mvnw test 결과 (문제 재현 테스트가 통과하는지)
3) tools/k6/report.js 수정: 기본은 20건 모두 같은 Idempotency-Key(재전송 흉내), -e KEYS=unique 이면 요청마다 다른 키. 결과 출력 형식 유지
4) tools/README.md에 수정 후 측정 방법 추가. k6 스크립트만 커밋

## 9. AI 크레딧 + 테스트 결제 (여유 있으면)
AI 크레딧과 테스트 결제를 추가해줘. 실제 돈이 오가지 않는 토스페이먼츠 "테스트 모드"만 써.

[크레딧]
- credit_ledger: member_id, type(CHARGE/USE/REFUND/GRANT), amount(+/-), reason, ref_id, created_at. 잔액은 원장 합계 (잔액 컬럼만 고치는 방식 금지)
- 기능별 비용표(리포트 생성, 챗봇 질문, 다른 문장 보기)는 application.yml에서 조절
- 가입 시 기본 크레딧 GRANT, 게스트는 더 적게
- AI 호출 전 차감: 잔액이 비용 이상일 때만 USE 줄 추가, 동시 요청에도 음수 불가 (회원별 잠금 또는 조건부 INSERT. 어떤 방식인지와 이유를 먼저 설명)
- AI 실패 시 REFUND 줄. 요청 키가 같은 재전송이면 두 번 차감하지 않기
- 화면: 마이페이지에 잔액·사용 내역, 부족 시 충전 화면으로

[테스트 결제]
- 상품 3개(1,000/3,000/5,000원 → 크레딧). 화면에 "테스트 결제" 표시
- POST /api/payments/orders(서버가 orderId·금액 결정, 저장) → 토스 테스트 결제창 → successUrl에서 POST /api/payments/confirm {paymentKey, orderId, amount} → 저장된 금액과 비교(위변조 차단) → 토스 승인 API → CHARGE 줄
- 같은 orderId 승인 두 번이어도 한 번만 충전 (payment_order 상태 + UNIQUE)
- 승인 실패·타임아웃 시 상태 처리와 재조회
- TOSS_CLIENT_KEY, TOSS_SECRET_KEY 환경변수. test_로 시작하지 않으면 서버가 켜지지 않게. deploy/.env.example, README에 추가
- 홈 화면 앱에서 결제창 이동 후 돌아오는 흐름 확인

[진행]
- 설계(테이블, API, 동시성 처리)를 먼저 보여주고 내가 확인하면 구현
- ReportServiceImpl은 크레딧 차감 연결 지점만 알려주고 고치지는 마
- 테스트: 동시 차감 20건 음수 없음, 같은 orderId 두 번 승인, 금액 위변조, 승인 실패 시 환불
- ./mvnw test, npm run build. 기능 단위 커밋

## 10. 내 GMS 키 입력 (여유 있으면, 주미님 합의 후)
사용자가 본인 GMS 키를 넣으면 크레딧 대신 그 키로 AI를 호출하게 해줘.
- 키는 DB에 저장하지 말고 세션에만. 로그아웃하면 사라짐
- 입력 시 가벼운 요청으로 유효성 확인, 화면에는 앞 4자리·뒤 4자리만
- 로그, 예외 메시지, 응답 어디에도 키가 남지 않게 (마스킹 테스트 포함)
- AiEngineClient가 세션에 키가 있으면 X-GMS-Key 헤더로 AI 서버에 전달
- 키가 있으면 크레딧 차감 안 함 (원장에 USE amount 0, reason "own-key")
- 마이페이지에 "내 GMS 키" 입력·삭제
- AI 레포는 고치지 말고, gms.py가 X-GMS-Key 헤더를 받아 쓰도록(없으면 .env 키) 주미님께 보낼 변경 요청서를 docs/AI_BYOK_REQUEST.md로
- ./mvnw test, npm run build, 커밋

## 12. 카카오톡으로 리포트 보내기 (배포 후)
리포트에서 "카카오톡으로 받기"를 누르면 역삼언니 카카오톡 채널에서 리포트 PDF 링크가 오게 해줘. 나중에 같은 채널로 이벤트도 할 예정이야.

[기림이 먼저 준비]
- 사업자등록, 카카오톡 채널 개설과 비즈니스 인증, 알림톡 발송 업체 가입, 알림톡 문구 심사
- 11번 배포(https 주소)

[이미 있는 것 (이메일로 받기, 2026-12-23)]
- 24시간 토큰 링크(`/r/:token`), 발송 기록(`report_send`, `channel` 칸 있음), 요청 키, 회원별·리포트별 제한은 그대로 쓰기
- 보내는 부분만 `ReportSender`를 구현한 `AlimtalkSender`로 추가하고, `ReportSendService`에서 채널을 고르게 하기
- 예비 Gmail(`MAIL2_*`)은 메일에만 해당. 알림톡이 실패하면 "이메일로 받기"를 안내

[시작할 때 확인]
- 카카오 공식 문서로 지금 정책·요금·심사 조건을 확인하고 정리해서 보여줘 (알림톡, 챗봇, 광고 메시지)
- 알림톡을 못 쓰는 상황이면 대안: 화면에 일회용 코드 → 사용자가 채널 챗봇에 코드 입력 → 챗봇이 링크로 답장 (전화번호 필요 없음)

[전화번호]
- 가입할 때 이미 필수로 받음(`member.phone`, 숫자만). 게스트는 없으니 "카카오톡으로 받기"를 누를 때 입력받기
- 문자 인증은 하지 않음. 가입할 때처럼 번호 확인 창(`PhoneConfirm.vue`)으로 확인. 번호 수정은 마이페이지
- 잘못된 번호로 갈 수 있으니 알림톡 문구와 링크 첫 화면에 이름·시술 내용을 넣지 않기
- 암호화해서 저장, 로그에서는 가운데 가리기
- 한 번호를 여러 계정에서 쓸 수 있게 할지 설계 때 정하기

[리포트 링크]
- 지금 PDF는 화면(`frontend/src/pdf.js`)에서 만들고 서버에는 없음 → 보낼 때만 서버에 올려 임시 보관
- 카카오톡 안에서는 로그인이 이어지지 않으므로 로그인 없이 열리는 주소. 추측할 수 없는 토큰, DB에는 해시만, 24시간 뒤, 또는 탈퇴하면 바로 파일까지 삭제
- 얼굴 사진은 기본으로 빼고, 사용자가 고르면 넣기
- 검색에 걸리지 않게(noindex), 캐시 금지

[보내기]
- POST /api/reports/{id}/kakao: 내 리포트인지 확인, 하루 발송 한도, 연속 클릭에도 한 번만 발송
- 발송 상태(PENDING/SENT/FAILED) 저장하고 화면에 표시. 실패하면 지금처럼 PDF 저장으로 안내
- 키는 환경변수로만. deploy/.env.example, deploy/docker-compose.yml, README에 추가

[동의와 이벤트]
- "리포트 전송용 번호 이용"과 "이벤트·광고 수신(선택)" 동의를 따로 받고 시각 저장. 광고는 거부해도 리포트는 받을 수 있게
- 이벤트 발송은 이번에 만들지 않기. 병원 할인·시술 연결 이벤트는 의료법(환자 유인·알선) 확인이 먼저

[진행]
- 설계(흐름, 테이블, API, 비용)를 먼저 보여주고 내가 확인하면 구현
- ReportServiceImpl은 건드리지 마
- 테스트: 남의 리포트, 번호 없는 게스트, 만료된 링크, 중복 클릭, 발송 실패 (카카오 서버는 가짜로)
- ./mvnw test, npm run build. 기능 단위로 커밋
