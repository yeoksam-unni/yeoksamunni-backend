<script setup>
// 이메일 → 인증번호 → 비밀번호·닉네임·성별·전화번호
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { signup } from '../api'
import EmailCode from '../components/EmailCode.vue'
import { clearStep, loadStep } from '../emailStep'
import { member } from '../member'

const router = useRouter()
const saved = loadStep('SIGNUP')
const email = ref(saved?.step === 'done' ? saved.email : '') // 인증을 마친 이메일
const form = reactive({ nickname: '', password: '', gender: '', phone: '' })
const error = ref('')
const loading = ref(false)

// 숫자만 남겨 010-1234-5678로 보여줌. 자동 완성이 +82 10...으로 넣어도 010으로 바꿈
function onPhone(event) {
  const digits = event.target.value.replace(/\D/g, '').replace(/^82(?=1)/, '0').slice(0, 11)
  form.phone = [digits.slice(0, 3), digits.slice(3, 7), digits.slice(7)].filter(Boolean).join('-')
  event.target.value = form.phone
}

async function submit() {
  error.value = ''
  loading.value = true
  try {
    member.value = await signup(form)
    clearStep('SIGNUP')
    router.push('/')
  } catch (e) {
    error.value = e.message
    if (e.code === 'EMAIL_NOT_VERIFIED') { // 인증한 지 오래됐으면 처음부터
      clearStep('SIGNUP')
      email.value = ''
    }
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <main class="screen auth">
    <div class="scroll">
      <p class="wordmark">역삼언니</p>
      <h1>반가워요, 처음이죠?</h1>
      <p v-if="member?.guest" class="sub small">둘러보기에서 만든 리포트와 일정이 그대로 이어져요.</p>

      <template v-if="!email">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <EmailCode purpose="SIGNUP" @done="email = $event" />
      </template>

      <form v-else class="fields" @submit.prevent="submit">
        <label>
          이메일 (인증 완료)
          <input :value="email" type="email" autocomplete="username" readonly />
        </label>
        <label>
          비밀번호 (8자 이상)
          <input v-model="form.password" type="password" autocomplete="new-password" minlength="8" maxlength="30" required />
        </label>
        <label>
          닉네임
          <input v-model="form.nickname" autocomplete="nickname" maxlength="30" required />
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
        <label>
          전화번호
          <input :value="form.phone" type="tel" inputmode="numeric" autocomplete="tel" placeholder="010-1234-5678" pattern="010-\d{4}-\d{4}" title="010으로 시작하는 11자리로 입력해주세요" required @input="onPhone" />
          <span class="sub small">리포트를 카카오톡으로 보내드릴 때 쓸 번호예요. (준비 중)</span>
        </label>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="btn primary" :disabled="loading">{{ loading ? '가입하는 중' : '가입하고 시작하기' }}</button>
      </form>

      <RouterLink class="swap" to="/login">이미 계정이 있어요</RouterLink>
      <RouterLink v-if="member?.guest" class="swap" to="/">계속 둘러보기</RouterLink>
    </div>
  </main>
</template>
