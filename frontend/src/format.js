const pad = (n) => String(n).padStart(2, '0')

// '2026-12-22' (한국 시간 그대로. toISOString은 하루가 밀릴 수 있어서 쓰지 않음)
export const dayKey = (date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`

// 2026년 12월 22일
export const dateText = (value) => new Date(value).toLocaleDateString('ko-KR', { dateStyle: 'long' })

// 2026년 12월 22일 오후 2:30
export const dateTimeText = (value) =>
  new Date(value).toLocaleString('ko-KR', { dateStyle: 'long', timeStyle: 'short' })

export const timeText = (value) => new Date(value).toLocaleTimeString('ko-KR', { timeStyle: 'short' })

// 01012345678 → 010-1234-5678. 자동 완성이 +82 10...으로 넣어도 010으로 바꿈
export function phoneText(value) {
  const digits = (value ?? '').replace(/\D/g, '').replace(/^82(?=1)/, '0').slice(0, 11)
  return [digits.slice(0, 3), digits.slice(3, 7), digits.slice(7)].filter(Boolean).join('-')
}
