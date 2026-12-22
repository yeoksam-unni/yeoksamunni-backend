<script setup>
import { computed } from 'vue'
import { reportId } from '../design'

// step: 지금 단계. id: 보고 있는 리포트 (지난 리포트를 열었을 때)
const props = defineProps({ step: Number, id: [String, Number] })
const report = computed(() => props.id ?? reportId.value)
</script>

<template>
  <nav class="steps" aria-label="작업 단계">
    <RouterLink to="/design" :class="{ now: step === 1 }">1 얼굴 디자인</RouterLink>
    <RouterLink :to="report ? `/reports/${report}` : '/result'" :class="{ now: step === 2 }">2 추천·리포트</RouterLink>
    <RouterLink v-if="report" :to="`/reports/${report}/chat`" :class="{ now: step === 3 }">3 질문하기</RouterLink>
    <span v-else>3 질문하기</span>
  </nav>
</template>
