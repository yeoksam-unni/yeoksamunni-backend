import { ref } from 'vue'

// 크레딧이 부족할 때 안내 문구 (CreditDialog). 비어 있으면 닫힘
export const shortMessage = ref('')

const REASONS = {
  report: '리포트 만들기', chat: '챗봇 질문', pursuit: '다른 문장 보기',
  payment: '충전 (테스트 결제)', signup: '가입 선물', guest: '둘러보기 선물', 'own-key': '내 키로 사용',
}
// 원장 한 줄의 이름
export const entryName = (entry) => (REASONS[entry.reason] ?? entry.reason) + (entry.type === 'REFUND' ? ' 환불' : '')
export const amountText = (amount) => (amount > 0 ? `+${amount}` : String(amount))
