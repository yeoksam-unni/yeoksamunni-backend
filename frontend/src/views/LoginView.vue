<script setup>
import { reactive, ref } from 'vue'
import { login } from '../api'
import BackButton from '../components/BackButton.vue'
import GuestStart from '../components/GuestStart.vue'
import { loginEmail, member } from '../member'
import { enter } from '../router'

const form = reactive({ email: loginEmail.value, password: '' })
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    await enter(await login(form), 'login')
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="screen auth">
    <header class="bar"><BackButton fallback="/opening" /></header>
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
      <RouterLink class="swap" to="/password">비밀번호를 잊으셨나요?</RouterLink>
      <RouterLink class="swap" to="/signup">회원가입</RouterLink>
      <GuestStart v-if="!member?.guest" />
      <template v-else>
        <p class="sub small">로그인하면 둘러보기에서 만든 리포트와 일정은 옮겨지지 않아요. 새로 가입하면 그대로 이어져요.</p>
        <RouterLink class="swap" to="/">계속 둘러보기</RouterLink>
      </template>
    </form>
  </main>
</template>
