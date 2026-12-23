<script setup>
// 전화번호 칸 (가입, 마이페이지). 값은 010-1234-5678 형태
import { ref } from 'vue'
import { phoneText } from '../format'

const phone = defineModel({ type: String, default: '' })
const input = ref(null)

function onInput(event) {
  phone.value = event.target.value = phoneText(event.target.value)
}
defineExpose({ focus: () => input.value.focus() })
</script>

<template>
  <input ref="input" :value="phone" type="tel" inputmode="numeric" autocomplete="tel" placeholder="010-1234-5678" pattern="010-\d{4}-\d{4}" title="010으로 시작하는 11자리로 입력해주세요" required @input="onInput" />
</template>
