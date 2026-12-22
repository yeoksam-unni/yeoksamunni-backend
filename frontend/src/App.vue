<script setup>
import { ref } from 'vue'
import SplashFace from './components/SplashFace.vue'

const KEY = 'splash-seen'
const splash = ref(firstOpen())

// 이 탭에서 처음 열었는지. 저장소를 못 쓰는 브라우저에서도 앱은 열려야 함
function firstOpen() {
  try {
    if (sessionStorage.getItem(KEY)) return false
    sessionStorage.setItem(KEY, '1')
  } catch { /* 기록하지 못하면 다음에 한 번 더 보일 뿐 */ }
  return true
}
</script>

<template>
  <div class="app">
    <RouterView />
  </div>
  <!-- 화면 위에 덮기만 함. 그동안 뒤에서 router가 로그인 확인과 화면 이동을 끝냄 -->
  <SplashFace v-if="splash" @done="splash = false" />
</template>
