<script setup>
// AI를 기다릴 때 보여주는 로딩: ㅇㅅㅇㄴ 글자가 차례로 튀어오름 (움직임은 style.css의 .hop)
defineProps({ label: { type: String, default: '불러오는 중이에요' } })
</script>

<template>
  <div class="loading-face" role="status" aria-live="polite">
    <svg class="letters" viewBox="0 0 183 56" aria-hidden="true">
      <circle class="hop" cx="20" cy="34" r="15" />
      <path class="hop" d="M52 50 68 18 84 50" />
      <circle class="hop" cx="116" cy="34" r="15" />
      <path class="hop" d="M148 18v20a12 12 0 0 0 12 12h18" />
    </svg>
    <p>{{ label }}</p>
  </div>
</template>
