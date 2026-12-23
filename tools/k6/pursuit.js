// 시나리오 2: 리포트 하나에 "다른 문장 보기"(한도 3번)를 동시에 N건 보냄
// 실행: k6 run tools/k6/pursuit.js   (동시 요청 수: -e N=20)
import http from 'k6/http'
import { Counter } from 'k6/metrics'
import { API, aiCount, login, params, REPORT_BODY, resetCount } from './lib.js'

const N = Number(__ENV.N || 20)
const passed = new Counter('pursuit_passed')
const limited = new Counter('pursuit_limited')
const other = new Counter('pursuit_other_error')

export const options = {
  scenarios: { same_report: { executor: 'shared-iterations', vus: N, iterations: N, maxDuration: '3m' } },
}

export function setup() {
  const session = login()
  const res = http.post(`${API}/api/reports`, REPORT_BODY, params(session))
  if (res.status !== 200 && res.status !== 201) throw new Error(`준비용 리포트를 만들지 못했어요: ${res.status} ${res.body}`)
  const report = JSON.parse(res.body)
  resetCount() // 리포트를 만들 때 부른 AI는 세지 않음
  return { session, id: report.id, types: report.pursuit ? report.pursuit.types : ['청순'] }
}

export default function ({ session, id, types }) {
  const res = http.put(`${API}/api/reports/${id}/pursuit`, JSON.stringify({ types }), params(session))
  if (res.status === 200) passed.add(1)
  else if (res.status === 400) limited.add(1)
  else { other.add(1); console.log(`기타 ${res.status}: ${res.body}`) }
}

export function teardown({ session, id }) {
  const report = JSON.parse(http.get(`${API}/api/reports/${id}`, params(session)).body)
  const count = aiCount()
  console.log('==================== 결과 ====================')
  console.log(`보낸 요청: ${N}건, 한도: 3번`)
  console.log('통과(200): pursuit_passed / 한도 초과(400): pursuit_limited (아래 지표)')
  console.log(`AI /mood/pursuit 호출: ${count.paths['/mood/pursuit'] || 0}번`)
  console.log(`DB에 남은 "남은 횟수": ${report.pursuit ? report.pursuit.retryLeft : '확인 필요'}`)
}
