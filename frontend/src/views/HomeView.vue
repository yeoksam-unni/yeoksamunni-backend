<script setup>
import { onMounted, ref } from 'vue'
import { getPosts, getSchedules } from '../api'
import ThemeButton from '../components/ThemeButton.vue'
import TabBar from '../components/TabBar.vue'
import { changed } from '../design'
import { dateTimeText } from '../format'
import { member } from '../member'

const next = ref(null)    // 가장 가까운 일정
const posts = ref([])
const error = ref('')

onMounted(async () => {
  try {
    const [schedules, page] = await Promise.all([getSchedules(), getPosts()])
    next.value = schedules[0] ?? null
    posts.value = page.posts.slice(0, 3)
  } catch (e) {
    error.value = e.message
  }
})
</script>

<template>
  <main class="screen">
    <header class="bar"><span class="logo">역삼언니</span><ThemeButton /></header>

    <div class="scroll home">
      <h1>{{ member?.nickname }}님, 안녕하세요?</h1>

      <RouterLink class="start" to="/design">
        <img src="/opening/15.jpg" alt="" />
        <span class="btn primary">{{ changed ? '이어서 디자인하기' : '얼굴 디자인 시작하기' }}</span>
      </RouterLink>

      <p v-if="error" class="error" role="alert">{{ error }}</p>

      <ul class="links">
        <li>
          <RouterLink to="/calendar">
            <b>시술 캘린더</b>
            <span class="sub">{{ next ? `${dateTimeText(next.scheduledAt)} ${next.title}` : '상담이나 시술 날짜를 적어두세요' }}</span>
          </RouterLink>
        </li>
        <li>
          <RouterLink to="/fortune">
            <b>관상 AI</b>
            <span class="sub">내 얼굴형으로 재미로 보는 관상</span>
          </RouterLink>
        </li>
      </ul>

      <div class="title-row"><h2>수다방 새 글</h2><RouterLink class="text more" to="/posts">더 보기</RouterLink></div>
      <p v-if="!posts.length && !error" class="sub">아직 글이 없어요. 첫 글을 남겨보세요.</p>
      <ul class="links">
        <li v-for="post in posts" :key="post.id">
          <RouterLink :to="`/posts/${post.id}`"><b>{{ post.title }}</b><span class="sub">{{ post.procedureName ?? '자유 수다' }}, 댓글 {{ post.commentCount }}</span></RouterLink>
        </li>
      </ul>
    </div>
    <TabBar />
  </main>
</template>
