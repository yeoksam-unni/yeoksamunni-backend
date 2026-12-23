# 기능 정리 (2026-12-23 코드 기준)

백엔드 `3df3f0d`, AI 레포 `5aa86ea`의 코드를 읽고 정리한 문서. 진행 상황과 남은 일은 [HANDOFF.md](HANDOFF.md).

## 읽는 법
- **화면 경로**: hash 라우터라 실제 주소는 `/#/경로`. `/opening`, `/login`, `/signup`, `/password` 말고는 모두 로그인(게스트 포함) 필요
- **AI**: Spring이 부르는 Python AI 서버(8000) 경로. 화면은 AI를 직접 부르지 않음
- **GMS**: AI 서버가 다시 부르는 외부 Claude API(`gms.ssafy.io`). 토큰이 드는 호출
- **담당**: git 커밋 작성자 기준. `rimdorim` = 기림, `ia0331` = 주미. AI 레포의 코드는 전부 주미 커밋이라, AI 경로를 쓰는 기능은 "화면·백엔드 / AI"로 나눠 적음. 커밋으로 알 수 없는 것은 "확인 필요"

## 한눈에 보기
| 기능 | 화면 경로 | AI 서버 | GMS | 담당 |
| --- | --- | --- | --- | --- |
| 1. 오프닝·사용 방법 | `/opening`, `/guide` | - | - | 기림 |
| 2. 회원·게스트 | `/signup`, `/login`, `/password`, `/my` | - | - | 기림 |
| 3. 홈·마이 | `/`, `/my` | - | - | 기림 |
| 4. 얼굴 디자인 | `/design` | `/analyze`, `/render`, `/chugumi/start` | - | 공동 (화면·백엔드 기림 / AI 주미) |
| 5. 매핑표 | `/design`, `/calendar`, `/posts` 등에서 사용 | - | - | 공동 (코드 기림 / 원본 표 주미) |
| 6. 상담 리포트 | `/result`, `/reports/:id` | `/face-shape`, `/mood/now`, `/mood/pursuit`, `/report` | O | 공동 (화면·백엔드 기림 / AI 주미) |
| 7. 챗봇·상담 질문·PDF | `/reports/:id/chat`, `/chat` | `/rag/ask`, `/report/questions` | 조건부 | 공동 (화면·백엔드 기림 / AI 주미) |
| 8. 관상·닮은 연예인 | `/fortune` | `/face-shape`, `/lookalike` | - | 공동 |
| 9. 시술 캘린더 | `/calendar` | - | - | 기림 |
| 10. 수다방·발표 질문함 | `/posts`, `/posts/new`, `/posts/:id`, `/posts/:id/edit`, `/questions` | - | - | 기림 |
| 11. 크레딧·테스트 결제 | `/credits`, `/pay` | - | - | 기림 |
| 12. 실행·배포·부하테스트 | - | - | - | 기림 (`start.ps1`은 공동) |

## 기능별

### 1. 오프닝·사용 방법
- 화면: `/opening`(OpeningView, `opening.js`), `/guide`(GuideView, `guide.js`). 디자인에 처음 들어가면 `/guide`부터 보여줌
- API·테이블·외부 호출: 없음
- 담당: 기림

### 2. 회원 (세션 로그인, 이메일 인증, 게스트)
- 화면: `/signup`(이메일 → 인증번호 → 정보 입력), `/login`, `/password`(비밀번호 찾기), 둘러보기 버튼은 `/opening`·`/login`, 로그아웃은 `/my`
- API: `POST /api/auth/email/send`·`verify`, `GET /api/auth/email/status`, `POST /api/members/signup`·`login`·`logout`·`guest`·`password/reset`, `GET /api/members/me`, `GET·PUT /api/members/me/phone`, `POST /api/members/me/withdraw`
- 테이블: `member`(비밀번호는 BCrypt, 게스트는 `is_guest`, 전화번호 `phone`은 가입할 때 필수·게스트는 NULL, 동의 시각 `privacy_agreed_at`), `email_verification`, `email_send_limit`, `guest_usage`, `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`(세션 14일)
- 외부 호출: Gmail SMTP
- 담당: 기림. 회원 응답은 관상에 성별을 넘기면서 주미도 수정함(`11a0cc2`). 구조 설명은 [AUTH.md](AUTH.md)

### 3. 홈·마이
- 화면: `/`(HomeView), `/my`(MyView)
- API: 홈 `GET /api/schedules`, `GET /api/posts` / 마이 `GET /api/reports`, `GET /api/schedules`, `GET /api/posts?mine=true`
- 테이블: `report`, `schedule`, `post` 조회
- 외부 호출: 없음
- 담당: 기림

### 4. 얼굴 디자인 (부위 나누기 → 보정)
- 화면: `/design`(DesignView). 상태는 `design.js`, 얼굴 처리는 `face/`
- API와 AI 경로

  | API | AI 서버 | 하는 일 |
  | --- | --- | --- |
  | `POST /api/faces/analyze` | `/analyze` | 사진 → 자른 사진, 얼굴 점 468개, 부위 그림(regions)·색 표(labels) |
  | `POST /api/faces/render` | `/render` | 필터 강도 → 보정한 사진, 칠한 면적(areas) |
  | `POST /api/faces/chugumi` | `/chugumi/start` | 추구미 사진 → 시작 강도 |
  | `GET /api/catalog/regions` | - | 부위별 필터 목록 |

- 테이블: `region`, `edit_filter`, `filter_region` 조회. 사진과 편집 상태는 저장하지 않음(새로고침하면 사라짐)
- GMS: 없음 (MediaPipe와 자체 필터)
- 부위 그리기: AI가 regions를 보내면 `face/regions.js`가 테두리로 바꿔서 쓰고, 없는 부위만 `face/areas.js`의 얼굴 점 묶음으로 그림
- 담당: 화면·백엔드 기림 / 얼굴 분석·필터 엔진 주미

### 5. 매핑표 (부위 → 필터 → 시술·가격)
- 화면: 전용 화면 없음. 디자인(부위·필터), 캘린더·수다방(시술 목록)에서 사용
- API: `GET /api/catalog/regions`, `GET /api/catalog/procedures`
- 화면에서 안 쓰는 API: `GET /api/catalog/regions/{regionCode}/filters`, `GET /api/catalog/filters/{filterCode}/procedures`, `GET /api/catalog/procedures/{id}`, `POST /api/recommendations`(예전 추천 규칙)
- 테이블: `region`, `edit_filter`, `filter_region`, `procedure_info`, `procedure_price`, `filter_procedure`. `data.sql`이 실행할 때마다 덮어씀
- 외부 호출: 없음
- 담당: 코드·SQL 기림 / 원본 노션 표 주미(HANDOFF.md 기준). 표의 근거 출처는 확인 필요

### 6. 상담 리포트
- 화면: `/result`(만들기), `/reports/:id`(보기·수정·삭제·이메일로 받기), `/r/:token`(메일로 받은 링크), 목록은 `/my`
- API와 AI 경로

  | API | AI 서버 | 비고 |
  | --- | --- | --- |
  | `POST /api/reports` | `/face-shape`, `/mood/now`, `/mood/pursuit` 동시 호출 → `/report` | 한 건에 최대 4번 |
  | `GET /api/reports`, `GET /api/reports/{id}` | - | 본인 것만, 남의 것은 404 |
  | `PATCH /api/reports/{id}` | - | 소제목·메모 |
  | `PUT /api/reports/{id}/pursuit` | `/mood/pursuit` | 문장을 직접 쓰면 AI를 부르지 않음 |
  | `DELETE /api/reports/{id}` | - | |
  | `POST /api/reports/{id}/email` | - | 24시간 링크를 Gmail로 보냄. 요청 키 필수 |
  | `GET /api/shared-reports` | - | 메일 링크(`/r/:token`)용. 로그인 없이 토큰으로 그 리포트만, 메모는 뺌 |

- 테이블: `report`, `report_edit`, `report_procedure`(저장 시점 추천), `report_question`, `report_send`(메일 발송 기록과 링크 토큰 해시). 이름 → id 변환에 `procedure_info`, 예전 리포트 가격에 `procedure_price`
- GMS: `/mood/now`(동의했을 때만 원본 사진 전송), `/mood/pursuit`, `/report`의 이유·요약. 추천 자체는 규칙 계산(`recommend.py`). GMS만 실패하면 AI 서버가 준비된 문장으로 답함
- 담당: 화면·백엔드 기림 / 추천·문장 생성 주미

### 7. 챗봇·피부과에서 물어볼 질문·PDF
- 화면: `/reports/:id/chat`(ChatView). PDF는 `/reports/:id`에서도 받음(`report.js`, `pdf.js`)
- API와 AI 경로

  | API | AI 서버 | 비고 |
  | --- | --- | --- |
  | `GET /api/reports/{id}/chat` | - | 지난 대화 |
  | `POST /api/reports/{id}/chat` | `/rag/ask` | 최근 대화 2개를 같이 보냄 |
  | `POST /api/reports/{id}/questions` | `/report/questions` | PDF를 받을 때 호출. 챗봇 질문이 없으면 추천 시술로 기본 질문 |

- 테이블: `chat_message`(전화번호 등을 가린 질문만 저장), `report_question`
- GMS: `RAG_GMS_ENABLED=1`일 때만, 질문 종류에 따라 호출(기본 모델 Haiku). 꺼져 있거나 실패하면 찾은 문서와 준비된 문장으로 답함
- PDF: 브라우저에서 캔버스로 그림. 서버·외부 라이브러리 없음
- 담당: 화면·백엔드·PDF 기림 / RAG·개인정보 가리기·질문 정리 주미

### 8. 관상·닮은 연예인
- 화면: `/fortune`(FortuneView). 디자인에서 쓰던 사진이 있으면 이어서 씀
- API: `POST /api/faces/fortune` (새 사진이면 먼저 `POST /api/faces/analyze`)
- AI: `/face-shape`, `/lookalike`(ArcFace, 회원 성별 전달)
- 테이블: 없음. 결과를 저장하지 않음. 성별은 세션의 회원 정보
- GMS: 없음. 풀이는 `FortuneService`에 정해둔 문구
- 담당: 공동. 기본 관상·화면은 기림, 닮은 연예인(AI·백엔드·화면)은 주미, 연예인 사진은 둘 다 추가

### 9. 시술 캘린더
- 화면: `/calendar`(CalendarView). 회복 기간 표시는 `downtime.js`
- API: `GET /api/schedules?month=2026-12`(없으면 다가오는 일정), `POST /api/schedules`, `PUT`·`DELETE /api/schedules/{id}`, `GET /api/catalog/procedures`
- 테이블: `schedule`, `procedure_info`(이름·유지·회복 문구)
- 외부 호출: 없음
- 담당: 기림

### 10. 수다방·발표 질문함
- 화면: `/posts`, `/posts/new`, `/posts/:id`, `/posts/:id/edit`, `/questions`(질문함. 5초마다 갱신, `?big=1`은 발표 화면용 큰 글씨)
- 글은 `post.board`로 나눔: `TALK`(기본)·`QUESTION`. 게스트는 질문함에만 쓰고 지울 수 있음. 다른 글과 댓글은 서버가 403 `MEMBER_ONLY`
- API: `GET`(`?board=QUESTION`, 없으면 수다방)·`POST /api/posts`, `GET`·`PUT`·`DELETE /api/posts/{id}`, `POST /api/posts/{id}/comments`, `DELETE /api/posts/{id}/comments/{commentId}`, `GET /api/catalog/procedures`
- 테이블: `post`, `post_comment`, `member`(닉네임), `procedure_info`
- 외부 호출: 없음
- 담당: 기림

### 11. 크레딧·테스트 결제
- 화면: `/credits`(CreditView: 잔액, 충전, 내역), `/pay`(PayResultView: 결제창에서 돌아온 곳, 로그인 없이 열림), `/my`에 잔액과 최근 내역
- API: `GET /api/credits`, `GET /api/credits/ledger`, `GET /api/payments/products`, `POST /api/payments/orders`, `GET /api/payments/orders/{orderId}`, `POST /api/payments/confirm`
- 테이블: `credit_ledger`(추가만 하는 원장, 잔액은 합계), `credit_use`(AI 호출 한 건의 차감 상태), `payment_order`, `chat_message.request_key`
- 외부 호출: 토스페이먼츠 결제창(브라우저), 승인·조회 API(Spring). 테스트 키만 됨
- 담당: 기림

- 내 GMS 키: `/my`에서 입력·삭제, `GET`·`PUT`·`DELETE /api/members/me/gms-key`. 테이블 없음(서버 메모리). 외부 호출은 GMS(키 확인). AI 서버가 헤더를 받을 때까지 꺼 둠

### 12. 실행·배포·부하테스트
- 실행: `scripts/start.command`(맥), `scripts/start.bat`·`start.ps1`(윈도우). 상태 확인 `GET /api/health`
- 배포: `deploy/` (MySQL + AI + Spring + Caddy)
- 부하테스트: `tools/fake-ai`(가짜 AI 서버), `tools/k6`. 방법은 `tools/README.md`
- 담당: 기림. `start.ps1`은 주미도 수정함(한글 경로, ArcFace 모델 받기)

## 알려진 한계

### 리포트
- 요청 키, 재시도 한도, 지금 분위기 실패 처리는 구현됨. 남은 한계는 HANDOFF.md "리뷰에서 남긴 것"
- 얼굴형(`/face-shape`) 호출이 실패하면 리포트 전체가 실패함 (크레딧은 환불)
- 다른 문장 보기 한도(3번)는 같은 분위기에만 걸림. 분위기를 바꾸면 횟수는 안 세고 크레딧만 차감

### AI 호출
- 리포트 생성·챗봇·다른 문장 보기는 크레딧으로 제한됨. 분석·보정·관상은 정식 회원에게 제한 없음
- AI 서버 응답은 60초까지 기다림(연결은 3초). 재시도 없음

### 얼굴 디자인
- 브러시로 칠하는 기능이 없어 주름·모공·흉터 필터는 부위 전체를 칠한 것으로 보냄 (`face/draw.js`의 TODO)
- 이마·미간 비율(`wrinkle_share`)을 `/render`에서 받지도, `/report`로 보내지도 않음
- 부위 기준 파일은 AI 레포 git에 없고 각자 컴퓨터에만 있음. 파일이 없는 환경과 배포에서는 얼굴 점 방식으로 그림
- 예시 얼굴 `portrait.jpg`가 git에 없음. 새로 받은 환경과 배포에서는 홈 이미지가 깨지고 디자인 첫 화면에 사진 오류가 나옴

### 닮은 연예인
- ArcFace 모델(`arcface_r50.onnx`)은 git에 없음. `start.ps1`만 자동으로 받고 `start.command`와 `deploy/`는 받지 않음. 없으면 관상만 나옴

### 그 밖에
- 리포트 메모는 API와 PDF에는 있지만 화면에 입력칸이 없음
- 사진을 저장하지 않아서 새로고침하거나 다시 들어온 리포트와 PDF에는 사진이 없음
- 회복 기간은 `data.sql` 문구를 해석한 값이라 문구 형식이 바뀌면 `downtime.js`도 바꿔야 함
- 자동 테스트는 백엔드 일부(회원·이메일 인증·게스트·세션, 예전 추천 규칙, 리포트, 상태 확인)뿐. 화면·챗봇·캘린더·수다방·관상 테스트는 없음

## TODO
자세한 내용과 진행 체크는 HANDOFF.md "남은 일"에서 관리.
- [ ] 리포트 재시도 한도, 멱등성, 지금 분위기 실패 처리 (기림) → 같은 조건으로 수정 후 측정
- [x] 화면 부위 영역(`areas.js` → regions): 확인 완료, 앞머리로 나뉜 이마만 보완 (2026-12-23)
- [ ] 배포 환경의 부위 기준 파일, ArcFace 모델 전달 방법
- [ ] 브러시 칠하기와 `wrinkle_share` 연결
- [ ] `portrait.jpg`, `guide/1~4.jpg` 출처 확인과 교체. `public/welcome.jpg`는 git에서 뺀 `portrait.jpg`와 같은 파일인데 git에 올라가 있고 코드에서 쓰지 않음 → 같이 정리
- [ ] `data.sql` 근거 출처 (주미 확인)
- [ ] 편집 강도 범위 0~10 확인 (`EditItem.java`의 TODO. AI 서버도 0~10으로 자름)
- [ ] GMS 실제 문구 확인, 오라클 배포, QR 사진 올리기
