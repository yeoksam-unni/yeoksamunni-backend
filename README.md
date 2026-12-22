# 역삼언니 Backend

- Spring Boot 4.1 / Java 25 / Maven
- MyBatis / MySQL
- 세션 로그인

## 구조
```
src/main/java/com/yeoksamunni
├─ member/        회원가입·로그인 (controller / service / dao / dto)
├─ catalog/       매핑표 조회: 부위 → 필터 → 시술·가격
├─ face/          Python AI 서버 호출 (AiEngineClient), 얼굴 분석·보정, 관상
├─ report/        상담 리포트 CRUD (추천·추구미·요약은 AI 결과를 저장)
├─ chat/          리포트 챗봇, 피부과에서 물어볼 질문
├─ schedule/      시술 캘린더
├─ post/          수다방 게시판과 댓글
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
| POST | /api/members/signup | 회원가입 | X |
| POST | /api/members/login | 로그인 (JSESSIONID 발급) | X |
| POST | /api/members/logout | 로그아웃 | X |
| GET | /api/members/me | 내 정보 | O |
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
| GET, POST | /api/reports/{id}/chat | 챗봇 대화 보기, 질문하기 | O |
| POST | /api/reports/{id}/questions | 피부과에서 물어볼 질문 정리 | O |
| GET, POST | /api/schedules | 일정 보기(?month=2026-12), 추가 | O |
| PUT, DELETE | /api/schedules/{id} | 일정 수정, 삭제 | O |
| GET, POST | /api/posts | 글 목록(?procedureId=, ?mine=true, ?page=), 쓰기 | O |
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

처음 실행하면 AI 레포 받기, 파이썬 가상환경과 패키지, 얼굴 모델, GMS 키 입력(.env, git에 안 올라감)까지 자동으로 합니다.
MySQL은 켜진 것이 있으면 그대로 쓰고(ssafy/ssafy), 없으면 `docker-compose.yml`로 띄웁니다. 브라우저는 http://localhost:5173

JDK 25, Node.js, Python 3.12, git이 없으면 물어보고 설치합니다 (맥 Homebrew, 윈도우 winget). MySQL이 없으면 Docker Desktop만 직접 설치하세요.
따로 켜기: `docker compose up -d` → AI 레포에서 `uvicorn engine_server:app --port 8000` → `./mvnw spring-boot:run` (윈도우 `mvnw.cmd`) → `frontend`에서 `npm run dev`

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
