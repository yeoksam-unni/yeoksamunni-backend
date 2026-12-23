# 부하테스트 (중복 요청과 호출 한도)

진짜 AI 대신 **가짜 AI 서버**를 붙이고, **k6**로 같은 요청을 동시에 20건 보내서
AI 호출 수, 저장된 리포트 수, 한도를 넘어 통과한 건수를 잰다. 수정 전과 후를 **같은 조건**으로 잰다.

## 준비 (처음 한 번)
```bash
brew install k6
```

## 측정 순서
1. 기준 코드 확인: 수정 전 측정이면 `git checkout before-idempotency`
2. 가짜 AI 서버 켜기 (터미널 1)
   ```bash
   python3 tools/fake-ai/fake_ai.py          # 8001번, 5초 지연
   ```
3. Spring을 가짜 서버에 붙여서 켜기 (터미널 2). MySQL은 켜져 있어야 함
   ```bash
   SPRING_PROFILES_ACTIVE=local ENGINE_URL=http://localhost:8001 ./mvnw spring-boot:run
   ```
   `local` 프로필은 k6가 이메일 인증을 건너뛰고 가입하는 API(`/api/auth/email/test-verify`)를 켬. 시작 스크립트와 배포에서는 켜지 않음
4. 측정 (터미널 3)
   ```bash
   k6 run tools/k6/report.js      # 시나리오 1: 같은 리포트 생성 20건 동시
   k6 run tools/k6/pursuit.js     # 시나리오 2: 다른 문장 보기(한도 3) 20건 동시
   ```
5. 선택 항목 실패: 가짜 서버를 `FAIL=/mood/now:500 python3 tools/fake-ai/fake_ai.py`로 다시 켜고
   `k6 run -e N=1 tools/k6/report.js` → 리포트가 저장되는지 확인

## 기록할 것 (노션 "중복 요청과 호출 한도 문제" 표)
| 시나리오 | 볼 값 |
| --- | --- |
| 1 | 결과의 "DB에 저장된 리포트", "AI 호출 합계", `http_req_duration` p(95), `reports_failed` |
| 2 | `pursuit_passed`(한도 3이면 3이어야 정상), `pursuit_limited`, "AI /mood/pursuit 호출" |
| 5 | 요청이 성공했는지, 리포트에 지금 분위기가 비어 있는지 |

측정 환경도 같이 적기: 맥 사양, MySQL 버전, DB 커넥션 풀(Hikari 기본 10), 가짜 서버 지연 5초, 동시 요청 수.

## 주의
- 가짜 서버는 Spring이 쓰는 경로만 흉내 낸다 (/face-shape, /mood/now, /mood/pursuit, /report, /report/questions, /rag/ask)
- 시나리오 2의 요청은 리포트의 지금 분위기와 같은 분위기를 보내서 "다른 문장 보기"로 처리된다
- 수정 후 측정은 같은 명령, 같은 N, 같은 지연으로
