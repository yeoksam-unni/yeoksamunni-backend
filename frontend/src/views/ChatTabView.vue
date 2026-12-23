<script setup>
// 하단 메뉴의 AI 챗봇. 챗봇은 리포트마다 따로 있어서 가장 최근 리포트의 대화를 엶
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getReports } from '../api'
import BackButton from '../components/BackButton.vue'
import TabBar from '../components/TabBar.vue'
import { dateText } from '../format'
import ChatView from './ChatView.vue'

const route = useRoute()
const router = useRouter()
const reports = ref(null)
const error = ref('')
// 고른 리포트는 주소에 넣음 (/chat?report=3)
const id = computed(() => String((reports.value.find((r) => String(r.id) === route.query.report) ?? reports.value[0]).id))

onMounted(async () => {
  try {
    reports.value = await getReports() // 최신순
  } catch (e) {
    error.value = e.message
  }
})
</script>

<template>
  <ChatView v-if="reports?.length" :id="id" :key="id" tab>
    <label v-if="reports.length > 1" class="pick form">
      <select :value="id" aria-label="물어볼 리포트" @change="router.replace({ path: '/chat', query: { report: $event.target.value } })">
        <option v-for="r in reports" :key="r.id" :value="String(r.id)">{{ r.title ?? '나의 디자인' }} ({{ dateText(r.createdAt) }})</option>
      </select>
    </label>
  </ChatView>
  <main v-else class="screen">
    <header class="bar"><div class="bar-left"><BackButton /><h1 class="page-title">AI 챗봇</h1></div></header>
    <div class="scroll nothing">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="!reports" class="sub">불러오는 중</p>
      <template v-else>
        <h1>리포트를 만들면 물어볼 수 있어요</h1>
        <p class="sub">얼굴 디자인으로 리포트를 만들면, 추천 시술을 바탕으로 AI가 답해 드려요.</p>
        <RouterLink class="btn primary" to="/design">얼굴 디자인 시작하기</RouterLink>
      </template>
    </div>
    <TabBar />
  </main>
</template>
