<script setup>
// 첫 접속 인트로: 글자가 튀어오름(1.2초) → 얼굴로 모임(0.7초) → 사라짐(0.3초). 모양과 움직임은 style.css의 .splash
import { onBeforeUnmount, onMounted, ref } from 'vue'

const emit = defineEmits(['done'])
const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches
const step = ref(still ? 'face' : 'hop')   // 'hop' | 'face' | 'out'
let timers = []

// 끝났을 때와 건너뛸 때 모두 여기로 옴. done은 한 번만 보냄
function finish() {
  if (!timers.length) return
  stop()
  emit('done')
}
function stop() {
  timers.forEach(clearTimeout)
  timers = []
  window.removeEventListener('keydown', finish)
}

onMounted(() => {
  window.addEventListener('keydown', finish)
  timers = still
    ? [setTimeout(finish, 600)]
    : [
        setTimeout(() => { step.value = 'face' }, 1200),
        setTimeout(() => { step.value = 'out' }, 1900),
        setTimeout(finish, 2200),
      ]
})
onBeforeUnmount(stop)
</script>

<template>
  <!-- pointerdown에 닫으면 이어지는 click이 뒤 화면의 버튼을 누를 수 있어서 click을 씀 -->
  <div :class="['splash', { formed: step !== 'hop', out: step === 'out' }]" @click="finish">
    <svg class="letters" viewBox="0 0 140 140" role="img" aria-label="역삼언니">
      <rect width="140" height="140" rx="32" />
      <ellipse class="blush" cx="54" cy="82" rx="9" ry="5" />
      <ellipse class="blush" cx="108" cy="82" rx="9" ry="5" />
      <!-- .hop은 튀어오르기만 하고, 자리와 크기는 안쪽 .part가 정함. ㄴ은 턱선을 작게 줄여둔 것 -->
      <g>
        <g class="hop"><circle class="part eye-left" r="15" /></g>
        <g class="hop"><path class="part nose" d="M-16 16 0 -16 16 16" /></g>
        <g class="hop"><circle class="part eye-right" r="15" /></g>
        <g class="hop"><path class="part jaw" d="M 34 28 V 92 Q 34 116 58 116 H 112" /></g>
      </g>
    </svg>
  </div>
</template>
