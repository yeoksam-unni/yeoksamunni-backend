<script setup>
// 메일로 받은 링크(/#/r/토큰). 로그인 없이 그 리포트만 보여줌
import { ref, watch } from 'vue'
import { openSharedReport } from '../api'
import BackButton from '../components/BackButton.vue'
import ReportDetails from '../components/ReportDetails.vue'
import { loadRegions } from '../design'
import { dateTimeText } from '../format'

const props = defineProps({ token: String })
const report = ref(null)
const error = ref('')

// 열어 둔 화면에서 다른 링크를 열 수도 있음
watch(() => props.token, async (token) => {
  report.value = null
  error.value = ''
  try {
    const [data] = await Promise.all([openSharedReport(token), loadRegions()])
    if (token === props.token) report.value = data
  } catch (e) {
    if (token === props.token) error.value = e.message
  }
}, { immediate: true })
</script>

<template>
  <main class="screen">
    <header class="bar"><div class="bar-left"><BackButton /><RouterLink class="logo" to="/">역삼언니</RouterLink></div></header>
    <div v-if="error" class="scroll nothing" role="alert">
      <h1>리포트를 열 수 없어요</h1>
      <p>{{ error }}</p>
    </div>
    <div v-else class="scroll result">
      <p v-if="!report" class="sub">불러오는 중</p>
      <template v-else>
        <h1>{{ report.title ?? '나의 디자인' }}</h1>
        <p class="sub small">{{ dateTimeText(report.createdAt) }} 작성</p>
        <p v-if="report.summary" class="summary">{{ report.summary }}</p>

        <h2>내 얼굴</h2>
        <dl class="facts">
          <template v-if="report.faceShape"><dt>얼굴형</dt><dd>{{ report.faceShape }}</dd></template>
          <template v-if="report.nowMood"><dt>지금 분위기</dt><dd>{{ report.nowMood }}</dd></template>
          <dt>바꾼 곳</dt><dd>{{ report.edits.map((e) => `${e.filterName} ${e.strength}`).join(', ') }}</dd>
        </dl>

        <template v-if="report.pursuit.line">
          <h2>내 추구미</h2>
          <p class="line-text">{{ report.pursuit.line }}</p>
          <p class="sub small">{{ report.pursuit.types.join(', ') }}</p>
        </template>

        <ReportDetails :report="report" />
      </template>
    </div>
  </main>
</template>
