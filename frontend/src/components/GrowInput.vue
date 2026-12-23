<script setup>
// 질문·댓글 입력칸. 글이 길어지면 5줄까지 늘어남. Enter는 보내기, Shift+Enter는 줄바꿈
import { nextTick, ref, watch } from 'vue'

const text = defineModel({ type: String, default: '' })
const box = ref(null)

async function fit() {
  await nextTick()
  if (!box.value) return
  box.value.style.height = 'auto'
  const border = box.value.offsetHeight - box.value.clientHeight
  box.value.style.height = box.value.scrollHeight + border + 'px'
}
watch(text, fit)

function onEnter(event) {
  if (event.isComposing || event.keyCode === 229) return // 한글을 조합하는 중
  event.preventDefault()
  if (text.value.trim()) event.target.form.requestSubmit()
}
</script>

<template>
  <textarea ref="box" v-model="text" class="grow" rows="1" @keydown.enter.exact="onEnter" />
</template>
