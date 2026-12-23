<script>
// 쓰다가 로그인이 풀린 글. 같은 사람이 다시 로그인하면 되돌려 줌
let kept = null // { owner, id, form }
</script>

<script setup>
// 글쓰기와 수정. id가 있으면 수정
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { createPost, getPost, updatePost } from '../api'
import BackButton from '../components/BackButton.vue'
import { goBack, returnTo, useUnsaved } from '../back'
import { member } from '../member'
import { loadProcedures, procedureGroups } from '../procedures'

const props = defineProps({ id: String })
const route = useRoute()
const router = useRouter()
const form = reactive({ procedureId: Number(route.query.procedure) || null, title: '', content: '' })
const busy = ref(true)
const error = ref('')
const owner = member.value?.id
let before = JSON.stringify(form)
const dirty = () => JSON.stringify(form) !== before
useUnsaved(dirty, '쓰던 글이 저장되지 않아요. 나갈까요?')
onBeforeUnmount(() => { kept = !member.value && dirty() ? { owner, id: props.id, form: { ...form } } : null })

onMounted(async () => {
  try {
    await loadProcedures()
    if (props.id) {
      const { post } = await getPost(props.id)
      if (!post.mine) return router.replace(`/posts/${props.id}`)
      Object.assign(form, { procedureId: post.procedureId, title: post.title, content: post.content })
    }
    before = JSON.stringify(form)
    if (kept && kept.owner === owner && kept.id === props.id) Object.assign(form, kept.form)
    kept = null
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
})

async function save() {
  error.value = ''
  busy.value = true
  try {
    const { post } = await (props.id ? updatePost(props.id, form) : createPost(form))
    before = JSON.stringify(form)
    returnTo(router, `/posts/${post.id}`, 'replace')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton fallback="/posts" /><h1 class="page-title">{{ id ? '글 수정' : '글쓰기' }}</h1></div>
      <button class="text" @click="goBack(router, '/posts')">취소</button>
    </header>
    <form class="column" @submit.prevent="save">
      <div class="scroll form">
        <label>
          시술
          <select v-model="form.procedureId">
            <option :value="null">자유 수다</option>
            <optgroup v-for="g in procedureGroups" :key="g.category" :label="g.category">
              <option v-for="p in g.items" :key="p.id" :value="p.id">{{ p.name }}</option>
            </optgroup>
          </select>
        </label>
        <label>제목<input v-model="form.title" maxlength="100" required /></label>
        <label>내용<textarea v-model="form.content" maxlength="3000" rows="10" required /></label>
        <p class="sub small">내 경험은 사람마다 다를 수 있어요. 병원 홍보나 연락처, 다른 사람의 사진과 이름은 올리지 말아주세요.</p>
      </div>
      <div class="dock">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <button class="btn primary" :disabled="busy">{{ id ? '수정하기' : '올리기' }}</button>
      </div>
    </form>
  </main>
</template>
