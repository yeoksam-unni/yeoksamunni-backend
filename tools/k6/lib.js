// k6 공통: 회원가입·로그인, 세션 쿠키, 가짜 AI 호출 수
import http from 'k6/http'

export const API = __ENV.API || 'http://localhost:8080'
export const FAKE = __ENV.FAKE || 'http://localhost:8001'
const JSON_HEADERS = { 'Content-Type': 'application/json' }

// 매번 새 계정으로 로그인하고 세션 쿠키 값을 돌려줌
// 이메일 인증은 local 프로필에만 있는 API로 건너뜀
export function login() {
  const email = `k6-${Date.now()}@test.com`
  const password = 'password123'
  const verified = http.post(`${API}/api/auth/email/test-verify`, JSON.stringify({ email }), { headers: JSON_HEADERS })
  if (verified.status !== 204) throw new Error(`인증 건너뛰기 실패(${verified.status}). Spring을 SPRING_PROFILES_ACTIVE=local 로 켰는지 확인하세요`)
  http.post(`${API}/api/members/signup`, JSON.stringify({ password, nickname: 'k6', gender: 'F', phone: '01000000000', privacyAgreed: true }), { headers: JSON_HEADERS })
  const res = http.post(`${API}/api/members/login`, JSON.stringify({ email, password }), { headers: JSON_HEADERS })
  const session = res.cookies.JSESSIONID && res.cookies.JSESSIONID[0].value
  if (!session) throw new Error(`로그인 실패: ${res.status} ${res.body}`)
  return session
}

export function params(session) {
  return { headers: { ...JSON_HEADERS, Cookie: `JSESSIONID=${session}` }, timeout: '120s' }
}

export function resetCount() {
  const res = http.post(`${FAKE}/count/reset`)
  if (res.status !== 200) throw new Error(`가짜 AI 서버(${FAKE})에 연결하지 못했어요. 먼저 켜세요`)
}

export function aiCount() {
  return JSON.parse(http.get(`${FAKE}/count`).body)
}

// 리포트 생성 요청 본문. image와 landmarks를 넣어 AI 네 경로(/face-shape, /mood/now, /mood/pursuit, /report)를 모두 부름
export const REPORT_BODY = JSON.stringify({
  edits: [{ filterCode: 'F1_jaw_lift', strength: 5 }, { filterCode: 'F13_glow', strength: 6 }],
  budget: 'EFFECT',
  title: 'k6 부하테스트',
  image: 'data:image/jpeg;base64,AAAA',
  landmarks: [[0.5, 0.5, 0]],
  moodConsent: true,
})
