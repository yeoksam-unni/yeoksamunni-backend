<script setup>
// 둘러보기(게스트) 시작 버튼. 오프닝과 로그인 화면에서 씀
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { startGuest } from '../api'
import { member } from '../member'

const router = useRouter()
const error = ref('')
const busy = ref(false)

async function start() {
  error.value = ''
  busy.value = true
  try {
    member.value = await startGuest()
    router.push('/')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="guest-start">
    <button type="button" class="btn line" :disabled="busy" @click="start">{{ busy ? '준비하는 중' : '둘러보기 (게스트)' }}</button>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-else class="sub small">로그아웃하거나 24시간이 지나면 기록이 사라지고 다시 들어올 수 없어요. 그 전에 가입하면 그대로 이어져요.</p>
  </div>
</template>
