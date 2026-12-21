# 역삼언니 Backend

- Spring Boot 3.5 / Java 25 / Maven
- MyBatis / MySQL
- 세션 로그인

## 구조
```
src/main/java/com/yeoksamunni
├─ member/        회원가입·로그인 (controller / service / dao / dto)
├─ catalog/       매핑표 조회: 부위 → 필터 → 시술·가격
├─ recommend/     규칙 기반 시술 추천 (RecommendCalculator)
├─ report/        상담 리포트 CRUD (편집 기록 + 추천 결과 저장)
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
| GET | /api/catalog/procedures/{id} | 시술 상세 + 가격 옵션 | X |
| POST | /api/recommendations | 추천 미리보기 (저장 안 함) | X |
| POST | /api/reports | 리포트 저장 (추천 계산 포함) | O |
| GET | /api/reports | 내 리포트 목록 | O |
| GET | /api/reports/{id} | 리포트 상세 | O |
| PATCH | /api/reports/{id} | 메모 수정 | O |
| DELETE | /api/reports/{id} | 리포트 삭제 | O |

IntelliJ HTTP 테스트: `http/member.http`, `http/report.http`

## 추천 규칙 (recommend/service/RecommendCalculator)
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
