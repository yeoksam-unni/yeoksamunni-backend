<script setup>
// 이메일 → 인증번호 → 비밀번호·닉네임·성별·전화번호
import { reactive, ref } from 'vue'
import { signup } from '../api'
import BackButton from '../components/BackButton.vue'
import EmailCode from '../components/EmailCode.vue'
import PhoneConfirm from '../components/PhoneConfirm.vue'
import PhoneInput from '../components/PhoneInput.vue'
import { clearStep, loadStep } from '../emailStep'
import { member } from '../member'
import { enter } from '../router'

const saved = loadStep('SIGNUP')
const email = ref(saved?.step === 'done' ? saved.email : '') // 인증을 마친 이메일
const form = reactive({ nickname: '', password: '', gender: '', phone: '', privacyAgreed: false })
const phoneInput = ref(null)
const confirmPhone = ref(null)
const error = ref('')
const loading = ref(false)

// 가입 버튼 → 번호 확인 창 → 맞다고 하면 가입 요청
function check() {
  if (!loading.value) confirmPhone.value.open()
}

async function submit() {
  error.value = ''
  loading.value = true
  try {
    const me = await signup(form)
    clearStep('SIGNUP')
    await enter(me, 'signup')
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
    <header class="bar"><BackButton fallback="/opening" /></header>
    <div class="scroll">
      <p class="wordmark">역삼언니</p>
      <h1>반가워요, 처음이죠?</h1>
      <p v-if="member?.guest" class="sub small">둘러보기에서 만든 리포트와 일정이 그대로 이어져요.</p>

      <template v-if="!email">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <EmailCode purpose="SIGNUP" @done="email = $event" />
      </template>

      <form v-else class="fields" @submit.prevent="check">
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
          <PhoneInput ref="phoneInput" v-model="form.phone" aria-describedby="phone-use" />
          <span id="phone-use" class="sub small">리포트 알림을 보내드릴 때만 써요</span>
        </label>
        <section class="consent" aria-labelledby="consent-title">
          <h2 id="consent-title">개인정보 수집·이용</h2>
          <dl class="facts">
            <dt>항목</dt><dd>이메일, 비밀번호, 닉네임, 성별, 전화번호</dd>
            <dt>목적</dt><dd>
              <ul>
                <li>이메일·비밀번호: 로그인, 비밀번호 찾기</li>
                <li>닉네임: 수다방에 표시</li>
                <li>성별: 닮은 연예인 찾기</li>
                <li>전화번호: 리포트 알림</li>
              </ul>
            </dd>
            <dt>보관</dt><dd>탈퇴할 때까지. 탈퇴하면 삭제해요</dd>
          </dl>
          <label class="check">
            <input v-model="form.privacyAgreed" type="checkbox" required />
            <span>개인정보 수집·이용에 동의해요 (필수)</span>
          </label>
        </section>
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="btn primary" :disabled="loading || !form.privacyAgreed">{{ loading ? '가입하는 중' : '가입하고 시작하기' }}</button>
      </form>
      <PhoneConfirm ref="confirmPhone" :phone="form.phone" @confirm="submit" @edit="phoneInput.focus()" />

      <RouterLink class="swap" to="/login" replace>이미 계정이 있어요</RouterLink>
      <RouterLink v-if="member?.guest" class="swap" to="/">계속 둘러보기</RouterLink>
    </div>
  </main>
</template>
