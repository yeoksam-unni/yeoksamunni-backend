// 이메일 인증을 어디까지 했는지 10분 동안 기억함.
// 아이폰 홈 화면 앱은 메일 앱에 다녀오면 처음부터 다시 열릴 수 있음. 인증번호와 비밀번호는 저장하지 않음
const KEEP = 10 * 60 * 1000
const key = (purpose) => `email-step-${purpose}`

// { step: 'code' | 'done', email, sentAt }. 없거나 지났으면 null
export function loadStep(purpose) {
  try {
    const saved = JSON.parse(localStorage.getItem(key(purpose)))
    return saved && Date.now() - saved.savedAt < KEEP ? saved : null
  } catch { return null }
}

export function saveStep(purpose, step) {
  try { localStorage.setItem(key(purpose), JSON.stringify({ ...step, savedAt: Date.now() })) } catch { /* 저장하지 못해도 진행은 됨 */ }
}

export function clearStep(purpose) {
  try { localStorage.removeItem(key(purpose)) } catch { /* 위와 같음 */ }
}
