<script setup>
// 홈에서 누르면 이력에 쌓고, 다른 탭끼리는 바꿔치기해서 뒤로가기가 항상 홈으로 가게 함
import { useRoute, useRouter } from 'vue-router'
import { returnTo } from '../back'

const route = useRoute()
const router = useRouter()
</script>

<template>
  <nav class="tabbar" aria-label="메뉴">
    <a href="#/" :class="{ 'router-link-exact-active': route.path === '/' }" @click.prevent="returnTo(router, '/')">
      <svg viewBox="0 0 24 24"><path d="M4 11 12 4l8 7v8a1 1 0 0 1-1 1h-4v-6H9v6H5a1 1 0 0 1-1-1z" /></svg>홈
    </a>
    <RouterLink to="/posts" :replace="route.path !== '/'">
      <svg viewBox="0 0 24 24"><path d="M20 12a7 7 0 0 1-7 7H4l2-3a7 7 0 1 1 14-4z" /></svg>수다방
    </RouterLink>
    <RouterLink to="/chat" :replace="route.path !== '/'">
      <svg viewBox="0 0 24 24"><path d="M12 4v3M6 7h12a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2h-6l-4 3v-3H6a2 2 0 0 1-2-2V9a2 2 0 0 1 2-2zM9 12v1M15 12v1" /></svg>AI 챗봇
    </RouterLink>
    <RouterLink to="/my" :replace="route.path !== '/'">
      <svg viewBox="0 0 24 24"><path d="M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM5 20a7 7 0 0 1 14 0" /></svg>마이
    </RouterLink>
  </nav>
</template>
