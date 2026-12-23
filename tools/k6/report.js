// 시나리오 1: 같은 사용자가 같은 리포트 생성 요청을 동시에 N건 보냄 (재전송·연타 흉내)
// 실행: k6 run tools/k6/report.js   (동시 요청 수: -e N=20)
import http from 'k6/http'
import { check } from 'k6'
import { Counter } from 'k6/metrics'
import { API, aiCount, login, params, REPORT_BODY, resetCount } from './lib.js'

const N = Number(__ENV.N || 20)
const created = new Counter('reports_created')
const failed = new Counter('reports_failed')

export const options = {
  scenarios: { same_request: { executor: 'shared-iterations', vus: N, iterations: N, maxDuration: '3m' } },
}

export function setup() {
  const session = login()
  resetCount()
  return { session }
}

export default function ({ session }) {
  const res = http.post(`${API}/api/reports`, REPORT_BODY, params(session))
  const ok = check(res, { '201 또는 200': (r) => r.status === 200 || r.status === 201 })
  ok ? created.add(1) : failed.add(1)
  if (!ok) console.log(`실패 ${res.status}: ${res.body}`)
}

export function teardown({ session }) {
  const list = JSON.parse(http.get(`${API}/api/reports`, params(session)).body)
  const count = aiCount()
  console.log('==================== 결과 ====================')
  console.log(`보낸 요청: ${N}건`)
  console.log(`DB에 저장된 리포트: ${list.length}개`)
  console.log(`AI 호출 합계: ${count.total}번 ${JSON.stringify(count.paths)}`)
  console.log('응답 시간(p95)과 실패 수는 아래 http_req_duration, reports_failed')
}
