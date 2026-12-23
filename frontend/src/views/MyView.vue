<script setup>
import { onMounted, ref } from 'vue'
import { getPosts, getReports, getSchedules, logout } from '../api'
import TabBar from '../components/TabBar.vue'
import { dateTimeText } from '../format'
import { member } from '../member'
import { goLogin } from '../router'

const reports = ref([])
const schedules = ref([])
const posts = ref([])
const loading = ref(true)
const error = ref('')

onMounted(async () => {
  try {
    const [r, s, p] = await Promise.all([getReports(), getSchedules(), getPosts({ mine: true })])
    reports.value = r
    schedules.value = s.slice(0, 3)
    posts.value = p.posts.slice(0, 5)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
})

async function onLogout() {
  if (member.value?.guest && !confirm('둘러보기를 끝낼까요? 만든 리포트와 일정이 사라지고 다시 볼 수 없어요.')) return
  try {
    await logout()
    goLogin()
  } catch (e) {
    error.value = e.message
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar">
      <RouterLink class="logo" to="/">역삼언니</RouterLink>
      <button class="text" @click="onLogout">로그아웃</button>
    </header>

    <div class="scroll home">
      <h1>{{ member?.nickname }}님, 안녕하세요?</h1>
      <section v-if="member?.guest" class="summary">
        <p>둘러보기 중이에요. 로그아웃하거나 24시간이 지나면 기록이 사라지고 다시 들어올 수 없어요.</p>
        <RouterLink class="btn primary" to="/signup">가입하고 기록 남기기</RouterLink>
      </section>
      <p v-else class="sub">{{ member?.email }}</p>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="loading" class="sub">불러오는 중</p>

      <template v-else>
        <h2>내 리포트</h2>
        <p v-if="!reports.length" class="sub">아직 만든 리포트가 없어요. <RouterLink class="accent" to="/design">얼굴 디자인 시작하기</RouterLink></p>
        <ul class="cards">
          <li v-for="report in reports" :key="report.id">
            <RouterLink class="card" :to="`/reports/${report.id}`">
              <h3>{{ report.title ?? '나의 디자인' }}</h3>
              <p>{{ report.topProcedures.join(', ') || '연결된 시술 없음' }}</p>
              <small class="sub">{{ dateTimeText(report.createdAt) }}, {{ report.editCount }}곳 바꿈</small>
            </RouterLink>
          </li>
        </ul>

        <h2>다가오는 일정</h2>
        <p v-if="!schedules.length" class="sub">잡아둔 일정이 없어요. <RouterLink class="accent" to="/calendar">캘린더 열기</RouterLink></p>
        <ul class="links">
          <li v-for="s in schedules" :key="s.id"><RouterLink to="/calendar"><b>{{ s.title }}</b><span class="sub">{{ dateTimeText(s.scheduledAt) }}</span></RouterLink></li>
        </ul>

        <h2>내가 쓴 글</h2>
        <p v-if="!posts.length" class="sub">아직 쓴 글이 없어요. <RouterLink class="accent" to="/posts">수다방 가기</RouterLink></p>
        <ul class="links">
          <li v-for="post in posts" :key="post.id"><RouterLink :to="`/posts/${post.id}`"><b>{{ post.title }}</b><span class="sub">댓글 {{ post.commentCount }}</span></RouterLink></li>
        </ul>
      </template>
    </div>
    <TabBar />
  </main>
</template>
