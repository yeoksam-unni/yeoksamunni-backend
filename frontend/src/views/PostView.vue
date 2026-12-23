<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createComment, deleteComment, deletePost, getPost } from '../api'
import { dateTimeText } from '../format'
import { member } from '../member'

const props = defineProps({ id: String })
const router = useRouter()
const post = ref(null)
const comments = ref([])
const text = ref('')
const busy = ref(false)
const error = ref('')

onMounted(() => run(async () => show(await getPost(props.id))))

function show(data) {
  post.value = data.post
  comments.value = data.comments
}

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

const addComment = () => run(async () => {
  show(await createComment(props.id, text.value))
  text.value = ''
})
const removeComment = (id) => run(async () => {
  await deleteComment(props.id, id)
  comments.value = comments.value.filter((c) => c.id !== id)
})
const removePost = () => run(async () => {
  if (!confirm('이 글을 삭제할까요? 댓글도 같이 지워져요.')) return
  await deletePost(props.id)
  router.replace('/posts')
})
</script>

<template>
  <main class="screen">
    <header class="bar">
      <RouterLink class="text more" to="/posts">목록</RouterLink>
      <div v-if="post?.mine" class="history">
        <RouterLink class="text more" :to="`/posts/${id}/edit`">수정</RouterLink>
        <button class="text danger" :disabled="busy" @click="removePost">삭제</button>
      </div>
    </header>

    <div class="scroll">
      <article v-if="post" class="post">
        <small class="accent">{{ post.procedureName ?? '자유 수다' }}</small>
        <h1>{{ post.title }}</h1>
        <p class="sub small">{{ post.nickname }}, {{ dateTimeText(post.createdAt) }}</p>
        <p class="content">{{ post.content }}</p>
      </article>

      <section v-if="post">
        <h2>댓글 {{ comments.length }}</h2>
        <ul class="links">
          <li v-for="c in comments" :key="c.id" class="comment">
            <div class="title-row"><small class="sub">{{ c.nickname }}, {{ dateTimeText(c.createdAt) }}</small><button v-if="c.mine" class="text" :disabled="busy" @click="removeComment(c.id)">삭제</button></div>
            <p>{{ c.content }}</p>
          </li>
        </ul>
      </section>
    </div>

    <div v-if="member?.guest" class="dock">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <RouterLink class="btn line" to="/signup">가입하고 댓글 쓰기</RouterLink>
    </div>
    <form v-else class="dock" @submit.prevent="addComment">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <div v-if="post" class="ask">
        <input v-model="text" maxlength="500" placeholder="댓글 쓰기" aria-label="댓글" />
        <button class="btn primary" :disabled="!text.trim() || busy">등록</button>
      </div>
    </form>
  </main>
</template>
