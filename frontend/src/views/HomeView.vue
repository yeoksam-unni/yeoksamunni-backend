<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { getReports, logout } from '../api'
import { member } from '../member'

const router = useRouter()
const reports = ref([])
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  try {
    reports.value = await getReports()
  } catch (e) {
    if (e.status === 401) return goLogin() // 로그인 시간이 끝난 경우
    error.value = e.message
  } finally {
    loading.value = false
  }
})

async function onLogout() {
  try {
    await logout()
    goLogin()
  } catch (e) {
    error.value = e.message
  }
}

function goLogin() {
  member.value = null
  router.push('/login')
}

const dateText = (value) => new Date(value).toLocaleDateString('ko-KR')
</script>

<template>
  <main class="screen">
    <header class="bar">
      <span class="logo">역삼언니</span>
      <button class="text" @click="onLogout">로그아웃</button>
    </header>

    <div class="scroll home">
      <h1>{{ member?.nickname }}님,<br />어떤 모습이 궁금해요?</h1>

      <!-- TODO 얼굴 디자인 화면이 생기면 RouterLink로 바꾸기 -->
      <div class="start">
        <img src="/portrait.jpg" alt="" />
        <button class="btn primary" disabled>얼굴 디자인 (준비 중)</button>
      </div>

      <h2>내 리포트</h2>
      <p v-if="loading" class="sub">불러오는 중</p>
      <p v-else-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="!reports.length" class="sub">아직 만든 리포트가 없어요. 부위를 바꿔보면 여기에 모여요.</p>
      <ul v-else class="cards">
        <li v-for="report in reports" :key="report.id" class="card">
          <small class="sub">{{ dateText(report.createdAt) }} · {{ report.editCount }}곳 바꿈</small>
          <h3>{{ report.topProcedures.join(', ') || '추천 시술 없음' }}</h3>
          <p v-if="report.memo" class="sub">{{ report.memo }}</p>
        </li>
      </ul>
    </div>
  </main>
</template>
