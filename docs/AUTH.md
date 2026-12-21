# 로그인 구현 메모

## 지금 구조 (세션 로그인)

```
POST /api/members/signup   회원가입 (BCrypt 암호화 저장)
POST /api/members/login    로그인 → 세션에 loginMember 저장, JSESSIONID 쿠키 발급
POST /api/members/logout   세션 삭제
GET  /api/members/me       내 정보 (로그인 필요)
```

```
member/
├─ controller/MemberController   요청·응답, 세션 처리
├─ service/MemberService(Impl)   가입 중복 확인, 비밀번호 암호화·비교
├─ dao/MemberDao                 MyBatis 매퍼 인터페이스
└─ dto/                          Member, SignupRequest, LoginRequest, MemberResponse
common/
├─ config/WebConfig              CORS, 인터셉터 등록, PasswordEncoder 빈
├─ interceptor/LoginInterceptor  /api/** 중 로그인 필요한 요청 확인 → 없으면 401
└─ exception/                    400 / 401 / 409 응답 통일
resources/
├─ schema.sql                    member 테이블 (실행 시 자동 생성)
└─ mapper/MemberMapper.xml
```

- 로그인이 필요 없는 경로는 `WebConfig.excludePathPatterns`에 추가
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
