import { ref } from 'vue'
import { getMe } from './api'

// 로그인한 회원 { id, email, nickname, gender, guest }. 로그인 전이면 null. guest가 true면 둘러보기 중
export const member = ref(null)

// 로그인 화면에 미리 넣어둘 이메일 (비밀번호를 바꾼 직후)
export const loginEmail = ref('')

// 게스트에게 보여줄 가입 안내 문구 (JoinDialog). 비어 있으면 닫힘
export const joinMessage = ref('')

let checked = false

// 새로고침하면 화면의 값은 사라지지만 쿠키는 남아 있으니, 처음 한 번 서버에 물어봄
export async function checkLogin() {
  if (checked) return
  try {
    member.value = await getMe()
    checked = true
  } catch (e) {
    if (e.status === 401) checked = true // 로그인 안 한 상태
  }
}
