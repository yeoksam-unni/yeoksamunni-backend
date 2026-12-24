<p align="center">
<img src="docs/images/hero.webp" alt="역삼언니: 남의 얼굴 말고, 내 얼굴의 추구미">
</p>

<p align="center">
<img src="https://img.shields.io/badge/Java_25-E76F00?style=flat-square&logo=openjdk&logoColor=white" alt="Java 25">
<img src="https://img.shields.io/badge/Spring_Boot_4.1-6DB33F?style=flat-square&logo=springboot&logoColor=white" alt="Spring Boot 4.1">
<img src="https://img.shields.io/badge/MyBatis-B71C1C?style=flat-square" alt="MyBatis">
<img src="https://img.shields.io/badge/MySQL_8.4-4479A1?style=flat-square&logo=mysql&logoColor=white" alt="MySQL 8.4">
<img src="https://img.shields.io/badge/Vue_3-42B883?style=flat-square&logo=vuedotjs&logoColor=white" alt="Vue 3">
<img src="https://img.shields.io/badge/FastAPI-009688?style=flat-square&logo=fastapi&logoColor=white" alt="FastAPI">
<img src="https://img.shields.io/badge/Docker-2496ED?style=flat-square&logo=docker&logoColor=white" alt="Docker">
</p>

<p align="center">
<a href="#주요-화면">주요 화면</a> ·
<a href="#문제와-해결">문제와 해결</a> ·
<a href="#구조">구조</a> ·
<a href="#빠른-시작">빠른 시작</a> ·
<a href="#문서">문서</a> ·
<a href="#팀-림주란">팀</a>
</p>

## 소개

피부과 상담에서 "어떻게 바꾸고 싶으세요?"라는 질문에 말로 답하기는 어렵습니다.
역삼언니는 **내 사진에서 바꾸고 싶은 부위를 직접 편집하고, 그 결과를 상담용 리포트로 정리해 주는** 모바일 웹 서비스입니다.

- **얼굴 디자인**: AI가 얼굴을 부위별로 나누고, 누른 부위에 맞는 편집 도구만 보여줍니다
- **상담 리포트**: 바꾼 곳과 관련된 시술, 비용, 유지·회복 기간을 정리합니다. PDF나 이메일로 받을 수 있습니다
- **챗봇**: 시술 문서를 찾아 출처와 함께 답하고, 물어본 내용을 의사에게 할 질문으로 정리합니다

> SSAFY 16기 관통 프로젝트 · 2인 · 4주 (2026.11.24 ~ 12.24)<br>
> 시연 서버는 2026년 12월 24일까지만 운영했습니다. 아래 화면은 종료 전 실제 서비스에서 캡처했고, 화면 속 얼굴은 AI로 만든 가상 인물입니다.

## 주요 화면

### 1. 얼굴 디자인 → 2. 리포트 → 3. 질문하기

<table>
<tr>
<td align="center"><img src="docs/images/07-design-upload.webp" width="235" alt="사진 올리기 화면"></td>
<td align="center"><img src="docs/images/08-design-region.webp" width="235" alt="부위 고르기 화면"></td>
<td align="center"><img src="docs/images/09-design-compare.webp" width="235" alt="편집하고 비교 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>사진 올리기</b><br><sub>올리거나 바로 촬영<br>사진은 저장하지 않음</sub></td>
<td align="center" valign="top"><b>부위 고르기</b><br><sub>AI가 나눈 부위를 누르면<br>그 부위의 도구만 표시</sub></td>
<td align="center" valign="top"><b>편집하고 비교</b><br><sub>강도 조절, 실행 취소<br>원본과 나란히 보기</sub></td>
</tr>
</table>

<table>
<tr>
<td align="center"><img src="docs/images/11-report.webp" width="235" alt="상담 리포트 화면"></td>
<td align="center"><img src="docs/images/12-report-procedures.webp" width="235" alt="관련 시술 화면"></td>
<td align="center"><img src="docs/images/13-chat.webp" width="235" alt="챗봇 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>상담 리포트</b><br><sub>요약, 전후 비교, 추구미 문장</sub></td>
<td align="center" valign="top"><b>관련 시술</b><br><sub>이유, 비용, 유지·회복 기간</sub></td>
<td align="center" valign="top"><b>챗봇</b><br><sub>문서를 찾아 출처와 함께 답변</sub></td>
</tr>
</table>

### 함께 쓰는 기능

<table>
<tr>
<td align="center"><img src="docs/images/05-home.webp" width="235" alt="홈 화면"></td>
<td align="center"><img src="docs/images/14-calendar.webp" width="235" alt="시술 캘린더 화면"></td>
<td align="center"><img src="docs/images/15-fortune.webp" width="235" alt="관상 AI 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>홈</b><br><sub>디자인, 캘린더, 수다방으로 이동</sub></td>
<td align="center" valign="top"><b>시술 캘린더</b><br><sub>회복 기간을 달력에 색으로 표시</sub></td>
<td align="center" valign="top"><b>관상 AI</b><br><sub>재미로 보는 얼굴형 풀이</sub></td>
</tr>
</table>

<details>
<summary><b>나머지 화면 보기</b> (오프닝, 회원, 마이, 크레딧, 수다방, 라이트 모드)</summary>
<br>

<table>
<tr>
<td align="center"><img src="docs/images/01-opening.webp" width="235" alt="오프닝 화면"></td>
<td align="center"><img src="docs/images/02-login.webp" width="235" alt="로그인 화면"></td>
<td align="center"><img src="docs/images/03-signup.webp" width="235" alt="회원가입 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>오프닝</b><br><sub>이메일 로그인 또는 둘러보기</sub></td>
<td align="center" valign="top"><b>로그인</b><br><sub>세션 14일 유지</sub></td>
<td align="center" valign="top"><b>회원가입</b><br><sub>이메일 6자리 인증번호</sub></td>
</tr>
</table>

<table>
<tr>
<td align="center"><img src="docs/images/04-password.webp" width="235" alt="비밀번호 찾기 화면"></td>
<td align="center"><img src="docs/images/10-result.webp" width="235" alt="리포트 만들기 화면"></td>
<td align="center"><img src="docs/images/17-my.webp" width="235" alt="마이 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>비밀번호 찾기</b><br><sub>이메일 인증 뒤 재설정</sub></td>
<td align="center" valign="top"><b>리포트 만들기</b><br><sub>바꾼 곳 확인, 추천 기준 선택</sub></td>
<td align="center" valign="top"><b>마이</b><br><sub>크레딧, 리포트, 일정, 내 글</sub></td>
</tr>
</table>

<table>
<tr>
<td align="center"><img src="docs/images/18-credits.webp" width="235" alt="크레딧 화면"></td>
<td align="center"><img src="docs/images/16-posts.webp" width="235" alt="수다방 화면"></td>
<td align="center"><img src="docs/images/19-home-light.webp" width="235" alt="라이트 모드 화면"></td>
</tr>
<tr>
<td align="center" valign="top"><b>크레딧</b><br><sub>기능별 비용과 사용 내역</sub></td>
<td align="center" valign="top"><b>수다방</b><br><sub>시술별 게시판, 발표 질문함</sub></td>
<td align="center" valign="top"><b>라이트 모드</b><br><sub>기기 설정에 맞추거나 직접 선택</sub></td>
</tr>
</table>

</details>

## 문제와 해결

### 중복 요청이 그대로 AI 비용이 되는 문제

리포트 한 건은 AI 서버를 최대 4번 부르고, 5초 지연을 둔 측정에서 약 10초가 걸렸습니다. 같은 요청이 겹치면 리포트가 여러 개 생기고 AI도 그만큼 더 불렸습니다.
AI 서버를 가짜 서버로 바꾸고, k6로 20건을 동시에 보내 수정 전후를 같은 조건으로 쟀습니다.

| 시나리오 | 수정 전 | 수정 후 |
| --- | --- | --- |
| 같은 리포트 생성 20건 동시 | 20개 저장, AI 호출 **80번** | 1개 저장, AI 호출 **4번** |
| 다른 문장 보기(한도 3번) 20건 동시 | **20건** 모두 통과 (갱신 손실) | **3건**만 통과 |
| 선택 항목(지금 분위기) AI 실패 | 리포트 전체 실패 (503) | 그 항목만 비우고 저장 (201) |

- **요청 키(`Idempotency-Key`)**: 처리 중이면 409, 끝났으면 처음 만든 리포트를 돌려줍니다. 리포트 저장과 키 완료를 한 트랜잭션으로 묶었습니다
- **조건부 UPDATE**: AI를 부르기 전에 횟수를 먼저 올리고, 실패하면 되돌립니다
- **장애 격리**: 꼭 필요하지 않은 AI 호출이 실패해도 리포트는 저장합니다

측정 방법과 환경: [tools/README.md](tools/README.md), [docs/HANDOFF.md](docs/HANDOFF.md)

### 그 밖의 설계

| 고민 | 선택 |
| --- | --- |
| 크레딧을 동시에 쓰면 잔액이 음수가 될 수 있음 | 추가만 하는 원장에 기록하고, 회원 행을 `SELECT ... FOR UPDATE`로 잠근 뒤 차감. AI가 실패하면 환불 |
| 결제 승인 결과를 모르는 경우 (타임아웃) | 실패로 처리하지 않고 `CONFIRMING`으로 둔 뒤 토스에 다시 조회 (테스트 결제만 지원) |
| 인증 메일로 가입 여부가 드러남 | 가입된 메일인지와 상관없이 같은 응답 |
| 서버를 다시 켜면 로그인이 풀림 | Spring Session을 MySQL에 저장 |
| 얼굴 사진은 민감함 | 분석에만 쓰고 저장하지 않음 |

## 구조

```mermaid
flowchart LR
    U["모바일 브라우저<br/>Vue 3"] -->|HTTPS| C[Caddy]
    subgraph D["Docker Compose"]
        C --> S["Spring Boot<br/>API + 화면"]
        S --> M[(MySQL)]
        S -->|X-Engine-Key| A["FastAPI<br/>얼굴 분석 · 추천 · RAG"]
    end
    A --> G["Claude API<br/>(SSAFY GMS)"]
    S --> E[Gmail SMTP]
    S --> T["토스페이먼츠<br/>(테스트)"]
```

화면은 AI 서버를 직접 부르지 않고, 인증·한도·크레딧 확인을 모두 Spring에서 거칩니다.

| 영역 | 기술 |
| --- | --- |
| 백엔드 | Java 25, Spring Boot 4.1, MyBatis, Spring Session JDBC, MySQL |
| 화면 | Vue 3, Vue Router, Vite, 홈 화면 앱(manifest) |
| AI ([별도 레포](https://github.com/yeoksam-unni/yeoksamunni-AI)) | Python, FastAPI, MediaPipe, ArcFace, RAG, Claude |
| 배포 | Docker Compose, Caddy, AWS |
| 테스트 | JUnit, WireMock, k6, 가짜 AI·메일 서버 |

<details>
<summary><b>패키지 구조</b></summary>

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

</details>

## 빠른 시작

두 레포를 같은 폴더에 두고 스크립트 하나로 MySQL, AI, Spring, 화면을 모두 켭니다. AI 레포가 없으면 스크립트가 받습니다.

```bash
git clone https://github.com/yeoksam-unni/yeoksamunni-backend.git
```

- **맥**: `scripts/start.command` 더블클릭
- **윈도우**: `scripts\start.bat` 더블클릭

켜지면 http://localhost:5173 을 엽니다. 필요한 프로그램, 키 설정, 테스트 방법은 [docs/SETUP.md](docs/SETUP.md)에 있습니다.

## 문서

| 문서 | 내용 |
| --- | --- |
| [SETUP.md](docs/SETUP.md) | 실행, 이메일, 결제, 홈 화면 앱, 테스트 |
| [API.md](docs/API.md) | API 목록, 예전 추천 규칙 |
| [FEATURES.md](docs/FEATURES.md) | 기능별 화면·API·테이블·담당, 알려진 한계 |
| [AUTH.md](docs/AUTH.md) | 로그인과 이메일 인증 구조 |
| [deploy/README.md](deploy/README.md) | Docker 배포 순서 |
| [tools/README.md](tools/README.md) | 부하테스트 방법 |

## 팀 림주란

| 이름 | 담당 |
| --- | --- |
| **기림** ([RimDoRim](https://github.com/RimDoRim)) | 백엔드, 화면, 배포, 부하테스트 |
| **주미** | AI 서버: 얼굴 분석·편집 엔진, 추천, 문장 생성, RAG |

<details>
<summary><b>컨벤션</b></summary>

- 브랜치: `main` ← `develop` ← `feat/기능명`, `fix/…`
- 커밋: `feat` `fix` `docs` `refactor` `test` `chore` (예: `feat: 회원가입 API 구현`)

</details>

---

<sub>의학적 진단이 아닌 참고 정보입니다. 비용과 효과는 병원과 개인에 따라 다르고, 편집한 사진은 시뮬레이션이라 실제 결과와 다릅니다. 시술 여부는 의료진과 상담해 주세요.</sub>
