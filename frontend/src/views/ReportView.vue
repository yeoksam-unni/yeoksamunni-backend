<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { deleteReport, getReport, updatePursuit, updateReport } from '../api'
import FaceCanvas from '../components/FaceCanvas.vue'
import StepNav from '../components/StepNav.vue'
import { edited, face, filterName, image, loadRegions, reportId } from '../design'
import { dateTimeText } from '../format'
import { downloadReport } from '../report'

const MOODS = ['청순', '귀여움', '시크', '화려함']

const router = useRouter()
const props = defineProps({ id: String })
const report = ref(null)
const error = ref('')
const message = ref('')
const busy = ref('')          // '' | 'title' | 'pursuit' | 'pdf' | 'delete'
const editing = ref('')       // '' | 'title' | 'line' (수정 중인 칸)
const draft = ref('')
const moods = ref([])         // 고른 분위기

// 사진은 저장하지 않아서, 방금 디자인한 리포트일 때만 보여줌
const hasPhotos = computed(() => reportId.value === Number(props.id) && edited.value)
const moodChanged = computed(() => [...moods.value].sort().join() !== [...report.value.pursuit.types].sort().join())

onMounted(async () => {
  try {
    const [data] = await Promise.all([getReport(props.id), loadRegions()])
    show(data)
  } catch (e) {
    error.value = e.message
  }
})

function show(data) {
  report.value = data
  moods.value = [...data.pursuit.types]
  editing.value = ''
}

async function run(name, action) {
  error.value = ''
  message.value = ''
  busy.value = name
  try {
    await action()
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = ''
  }
}

function edit(name, value) {
  editing.value = name
  draft.value = value ?? ''
}

// 분위기는 1~2개. 세 번째를 누르면 가장 먼저 고른 것을 뺌
function toggleMood(mood) {
  if (!moods.value.includes(mood)) moods.value = [...moods.value, mood].slice(-2)
  else if (moods.value.length > 1) moods.value = moods.value.filter((m) => m !== mood)
}

const saveTitle = () => run('title', async () => show(await updateReport(props.id, { title: draft.value })))
const saveLine = () => run('pursuit', async () => show(await updatePursuit(props.id, { types: moods.value, line: draft.value })))
const rewrite = () => run('pursuit', async () => show(await updatePursuit(props.id, { types: moods.value })))
const download = () => run('pdf', async () => {
  const result = await downloadReport(report.value)
  report.value.questions = result.questions
  message.value = result.message
})
const remove = () => run('delete', async () => {
  if (!confirm('이 리포트를 삭제할까요? 되돌릴 수 없어요.')) return
  await deleteReport(props.id)
  if (reportId.value === Number(props.id)) reportId.value = null
  router.replace('/my')
})
</script>

<template>
  <main class="screen">
    <header class="bar">
      <RouterLink class="logo" to="/">역삼언니</RouterLink>
      <button v-if="report" class="text" :disabled="!!busy" @click="remove">삭제</button>
    </header>
    <StepNav :step="2" :id="id" />

    <div class="scroll result">
      <p v-if="!report && !error" class="sub">불러오는 중</p>
      <template v-if="report">
        <form v-if="editing === 'title'" class="inline" @submit.prevent="saveTitle">
          <input v-model="draft" maxlength="50" aria-label="소제목" required />
          <button class="text" :disabled="!!busy">저장</button>
        </form>
        <div v-else class="title-row">
          <h1>{{ report.title ?? '나의 디자인' }}</h1>
          <button class="text" @click="edit('title', report.title)">수정</button>
        </div>
        <p class="sub small">{{ dateTimeText(report.createdAt) }} 작성</p>

        <p v-if="report.summary" class="summary">{{ report.summary }}</p>

        <h2>내 얼굴</h2>
        <div v-if="hasPhotos" class="pair">
          <figure><div class="crop"><FaceCanvas :image="image" :crop="face.crop" label="원본 얼굴" /></div><figcaption>수정 전</figcaption></figure>
          <figure><div class="crop"><FaceCanvas :image="edited" :crop="face.crop" label="편집한 얼굴" /></div><figcaption>수정 후</figcaption></figure>
        </div>
        <dl class="facts">
          <template v-if="report.faceShape"><dt>얼굴형</dt><dd>{{ report.faceShape }}</dd></template>
          <template v-if="report.nowMood"><dt>지금 분위기</dt><dd>{{ report.nowMood }}</dd></template>
          <dt>바꾼 곳</dt><dd>{{ report.edits.map((e) => `${e.filterName} ${e.strength}`).join(', ') }}</dd>
        </dl>

        <template v-if="report.pursuit.line">
          <h2>내 추구미</h2>
          <form v-if="editing === 'line'" class="inline" @submit.prevent="saveLine">
            <input v-model="draft" maxlength="60" aria-label="추구미 문장" required />
            <button class="text" :disabled="!!busy">저장</button>
          </form>
          <p v-else class="line-text">{{ report.pursuit.line }}</p>
          <div class="moods" role="group" aria-label="추구하는 분위기 (최대 2개)">
            <button v-for="mood in MOODS" :key="mood" :class="{ on: moods.includes(mood) }" :aria-pressed="moods.includes(mood)" @click="toggleMood(mood)">{{ mood }}</button>
          </div>
          <div class="actions">
            <button v-if="moodChanged" class="text" :disabled="!!busy" @click="rewrite">{{ busy === 'pursuit' ? '쓰는 중' : '이 분위기로 다시 쓰기' }}</button>
            <button v-else class="text" :disabled="!!busy || !report.pursuit.retryLeft" @click="rewrite">{{ busy === 'pursuit' ? '쓰는 중' : `다른 문장 보기 (${report.pursuit.retryLeft}번 남음)` }}</button>
            <button v-if="editing !== 'line'" class="text" @click="edit('line', report.pursuit.line)">직접 수정</button>
          </div>
        </template>

        <h2>상담해볼 시술</h2>
        <p v-if="!report.recommendations.length" class="sub">연결된 시술이 없어요. 상담 때 직접 물어보세요.</p>
        <ul class="cards">
          <li v-for="r in report.recommendations" :key="r.procedureId" class="card">
            <small class="sub">{{ r.category }}</small>
            <div class="title-row"><h3>{{ r.name }}</h3><span v-if="r.level" :class="['level', { strong: r.level === '추천' }]">{{ r.level }}</span></div>
            <p>{{ r.reason ?? `${r.reasonFilters.map(filterName).join(', ')} 때문에 골랐어요` }}</p>
            <dl class="facts">
              <template v-if="r.cost"><dt>비용</dt><dd>약 {{ r.cost }}<template v-if="r.costBasis"> ({{ r.costBasis }})</template></dd></template>
              <dt>유지기간</dt><dd>{{ r.duration ?? '상담 때 확인' }}</dd>
              <dt>회복기간</dt><dd>{{ r.downtime ?? '상담 때 확인' }}</dd>
            </dl>
            <p v-if="r.alternatives.length" class="sub">비슷한 시술: {{ r.alternatives.join(', ') }}</p>
          </li>
        </ul>

        <template v-if="report.questions.length">
          <h2>피부과에서 물어볼 질문</h2>
          <ul class="questions"><li v-for="q in report.questions" :key="q.question">{{ q.question }}</li></ul>
        </template>

        <p class="notice sub">{{ report.notice }} 편집한 사진은 시뮬레이션이라 실제 결과와 달라요.</p>
      </template>
    </div>

    <div class="dock">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="message" class="small" role="status">{{ message }}</p>
      <div v-if="report" class="two">
        <button class="btn line" :disabled="!!busy" @click="download">{{ busy === 'pdf' ? '만드는 중' : 'PDF 받기' }}</button>
        <RouterLink class="btn primary" :to="`/reports/${id}/chat`">궁금한 점 물어보기</RouterLink>
      </div>
    </div>
  </main>
</template>
