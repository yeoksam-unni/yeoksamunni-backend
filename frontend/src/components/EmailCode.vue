<script setup>
// 이메일 입력 → 인증번호 입력. 끝나면 done으로 이메일을 알려줌
import { computed, onBeforeUnmount, ref } from 'vue'
import { sendEmailCode, verifyEmailCode } from '../api'
import { loadStep, saveStep } from '../emailStep'

const props = defineProps({ purpose: String }) // SIGNUP / PASSWORD_RESET
const emit = defineEmits(['done'])

const WAIT = 60 // 다시 보내기까지 기다리는 초 (서버 제한과 같음)
const saved = loadStep(props.purpose)
const step = ref(saved?.step === 'code' ? 'code' : 'email')
const email = ref(saved?.email ?? '')
const code = ref('')
const sentAt = ref(saved?.sentAt ?? 0)
const now = ref(Date.now())
const error = ref('')
const busy = ref(false)
const left = computed(() => Math.max(0, Math.ceil(WAIT - (now.value - sentAt.value) / 1000)))

const timer = setInterval(() => { now.value = Date.now() }, 1000)
onBeforeUnmount(() => clearInterval(timer))

async function run(action) {
  error.value = ''
  busy.value = true
  try {
    await action()
  } catch (e) {
    error.value = e.message
    // 방금 받은 인증번호가 있을 수 있으니 입력칸은 보여줌
    if (e.code === 'EMAIL_LIMIT') step.value = 'code'
  } finally {
    busy.value = false
  }
}

const send = () => run(async () => {
  await sendEmailCode(email.value, props.purpose)
  sentAt.value = now.value = Date.now()
  code.value = ''
  step.value = 'code'
  saveStep(props.purpose, { step: 'code', email: email.value, sentAt: sentAt.value })
})

const check = () => run(async () => {
  await verifyEmailCode(email.value, props.purpose, code.value)
  saveStep(props.purpose, { step: 'done', email: email.value })
  emit('done', email.value)
})

function changeEmail() {
  step.value = 'email'
  error.value = ''
}
</script>

<template>
  <form v-if="step === 'email'" class="fields" @submit.prevent="send">
    <label>
      이메일
      <input v-model.trim="email" type="email" autocomplete="email" maxlength="100" required />
    </label>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button class="btn primary" :disabled="busy">{{ busy ? '보내는 중' : '인증번호 받기' }}</button>
  </form>

  <form v-else class="fields" @submit.prevent="check">
    <p class="sub small">{{ email }}로 인증번호를 보냈어요. 10분 안에 입력해주세요.</p>
    <label>
      인증번호 6자리
      <input v-model.trim="code" class="code" type="text" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6}" maxlength="6" required />
    </label>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button class="btn primary" :disabled="busy || code.length < 6">{{ busy ? '확인하는 중' : '확인' }}</button>
    <p class="sub small">메일이 안 오면 스팸함을 확인하고, 없으면 다시 보내주세요.</p>
    <button type="button" class="swap" :disabled="busy || left > 0" @click="send">{{ left ? `다시 보내기 (${left}초 뒤)` : '다시 보내기' }}</button>
    <button type="button" class="swap" @click="changeEmail">이메일 바꾸기</button>
  </form>
</template>
