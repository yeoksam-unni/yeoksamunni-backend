<script setup>
// 문자 인증 대신 번호를 한 번 더 확인하는 창. open()으로 열고, 맞으면 confirm, 고치거나 Esc면 edit
import { ref } from 'vue'

defineProps({ phone: { type: String, required: true } })
const emit = defineEmits(['confirm', 'edit'])
const dialog = ref(null)

function choose(event) {
  dialog.value.close()
  emit(event)
}
// 가입 버튼에서 누르고 있던 Enter가 이어져서 바로 확인되지 않게
function onEnter(event) {
  if (event.repeat) event.preventDefault()
}
defineExpose({ open: () => dialog.value.showModal() })
</script>

<template>
  <dialog ref="dialog" class="join" aria-labelledby="phone-title" aria-describedby="phone-number" @cancel.prevent="choose('edit')" @keydown.enter="onEnter">
    <h2 id="phone-title">리포트를 받을 번호가 맞나요?</h2>
    <p id="phone-number" class="phone-number">{{ phone }}</p>
    <div class="two">
      <button type="button" class="btn line" @click="choose('edit')">수정할게요</button>
      <button type="button" class="btn primary" autofocus @click="choose('confirm')">맞아요, 가입할게요</button>
    </div>
  </dialog>
</template>
