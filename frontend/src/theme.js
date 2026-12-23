// 다크/라이트 모드. 'system'(기기 설정), 'light', 'dark' 중 고른 값을 이 브라우저에 저장
// 첫 화면이 깜빡이지 않도록 처음 한 번은 index.html이 먼저 적용함 (저장 이름 'theme'이 같아야 함)
import { computed, ref, watchEffect } from 'vue'

const KEY = 'theme'
const device = window.matchMedia('(prefers-color-scheme: dark)')
const deviceDark = ref(device.matches)
device.addEventListener('change', (event) => { deviceDark.value = event.matches })

function saved() {
  try {
    const value = localStorage.getItem(KEY)
    return ['light', 'dark'].includes(value) ? value : 'system'
  } catch { return 'system' }
}

export const theme = ref(saved())
export const dark = computed(() => (theme.value === 'system' ? deviceDark.value : theme.value === 'dark'))

export function setTheme(value) {
  theme.value = value
  try { localStorage.setItem(KEY, value) } catch { /* 저장하지 못해도 이번에는 바뀜 */ }
}

watchEffect(() => {
  document.documentElement.dataset.theme = dark.value ? 'dark' : 'light'
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark.value ? '#0F1213' : '#FAF8F6')
})
