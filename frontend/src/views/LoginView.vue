<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { login } from '../api'
import { member } from '../member'

const router = useRouter()
const form = reactive({ email: '', password: '' })
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    member.value = await login(form)
    router.push('/')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="screen auth">
    <form class="scroll" @submit.prevent="submit">
      <p class="wordmark">역삼언니</p>
      <h1>사진 한 장으로 쁘띠 시술 효과를 미리 보는 서비스</h1>

      <label>
        이메일
        <input v-model="form.email" type="email" autocomplete="email" required />
      </label>
      <label>
        비밀번호
        <input v-model="form.password" type="password" autocomplete="current-password" required />
      </label>

      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <button class="btn primary" :disabled="loading">{{ loading ? '로그인 중' : '로그인' }}</button>
      <RouterLink class="swap" to="/signup">회원가입</RouterLink>
    </form>
  </main>
</template>
