<script setup>
// 내 GMS 키 넣기·지우기 (마이페이지). 서버에서 기능이 꺼져 있으면 아무것도 보이지 않음
import { nextTick, onMounted, ref } from 'vue'
import { deleteGmsKey, getGmsKey, saveGmsKey } from '../api'

const enabled = ref(false)
const masked = ref(null)
const editing = ref(false)
const newKey = ref('')
const busy = ref(false)
const error = ref('')
const input = ref(null)
const button = ref(null)

onMounted(async () => {
  try {
    const mine = await getGmsKey()
    enabled.value = mine.enabled
    masked.value = mine.masked
  } catch {
    // 못 불러오면 이 칸만 숨김
  }
})

async function open() {
  editing.value = true
  await nextTick()
  input.value.focus()
}

async function close() {
  newKey.value = error.value = ''
  editing.value = false
  await nextTick()
  button.value.focus()
}

async function run(action) {
  error.value = ''
  busy.value = true
  try {
    await action()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

const save = () => run(async () => {
  masked.value = (await saveGmsKey(newKey.value)).masked
  await close()
})
const remove = () => run(async () => {
  await deleteGmsKey()
  masked.value = null
})
</script>

<template>
  <template v-if="enabled">
    <h2>내 GMS 키</h2>
    <form v-if="editing" class="form" @submit.prevent="save" @keydown.esc="close">
      <input ref="input" v-model="newKey" type="password" autocomplete="off" autocapitalize="none" spellcheck="false" aria-label="내 GMS 키" placeholder="GMS 키 붙여넣기" required />
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div class="two phone-actions">
        <button type="button" class="btn line" @click="close">취소</button>
        <button class="btn primary" :disabled="busy">{{ busy ? '확인하는 중' : '저장' }}</button>
      </div>
    </form>
    <template v-else>
      <div class="title-row phone-row">
        <span aria-live="polite">{{ masked || '넣지 않았어요' }}</span>
        <button v-if="masked" ref="button" class="text accent" aria-label="내 GMS 키 삭제" :disabled="busy" @click="remove">삭제</button>
        <button v-else ref="button" class="text accent" aria-label="내 GMS 키 입력" @click="open">입력</button>
      </div>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
    </template>
    <p class="sub small">{{ masked ? '크레딧 대신 이 키로 AI를 써요.' : '넣으면 크레딧 대신 내 키로 AI를 써요.' }} 키는 데이터베이스에 저장하지 않고, 로그아웃하거나 하루 동안 쓰지 않으면 지워져요.</p>
  </template>
</template>
