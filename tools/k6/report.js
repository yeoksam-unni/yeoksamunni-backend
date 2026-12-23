// 시나리오 1: 같은 사용자가 같은 리포트 생성 요청을 동시에 N건 보냄 (재전송·연타 흉내)
// 실행: k6 run tools/k6/report.js                  20건이 모두 같은 Idempotency-Key (재전송 흉내)
//       k6 run -e KEYS=unique tools/k6/report.js   요청마다 다른 키 (비교용)
// 동시 요청 수: -e N=20
import http from 'k6/http'
import exec from 'k6/execution'
import { Counter } from 'k6/metrics'
import { API, aiCount, login, params, REPORT_BODY, resetCount } from './lib.js'

const N = Number(__ENV.N || 20)
const UNIQUE = __ENV.KEYS === 'unique'
const created = new Counter('reports_created')  // 201, 200
const failed = new Counter('reports_failed')    // 409(처리 중이라 막힘)는 빼고
// 요약에 따로 보여줄 응답 코드. 나머지는 '그 밖' (0은 시간 초과나 연결 실패)
const CODES = ['201', '200', '409', '422', '5xx', '그 밖']
const byCode = CODES.map((_, i) => new Counter(`reports_code_${i}`))

export const options = {
  scenarios: { same_request: { executor: 'shared-iterations', vus: N, iterations: N, maxDuration: '3m' } },
}

export function setup() {
  const session = login()
  resetCount()
  return { session, key: `k6-${Date.now()}` }
}

export default function ({ session, key }) {
  const options = params(session)
  options.headers['Idempotency-Key'] = UNIQUE ? `${key}-${exec.scenario.iterationInTest}` : key
  const res = http.post(`${API}/api/reports`, REPORT_BODY, options)
  const code = res.status >= 500 ? '5xx' : String(res.status)
  byCode[CODES.includes(code) ? CODES.indexOf(code) : CODES.length - 1].add(1)
  if (res.status === 200 || res.status === 201) created.add(1)
  else if (res.status !== 409) {
    failed.add(1)
    console.log(`실패 ${res.status}: ${res.body}`)
  }
}

export function teardown({ session }) {
  const list = JSON.parse(http.get(`${API}/api/reports`, params(session)).body)
  const count = aiCount()
  console.log('==================== 결과 ====================')
  console.log(`보낸 요청: ${N}건 (${UNIQUE ? '요청마다 다른 키' : '모두 같은 키'})`)
  console.log(`DB에 저장된 리포트: ${list.length}개`)
  console.log(`AI 호출 합계: ${count.total}번 ${JSON.stringify(count.paths)}`)
  if (list.length > 0) {
    const report = JSON.parse(http.get(`${API}/api/reports/${list[0].id}`, params(session)).body)
    console.log(`지금 분위기: ${report.nowMood || '비어 있음'}`)
  }
}

// 응답 코드별 개수는 다 끝난 뒤에만 알 수 있어서 요약을 직접 출력
export function handleSummary({ metrics }) {
  const count = (name) => (metrics[name] ? metrics[name].values.count : 0)
  const seconds = (key) => `${(metrics.http_req_duration.values[key] / 1000).toFixed(2)}초`
  return {
    stdout: [
      '==================== 응답 ====================',
      `응답 코드별: ${CODES.map((code, i) => `${code} ${count(`reports_code_${i}`)}건`).join(' / ')}`,
      `reports_created: ${count('reports_created')}, reports_failed: ${count('reports_failed')} (409 제외)`,
      `http_req_duration: p(95) ${seconds('p(95)')}, 최대 ${seconds('max')} (로그인 등 준비 요청 포함)`,
      '',
    ].join('\n'),
  }
}
