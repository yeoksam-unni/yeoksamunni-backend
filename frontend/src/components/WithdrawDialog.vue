<script setup>
// 회원 탈퇴 창. 비밀번호를 확인하고 탈퇴하면 done을 보냄
import { ref } from 'vue'
import { withdraw } from '../api'

const emit = defineEmits(['done'])
const dialog = ref(null)
const password = ref('')
const error = ref('')
const busy = ref(false)

async function submit() {
  error.value = ''
  busy.value = true
  try {
    await withdraw(password.value)
    dialog.value.close()
    emit('done')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

function reset() {
  password.value = error.value = ''
}
defineExpose({ open: () => dialog.value.showModal() })
</script>

<template>
  <dialog ref="dialog" class="join" aria-labelledby="withdraw-title" aria-describedby="withdraw-text" @close="reset">
    <h2 id="withdraw-title">정말 탈퇴할까요?</h2>
    <p id="withdraw-text" class="small">회원 정보, 리포트, 일정, 수다방 글과 댓글이 모두 삭제되고 되돌릴 수 없어요. 내 글에 달린 다른 사람의 댓글도 함께 삭제돼요.</p>
    <form class="form" @submit.prevent="submit">
      <label>
        비밀번호 확인
        <input v-model="password" type="password" autocomplete="current-password" autofocus required />
      </label>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div class="two phone-actions">
        <button type="button" class="btn line" @click="dialog.close()">취소</button>
        <button class="btn delete" :disabled="busy">{{ busy ? '탈퇴하는 중' : '탈퇴하기' }}</button>
      </div>
    </form>
  </dialog>
</template>
