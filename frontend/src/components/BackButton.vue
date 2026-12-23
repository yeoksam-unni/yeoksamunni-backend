<script setup>
// 화면 위 뒤로가기. 휴대폰·브라우저 뒤로가기와 같은 곳으로 감. 뒤로 갈 곳이 없으면 fallback으로
import { useRouter } from 'vue-router'
import { goBack } from '../back'

const props = defineProps({ fallback: { type: String, default: '/' } })
const router = useRouter()
</script>

<template>
  <button type="button" class="icon" aria-label="뒤로가기" @click="goBack(router, props.fallback)">
    <svg viewBox="0 0 24 24"><path d="m14 6-6 6 6 6" /></svg>
  </button>
</template>
