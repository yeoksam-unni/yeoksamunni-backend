<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getPosts } from '../api'
import BackButton from '../components/BackButton.vue'
import TabBar from '../components/TabBar.vue'
import { dateText } from '../format'
import { loadProcedures, procedureGroups } from '../procedures'

const route = useRoute()
const router = useRouter()
const posts = ref([])
const hasNext = ref(false)
const page = ref(0)
const loading = ref(false)
const error = ref('')

// 고른 시술은 주소에 넣음 (/posts?procedure=1). 글을 보고 뒤로 와도 유지됨
const procedure = computed(() => route.query.procedure ?? '')

onMounted(() => loadProcedures().catch((e) => { error.value = e.message }))
watch(procedure, () => load(0), { immediate: true })

async function load(target) {
  const wanted = procedure.value
  error.value = ''
  loading.value = true
  try {
    const result = await getPosts({ page: target, ...(wanted && { procedureId: wanted }) })
    if (wanted !== procedure.value) return // 그사이 다른 시술을 골랐으면 버림
    posts.value = target ? [...posts.value, ...result.posts] : result.posts
    hasNext.value = result.hasNext
    page.value = target
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
}

const choose = (event) => router.replace({ path: '/posts', query: event.target.value ? { procedure: event.target.value } : {} })
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton /><h1 class="page-title">수다방</h1></div>
      <RouterLink class="text accent more" :to="{ path: '/posts/new', query: route.query }">글쓰기</RouterLink>
    </header>

    <div class="scroll form">
      <RouterLink class="card question-card" to="/questions">
        <b>발표 질문함</b>
        <p class="sub">발표를 듣다가 궁금한 점을 남겨주세요. 둘러보기 중에도 쓸 수 있어요.</p>
      </RouterLink>
      <label>
        시술
        <select :value="procedure" @change="choose">
          <option value="">전체 글</option>
          <optgroup v-for="g in procedureGroups" :key="g.category" :label="g.category">
            <option v-for="p in g.items" :key="p.id" :value="String(p.id)">{{ p.name }}</option>
          </optgroup>
        </select>
      </label>

      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="!posts.length && !loading" class="sub empty-text">아직 글이 없어요. 첫 글을 남겨보세요.</p>
      <ul class="links">
        <li v-for="post in posts" :key="post.id">
          <RouterLink :to="`/posts/${post.id}`">
            <small class="accent">{{ post.procedureName ?? '자유 수다' }}</small>
            <b>{{ post.title }}</b>
            <span class="sub clamp">{{ post.content }}</span>
            <small class="sub">{{ post.nickname }}, {{ dateText(post.createdAt) }}, 댓글 {{ post.commentCount }}</small>
          </RouterLink>
        </li>
      </ul>
      <button v-if="hasNext" class="btn line" :disabled="loading" @click="load(page + 1)">더 보기</button>
    </div>
    <TabBar />
  </main>
</template>
