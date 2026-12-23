<script setup>
// 발표 질문함. 게스트도 쓸 수 있음. 5초마다 새 질문을 불러옴. ?big=1이면 발표 화면에 띄우는 큰 글씨
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createPost, deletePost, getPosts } from '../api'
import { useUnsaved } from '../back'
import BackButton from '../components/BackButton.vue'
import { dateTimeText } from '../format'

const GAP = 5000
const TITLE = 100 // 서버의 제목 길이
const route = useRoute()
const router = useRouter()
const big = computed(() => !!route.query.big)
const questions = ref([])
const loaded = ref(false)
const hasNext = ref(false)
const page = ref(0)
const text = ref('')
const busy = ref(false)
const error = ref('')
const stale = ref(false) // 새 질문을 불러오지 못하는 중

useUnsaved(() => !!text.value.trim(), '쓰던 질문이 저장되지 않아요. 나갈까요?')

// 첫 쪽을 다시 받아서, 이미 펼쳐 둔 지난 질문 위에 덮음
async function refresh() {
  try {
    const result = await getPosts({ board: 'QUESTION' })
    const oldest = result.posts.at(-1)?.id ?? 0
    questions.value = [...result.posts, ...questions.value.filter((q) => page.value > 0 && q.id < oldest)]
    if (page.value === 0) hasNext.value = result.hasNext
    loaded.value = true
    stale.value = false
  } catch {
    stale.value = true
  }
}

let timer = null
let left = false
async function loop() {
  if (document.visibilityState === 'visible' && !busy.value) await refresh()
  if (!left) timer = setTimeout(loop, GAP)
}
onMounted(loop)
onBeforeUnmount(() => {
  left = true
  clearTimeout(timer)
})

async function run(action) {
  error.value = ''
  busy.value = true
  try {
    await action()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

const send = () => run(async () => {
  const content = text.value.trim().replace(/\n{3,}/g, '\n\n')
  await createPost({ board: 'QUESTION', title: content.split('\n')[0].slice(0, TITLE), content })
  text.value = ''
  await refresh()
})
const remove = (id) => {
  if (!confirm('이 질문을 삭제할까요?')) return
  run(async () => {
    await deletePost(id)
    questions.value = questions.value.filter((q) => q.id !== id)
  })
}
const more = () => run(async () => {
  const result = await getPosts({ board: 'QUESTION', page: page.value + 1 })
  const shown = new Set(questions.value.map((q) => q.id)) // 그사이 새 질문이 올라오면 같은 글이 또 올 수 있음
  questions.value.push(...result.posts.filter((q) => !shown.has(q.id)))
  hasNext.value = result.hasNext
  page.value++
})
const toggle = () => router.replace({ path: '/questions', query: big.value ? {} : { big: 1 } })
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton fallback="/posts" /><h1 class="page-title">발표 질문함</h1></div>
      <button class="text accent" @click="toggle">{{ big ? '작게 보기' : '크게 보기' }}</button>
    </header>

    <div class="scroll">
      <form v-if="!big" class="question-form" @submit.prevent="send">
        <textarea v-model="text" maxlength="500" rows="3" placeholder="궁금한 점을 적어주세요" aria-label="질문" required />
        <p class="sub small">모두에게 보여요. 이름이나 연락처는 적지 마세요.</p>
        <button class="btn primary" :disabled="busy || !text.trim()">질문 남기기</button>
      </form>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="stale" class="sub small" role="status">새 질문을 불러오지 못했어요. 다시 시도하고 있어요.</p>
      <p v-if="loaded && !questions.length" class="sub empty-text">아직 질문이 없어요. 첫 질문을 남겨보세요.</p>

      <ul>
        <li v-for="q in questions" :key="q.id" class="question">
          <p>{{ q.content }}</p>
          <div class="title-row">
            <small class="sub">{{ q.nickname }}, {{ dateTimeText(q.createdAt) }}</small>
            <button v-if="q.mine && !big" class="text" :disabled="busy" @click="remove(q.id)">삭제</button>
          </div>
        </li>
      </ul>
      <button v-if="hasNext" class="btn line" :disabled="busy" @click="more">더 보기</button>
    </div>
  </main>
</template>
