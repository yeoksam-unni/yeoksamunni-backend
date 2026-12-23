import { ref } from 'vue'
import { getCredit, getGmsKey } from './api'

// 크레딧이 부족할 때 안내 문구 (CreditDialog). 비어 있으면 닫힘
export const shortMessage = ref('')

const REASONS = {
  report: '리포트 만들기', chat: '챗봇 질문', pursuit: '다른 문장 보기',
  payment: '충전 (테스트 결제)', signup: '가입 선물', guest: '둘러보기 선물', 'own-key': '내 키로 사용',
}
// 원장 한 줄의 이름
export const entryName = (entry) => (REASONS[entry.reason] ?? entry.reason) + (entry.type === 'REFUND' ? ' 환불' : '')
export const amountText = (amount) => (amount > 0 ? `+${amount}` : String(amount))

// 잔액과 기능별 비용. AI를 부르기 전에 보여줌. 못 불러와도 기능은 쓸 수 있음
export const credit = ref(null) // { balance, costs: { REPORT, CHAT, PURSUIT } }
const ownKey = ref(false)       // 내 GMS 키를 넣었으면 크레딧을 쓰지 않음
export async function loadCredit() {
  const [mine, key] = await Promise.all([getCredit().catch(() => null), getGmsKey().catch(() => null)])
  credit.value = mine
  ownKey.value = !!(key?.enabled && key.masked)
}
export const costText = (feature) => !credit.value ? ''
  : ownKey.value ? '내 GMS 키로 써서 크레딧이 줄지 않아요.'
    : `${credit.value.costs[feature]}크레딧을 써요. 지금 ${credit.value.balance}크레딧 남아 있어요.`
