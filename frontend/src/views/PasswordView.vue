<script setup>
// 비밀번호 찾기: 이메일 → 인증번호 → 새 비밀번호
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { resetPassword } from '../api'
import BackButton from '../components/BackButton.vue'
import EmailCode from '../components/EmailCode.vue'
import { returnTo } from '../back'
import { clearStep, loadStep } from '../emailStep'
import { loginEmail, member } from '../member'
import { toast } from '../toast'

const router = useRouter()
const saved = loadStep('PASSWORD_RESET')
const email = ref(saved?.step === 'done' ? saved.email : '') // 인증을 마친 이메일
const password = ref('')
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    await resetPassword(password.value)
    clearStep('PASSWORD_RESET')
    member.value = null // 서버가 둘러보기 로그인도 지웠음
    loginEmail.value = email.value
    toast('비밀번호를 바꿨어요. 새 비밀번호로 로그인해 주세요.')
    returnTo(router, '/login', 'replace')
  } catch (e) {
    error.value = e.message
    if (e.code === 'EMAIL_NOT_VERIFIED') { // 인증한 지 오래됐으면 처음부터
      clearStep('PASSWORD_RESET')
      email.value = ''
    }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="screen auth">
    <header class="bar"><BackButton fallback="/login" /></header>
    <div class="scroll">
      <p class="wordmark">역삼언니</p>
      <h1>비밀번호를 새로 정할게요</h1>

      <template v-if="!email">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <EmailCode purpose="PASSWORD_RESET" @done="email = $event" />
      </template>

      <form v-else class="fields" @submit.prevent="submit">
        <label>
          이메일 (인증 완료)
          <input :value="email" type="email" autocomplete="username" readonly />
        </label>
        <label>
          새 비밀번호 (8자 이상)
          <input v-model="password" type="password" autocomplete="new-password" minlength="8" maxlength="30" required />
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="btn primary" :disabled="loading">{{ loading ? '바꾸는 중' : '비밀번호 바꾸기' }}</button>
      </form>

      <RouterLink class="swap" to="/login" replace>로그인으로 돌아가기</RouterLink>
    </div>
  </main>
</template>
