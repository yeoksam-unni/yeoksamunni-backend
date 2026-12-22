// 얼굴 디자인 설명을 봤는지 이 브라우저에 기억 (저장이 막힌 브라우저면 새로고침할 때마다 다시 보임)
let seen = false

export function seenGuide() {
  try {
    return seen || localStorage.getItem('guide-seen') === '1'
  } catch {
    return seen
  }
}

export function finishGuide() {
  seen = true
  try {
    localStorage.setItem('guide-seen', '1')
  } catch { /* 저장 못 해도 이번에는 넘어감 */ }
}
