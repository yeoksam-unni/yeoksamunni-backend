<script setup>
// 이메일 입력 → 인증번호 입력. 끝나면 done으로 이메일을 알려줌
import { computed, onBeforeUnmount, ref } from 'vue'
import { getEmailStatus, sendEmailCode, verifyEmailCode } from '../api'
import { clearStep, loadStep, saveStep } from '../emailStep'
import { hideToast, toast } from '../toast'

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

// 메일이 정말 나갔는지: sending(보내는 중) / sent / failed / unknown(확인하지 못함)
const delivery = ref('sending')
const restored = ref(false) // 방금 보낸 것이 아니라 저장된 단계에서 이어서 하는 중
const POLL_GAP = 2000
const POLL_TIME = 70 * 1000 // 서버는 1분이 지나면 실패로 답함
let sending = false // '보내는 중' 알림이 떠 있는지
let round = 0 // 바뀌면 전에 하던 확인은 멈춤

const timer = setInterval(() => { now.value = Date.now() }, 1000)
onBeforeUnmount(() => {
  clearInterval(timer)
  round++
  if (sending) hideToast()
})

if (step.value === 'code') resume()

function resume() {
  restored.value = true
  watchDelivery()
}

// 보낸 결과를 화면 위 알림으로 보여줌
function notify(text, type) {
  sending = type === 'loading'
  toast(text, type)
}

async function watchDelivery() {
  const mine = ++round
  const until = Date.now() + POLL_TIME
  delivery.value = 'sending'
  while (Date.now() < until) {
    const status = await getEmailStatus().then((r) => r.status, () => null)
    if (mine !== round) return
    if (status === 'SENT') {
      delivery.value = 'sent'
      if (!restored.value) notify('인증번호를 보냈어요. 메일함을 확인해 주세요.')
      return
    }
    if (status === 'NONE') break // 다른 브라우저에서 보냈거나 로그인이 바뀐 경우
    if (status === 'FAILED') {
      delivery.value = 'failed'
      sentAt.value = 0 // 바로 다시 보낼 수 있게
      saveCode()
      notify('메일을 보내지 못했어요. 다시 보내기를 눌러 주세요.', 'error')
      return
    }
    await new Promise((resolve) => setTimeout(resolve, POLL_GAP))
    if (mine !== round) return
  }
  delivery.value = 'unknown'
  if (!restored.value) notify('메일을 보냈는지 확인하지 못했어요. 메일함을 확인해 주세요.', 'error')
}

const saveCode = () => saveStep(props.purpose, { step: 'code', email: email.value, sentAt: sentAt.value })

async function run(action) {
  error.value = ''
  busy.value = true
  try {
    await action()
  } catch (e) {
    error.value = e.message
    // 아까 받은 인증번호가 있을 수 있으니 입력칸은 보여줌
    if (e.code === 'EMAIL_LIMIT' && step.value === 'email') {
      step.value = 'code'
      saveCode()
      resume()
    }
  } finally {
    busy.value = false
  }
}

const send = () => run(async () => {
  notify('인증번호를 보내는 중이에요', 'loading')
  try {
    await sendEmailCode(email.value, props.purpose)
  } catch (e) {
    notify(e.message, 'error')
    throw e
  }
  sentAt.value = now.value = Date.now()
  code.value = ''
  step.value = 'code'
  restored.value = false
  saveCode()
  clearStep(props.purpose === 'SIGNUP' ? 'PASSWORD_RESET' : 'SIGNUP') // 서버는 마지막 요청의 상태만 알려줌
  watchDelivery()
})

const check = () => run(async () => {
  await verifyEmailCode(email.value, props.purpose, code.value)
  hideToast()
  round++ // 늦게 온 발송 상태가 '인증 완료' 저장값을 덮어쓰지 않게
  saveStep(props.purpose, { step: 'done', email: email.value })
  emit('done', email.value)
})

function changeEmail() {
  round++
  clearStep(props.purpose)
  step.value = 'email'
  email.value = code.value = error.value = ''
  sentAt.value = 0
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
    <div role="status">
      <p class="small"><b>{{ email }}</b></p>
      <p v-if="restored && delivery !== 'failed'" class="sub small">아까 보낸 인증번호를 입력하거나 다시 받으세요.</p>
      <p v-else-if="delivery === 'failed'" class="sub small">아직 메일을 보내지 못했어요. 다시 보내기를 눌러 주세요.</p>
      <p v-else class="sub small">메일로 받은 인증번호를 10분 안에 입력해주세요.</p>
    </div>
    <label>
      인증번호 6자리
      <input v-model.trim="code" class="code" type="text" inputmode="numeric" autocomplete="one-time-code" pattern="[0-9]{6}" maxlength="6" required />
    </label>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <button class="btn primary" :disabled="busy || code.length < 6">{{ busy ? '확인하는 중' : '확인' }}</button>
    <p v-if="delivery !== 'failed'" class="sub small">메일이 안 오면 {{ purpose === 'PASSWORD_RESET' ? '가입한 이메일이 맞는지, ' : '' }}스팸함에 있는지 확인해주세요.</p>
    <button type="button" class="swap" :disabled="busy || left > 0" @click="send">{{ left ? `다시 보내기 (${left}초 뒤)` : '다시 보내기' }}</button>
    <button type="button" class="swap" @click="changeEmail">다른 이메일로 받기</button>
  </form>
</template>
