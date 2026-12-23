<script setup>
// 이메일로 받기 버튼. 회원은 가입한 이메일로 바로 보내고, 게스트는 주소를 입력받음
import { ref } from 'vue'
import { emailReport } from '../api'
import { member } from '../member'
import { newKey } from '../requestKey'

const props = defineProps({ id: String, disabled: Boolean })
const emit = defineEmits(['start', 'done', 'fail'])

const dialog = ref(null)
const email = ref('')
const busy = ref(false)
let key = null    // 결과를 모르는 요청은 같은 키로 다시 보내서 메일이 두 번 가지 않게 함
let keyFor = ''

function click() {
  if (member.value?.guest) dialog.value.showModal()
  else send()
}

async function send() {
  dialog.value.close()
  if (busy.value) return
  busy.value = true
  emit('start')
  if (!key || keyFor !== email.value) key = newKey()
  keyFor = email.value
  try {
    const { to } = await emailReport(props.id, member.value?.guest ? email.value : undefined, key)
    key = null
    emit('done', `${to}로 보냈어요. 링크는 24시간 동안 열려요. 안 보이면 스팸함도 확인해 주세요.`)
  } catch (e) {
    if (e.code && e.code !== 'REQUEST_IN_PROGRESS') key = null // 서버가 확실히 답한 경우
    emit('fail', e.message)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <button class="btn line" :disabled="disabled || busy" @click="click">{{ busy ? '보내는 중' : '이메일로 받기' }}</button>
  <dialog ref="dialog" class="join" aria-labelledby="email-report-title">
    <h2 id="email-report-title">어디로 보내드릴까요?</h2>
    <p class="sub small">24시간 동안 열리는 링크를 보내요. 링크가 있으면 누구나 볼 수 있으니 주소를 꼭 확인해 주세요.</p>
    <form class="form" @submit.prevent="send">
      <label>이메일<input v-model.trim="email" type="email" autocomplete="email" maxlength="100" required /></label>
      <button class="btn primary">보내기</button>
    </form>
    <button class="swap" @click="dialog.close()">취소</button>
  </dialog>
</template>
