# API

[← README](../README.md)

## 목록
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

## 예전 추천 규칙 (recommend/service/RecommendCalculator)
1. 편집 기록(필터, 강도 0~10)마다 `filter_procedure`에서 조건이 맞는 줄만 사용
   - `STRENGTH_GTE` / `STRENGTH_LT`: 강도 기준, `BUDGET`: 예산 선호 기준
2. 점수 = 가중치 × 강도. 같은 시술이 여러 필터에 걸리면 합산
3. `pick_group`이 같은 시술은 대표 1개만, 나머지는 대안
   - EFFECT(효과 위주, 기본값): 점수 최고
   - VALUE(가성비): 그룹 최고 점수의 50% 이상 중 최저가
4. 점수 높은 순 정렬. 리포트 저장 시 그 시점 결과를 `report_procedure`에 스냅샷으로 저장

Postman: `postman/yeoksam-unni.postman_collection.json` Import → **회원** 폴더 순서대로 실행
