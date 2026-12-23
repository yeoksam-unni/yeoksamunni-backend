// 화면 위쪽에 잠깐 뜨는 알림 (Toast.vue). 한 번에 하나만 보임
import { shallowRef } from 'vue'

export const current = shallowRef(null) // { type: 'loading' | 'done' | 'error', text }
let timer = null

// loading은 다음 알림이 올 때까지, error는 직접 닫을 때까지 남음
export function toast(text, type = 'done') {
  clearTimeout(timer)
  current.value = { text, type }
  if (type === 'done') timer = setTimeout(hideToast, 4000)
}

export function hideToast() {
  clearTimeout(timer)
  current.value = null
}
