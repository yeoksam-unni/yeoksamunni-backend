<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { login, signup } from '../api'
import { member } from '../member'

const router = useRouter()
const form = reactive({ nickname: '', email: '', password: '', gender: '' })
const error = ref('')
const loading = ref(false)

async function submit() {
  error.value = ''
  loading.value = true
  try {
    await signup(form)
    // 가입만으로는 로그인되지 않아서 이어서 로그인
    member.value = await login({ email: form.email, password: form.password })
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
      <h1>반가워요, 처음이죠?</h1>

      <label>
        닉네임
        <input v-model="form.nickname" autocomplete="nickname" maxlength="30" required />
      </label>
      <label>
        이메일
        <input v-model="form.email" type="email" autocomplete="email" required />
      </label>
      <label>
        비밀번호 (8자 이상)
        <input v-model="form.password" type="password" autocomplete="new-password" minlength="8" maxlength="30" required />
      </label>
      <label>
        성별
        <!-- 화면에는 남자/여자, 서버에는 value(M/F)가 전송됨 -->
        <select v-model="form.gender" required>
          <option value="" disabled>선택해주세요</option>
          <option value="F">여자</option>
          <option value="M">남자</option>
        </select>
      </label>

      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <button class="btn primary" :disabled="loading">{{ loading ? '가입하는 중' : '가입하고 시작하기' }}</button>
      <RouterLink class="swap" to="/login">이미 계정이 있어요</RouterLink>
    </form>
  </main>
</template>
