# 로그인 구현 메모

## 지금 구조 (세션 로그인)

```
POST /api/auth/email/send        인증번호 보내기 (SIGNUP / PASSWORD_RESET)
GET  /api/auth/email/status      이 세션에서 보낸 메일의 발송 상태
POST /api/auth/email/verify      인증번호 확인 → 세션에 인증된 이메일 저장 (30분)
POST /api/members/signup         회원가입 + 로그인 (인증된 이메일이 세션에 있을 때만). 전화번호·개인정보 동의(privacyAgreed) 필수, 응답에 전화번호는 넣지 않음
POST /api/members/password/reset 비밀번호 재설정 (위와 같음)
POST /api/members/guest          둘러보기: 게스트 회원을 만들고 로그인
POST /api/members/login          로그인 → 세션에 loginMember 저장, JSESSIONID 쿠키 발급
POST /api/members/logout         세션 삭제
GET  /api/members/me             내 정보 (로그인 필요)
GET, PUT /api/members/me/phone   내 전화번호 보기·바꾸기 (게스트는 403)
POST /api/members/me/withdraw    회원 탈퇴 {password}. 회원·기록·인증번호·모든 기기의 세션 삭제
```

```
auth/                            인증번호: EmailAuthService(발급·확인), EmailSendLimiter(한도), EmailDelivery(@Async 발송·결과 기록), AuthMailSender(메일 내용). 실제 발송과 예비 계정 전환은 `mail/MailGateway`
guest/                           GuestService(생성·정리), GuestInterceptor(횟수 제한), GuestIpLimiter
member/                          회원가입, 로그인, 게스트 → 회원 전환, 비밀번호 변경
common/session/LoginSession      세션에 넣고 빼는 곳. 권한이 바뀔 때마다 changeSessionId()
common/interceptor/LoginInterceptor  세션 확인 + 회원이 아직 유효한지 DB 확인 → 아니면 401
common/config/WebConfig          CORS, 인터셉터 등록, 로그인이 필요 없는 경로(PUBLIC)
```

### 세션
- MySQL의 `SPRING_SESSION`, `SPRING_SESSION_ATTRIBUTES`에 저장. 서버를 다시 켜도 유지됨. 만료된 세션은 10분마다 정리
- 세션에 넣는 클래스(`MemberResponse`, `VerifiedEmail`)는 직렬화됨. 필드를 바꾸면 배포 뒤 예전 세션의 새 필드는 기본값이 됨. `serialVersionUID`는 바꾸지 말 것
- 쿠키는 로그인할 때 14일로 정해지고 접속해도 늘어나지 않음 → 로그인하고 14일 뒤에는 다시 로그인
- `LoginInterceptor`가 요청마다 `member`를 한 번 조회: 지워진 회원, 24시간 지난 게스트, 비밀번호를 바꾸기 전에 로그인한 세션을 막음

### 이메일 인증
- 가입된 메일인지 응답으로 알 수 없음. 가입된 메일로 가입하면 "이미 가입됨" 메일이, 없는 메일로 비밀번호를 찾으면 아무 메일도 가지 않음
- 횟수(틀린 횟수, 발송 한도)는 모두 조건부 UPDATE로 셈 → 동시에 보내도 넘지 않음
- 발송은 다른 스레드(`EmailDelivery`)에서 하고 결과를 `email_verification.send_status`(PENDING/SENT/FAILED), `sent_at`에 기록. 자동으로 다시 보내지 않음
- 화면은 `GET /api/auth/email/status`를 2초마다 확인. 파라미터 없이 **세션에 저장된 마지막 요청 ID**로만 찾음 → 다른 세션의 상태는 볼 수 없음. 이 세션에서 보낸 기록이 없으면 `NONE`
- 상태로도 가입 여부가 드러나지 않게: 보낼 메일이 없는 경우(가입하지 않은 메일의 비밀번호 찾기)에도 메일 서버 접속은 똑같이 하고, 처음 3초는 결과와 상관없이 PENDING으로 답함
- FAILED면 1분 재전송 제한이 풀림(하루 5번에는 들어감). 1분 넘게 PENDING이면 서버가 꺼진 것으로 보고 FAILED로 답함

### 게스트
- `member.is_guest = 1`인 행. 가입하면 같은 행을 UPDATE 하므로 리포트·일정이 그대로 이어짐
- AI 횟수는 `application.yml`의 `yeoksam.guest.limits`. AI 기능을 새로 만들면 `GuestFeature`에도 추가
- IP 제한은 `request.getRemoteAddr()`만 씀. 배포에서는 caddy 고정 주소에서 온 요청일 때만 Tomcat이 X-Forwarded-For의 실제 주소로 바꿔줌. 헤더를 직접 읽지 말 것

- 로그인이 필요 없는 경로는 `WebConfig.PUBLIC`에 추가
- 프론트(React)는 Vite 프록시(`/api` → 8080)를 쓰므로 같은 출처라 쿠키가 그대로 붙음
  - 프록시 없이 직접 호출하면 `fetch(url, { credentials: 'include' })` 필요

## JWT로 바꾸고 싶을 때

### 먼저 결정: 정말 JWT가 필요한가?

| | 세션 (지금) | JWT |
| --- | --- | --- |
| 구현량 | 적음 (이미 완료) | 필터, 토큰 발급·검증, 만료·재발급 처리 |
| 로그아웃 | 세션 삭제로 즉시 | 토큰은 만료 전까지 유효 → 블랙리스트나 짧은 만료 필요 |
| 서버 여러 대 | 세션 공유 필요 (Redis 등) | 상태 없음 |
| 프론트 저장 | 쿠키 자동 | localStorage(XSS 위험) 또는 HttpOnly 쿠키 |
| 포트폴리오 | 기본 | "Spring Security + JWT 구현" 어필 가능 |

이 프로젝트는 서버 1대, 웹 1개라 **기능상 세션으로 충분**함.
JWT는 금융 IT 면접에서 인증·인가 질문 대비용으로 의미가 있으니, **리포트 CRUD까지 끝난 뒤 여유가 있으면** 바꾸는 순서 추천.

### 바꾸는 방법 (Spring Security + jjwt)

1. **의존성 추가** (pom.xml)
   - `spring-boot-starter-security` (지금의 `spring-security-crypto`는 이 안에 포함되므로 제거)
   - `io.jsonwebtoken:jjwt-api`, `jjwt-impl`, `jjwt-jackson` (0.12.x)
2. **JwtProvider** 클래스
   - `createAccessToken(memberId)`: subject = memberId, 만료 30분
   - `getMemberId(token)`, `validate(token)`
   - 비밀키는 `application.yml`이 아니라 환경변수로 (`${JWT_SECRET}`), 32바이트 이상
3. **JwtAuthenticationFilter** (`OncePerRequestFilter`)
   - `Authorization: Bearer <token>` 헤더 읽기 → 검증 → `SecurityContextHolder`에 인증 정보 저장
   - 지금 `LoginInterceptor`가 하던 역할을 대신함
4. **SecurityConfig**
   - `csrf().disable()`, `sessionManagement(STATELESS)`, `formLogin().disable()`
   - `/api/members/signup`, `/api/members/login`, `/api/health`만 `permitAll()`, 나머지 `authenticated()`
   - 필터 등록: `addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)`
   - 인증 실패 시 401 JSON을 내려주는 `AuthenticationEntryPoint`
5. **MemberController.login** 수정
   - 세션 저장 대신 `{ accessToken, member }` 반환
6. **컨트롤러에서 로그인 회원 꺼내기**
   - `@SessionAttribute` → `@AuthenticationPrincipal Long memberId`
7. **(선택) Refresh Token**
   - 4주 프로젝트에선 생략하고 Access Token 만료를 길게(예: 2시간) 잡아도 시연엔 충분

### 서비스 코드는 그대로
`MemberService`, `MemberDao`, 매퍼, 테이블은 세션이든 JWT든 바뀌지 않음.
바뀌는 건 "로그인 후 누구인지 기억하는 방법"(Controller의 세션 처리 + Interceptor → Filter) 뿐.
