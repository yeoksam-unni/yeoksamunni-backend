<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { returnTo } from '../back'
import { reportId } from '../design'

// step: 지금 단계. id: 보고 있는 리포트 (지난 리포트를 열었을 때)
const props = defineProps({ step: Number, id: [String, Number] })
const report = computed(() => props.id ?? reportId.value)
const router = useRouter()
const go = (path) => returnTo(router, path) // 왔다 갔다 해도 이력이 쌓이지 않게
</script>

<template>
  <nav class="steps" aria-label="작업 단계">
    <a href="#/design" :class="{ now: step === 1 }" @click.prevent="go('/design')">1 얼굴 디자인</a>
    <a :href="report ? `#/reports/${report}` : '#/result'" :class="{ now: step === 2 }" @click.prevent="go(report ? `/reports/${report}` : '/result')">2 추천·리포트</a>
    <a v-if="report" :href="`#/reports/${report}/chat`" :class="{ now: step === 3 }" @click.prevent="go(`/reports/${report}/chat`)">3 질문하기</a>
    <span v-else>3 질문하기</span>
  </nav>
</template>
