<script setup>
import { computed, nextTick, onMounted, ref } from 'vue'
import { askChat, getChat, getReport } from '../api'
import BackButton from '../components/BackButton.vue'
import GrowInput from '../components/GrowInput.vue'
import StepNav from '../components/StepNav.vue'
import TabBar from '../components/TabBar.vue'
import { costText, loadCredit } from '../credit'
import { newKey } from '../requestKey'
import { downloadReport } from '../report'

const props = defineProps({ id: String, tab: Boolean }) // tab: 하단 메뉴로 들어온 경우 (ChatTabView)
const report = ref(null)
const messages = ref([])
const text = ref('')
const pending = ref('')       // 답을 기다리는 질문
const downloading = ref(false)
const error = ref('')
const message = ref('')
const box = ref(null)

// 아직 질문이 없을 때 보여줄 예시: 추천 시술로 만듦
const examples = computed(() => {
  const [a, b] = report.value?.recommendations.map((r) => r.name) ?? []
  if (!a) return ['모공에는 어떤 시술이 좋아요?', '필러랑 보톡스는 뭐가 달라요?']
  return [`${a} 받으면 많이 아파요?`, `${a} 효과는 얼마나 가요?`, b ? `${a}랑 ${b}는 뭐가 달라요?` : `${a} 부작용이 있어요?`]
})

onMounted(async () => {
  loadCredit()
  try {
    ;[report.value, messages.value] = await Promise.all([getReport(props.id), getChat(props.id)])
    scrollDown()
  } catch (e) {
    error.value = e.message
  }
})

// 실패해서 같은 질문을 다시 보내면 같은 키를 써서, 답은 만들어졌는데 연결만 끊긴 경우 크레딧을 또 쓰지 않음
let lastQuestion = ''
let requestKey = ''
function keyFor(question) {
  if (question !== lastQuestion) {
    lastQuestion = question
    requestKey = newKey()
  }
  return requestKey
}

async function ask(question) {
  question = question.trim().replace(/\n{3,}/g, '\n\n') // 빈 줄은 한 줄까지만
  if (!question || pending.value) return
  error.value = message.value = ''
  pending.value = question
  text.value = ''
  scrollDown()
  try {
    messages.value.push(await askChat(props.id, question, keyFor(question)))
    lastQuestion = '' // 답을 받았으면 같은 질문도 새 질문
  } catch (e) {
    error.value = e.message
    text.value = question // 다시 보낼 수 있게 되돌림
  } finally {
    pending.value = ''
    loadCredit()
    scrollDown()
  }
}

async function finish() {
  error.value = message.value = ''
  downloading.value = true
  try {
    message.value = (await downloadReport(report.value)).message
  } catch (e) {
    error.value = e.message
  } finally {
    downloading.value = false
  }
}

async function scrollDown() {
  await nextTick()
  if (box.value) box.value.scrollTop = box.value.scrollHeight
}
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton /><h1 v-if="tab" class="page-title">AI 챗봇</h1><RouterLink v-else class="logo" to="/">역삼언니</RouterLink></div>
      <button class="text accent" :disabled="!report || downloading" @click="finish">{{ downloading ? '만드는 중' : '최종 리포트 받기' }}</button>
    </header>
    <slot v-if="tab" />
    <StepNav v-else :step="3" :id="id" />

    <div ref="box" class="scroll chat" aria-live="polite">
      <div v-if="report && !messages.length && !pending" class="nothing">
        <h1>시술이 궁금하면 물어보세요</h1>
        <p class="sub">물어본 내용은 의사에게 할 질문으로 정리해서 최종 리포트에 넣어드려요. 질문이 없으면 추천 시술의 기본 질문을 넣어요.</p>
        <button v-for="example in examples" :key="example" class="example" @click="ask(example)">{{ example }}</button>
      </div>

      <template v-for="m in messages" :key="m.id">
        <p class="me">{{ m.question }}</p>
        <div :class="['answer', { urgent: m.status === 'urgent' }]">
          <p>{{ m.answer }}</p>
          <details v-if="m.sources.length">
            <summary>출처 {{ m.sources.length }}개</summary>
            <a v-for="s in m.sources" :key="s.url" :href="s.url" target="_blank" rel="noopener noreferrer">{{ s.name }}</a>
          </details>
        </div>
      </template>
      <template v-if="pending">
        <p class="me">{{ pending }}</p>
        <p class="answer sub">답을 찾고 있어요</p>
      </template>
    </div>

    <form class="dock" @submit.prevent="ask(text)">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="message" class="small" role="status">{{ message }}</p>
      <div class="ask">
        <GrowInput v-model="text" maxlength="500" placeholder="예: 다음 날 화장해도 돼요?" aria-label="질문" />
        <button class="btn primary" :disabled="!text.trim() || !!pending">보내기</button>
      </div>
      <p class="sub tiny">{{ costText('CHAT') || '질문마다 크레딧을 써요.' }} 일반 정보이고 진료를 대신하지 않아요. 질문은 외부 AI로 전송될 수 있으니 이름이나 연락처는 적지 마세요.</p>
    </form>
    <TabBar v-if="tab" />
  </main>
</template>
