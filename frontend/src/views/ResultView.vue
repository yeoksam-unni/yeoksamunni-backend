<script setup>
// 리포트 만들기: 바꾼 곳을 확인하고 소제목을 정하면 AI가 리포트를 씀
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { createReport } from '../api'
import FaceCanvas from '../components/FaceCanvas.vue'
import LoadingFace from '../components/LoadingFace.vue'
import StepNav from '../components/StepNav.vue'
import { areas, changed, edited, editList, face, filterName, image, loadRegions, reportId } from '../design'

const router = useRouter()
const title = ref('')
const budget = ref('EFFECT')
const moodConsent = ref(false)
const saving = ref(false)
const error = ref('')

onMounted(async () => {
  await loadRegions().catch(() => {}) // 필터 이름을 보여주려고
  const strongest = [...editList.value].sort((a, b) => b.strength - a.strength)[0]
  if (strongest) title.value = `${filterName(strongest.filterCode)} 중심 디자인`
})

// 같은 내용으로 다시 누르면 같은 키를 보내서 리포트가 하나만 생김. 내용을 바꾸면 다른 요청이라 새 키
let lastBody = ''
let requestKey = ''
function keyFor(body) {
  const text = JSON.stringify(body)
  if (text !== lastBody) {
    lastBody = text
    // randomUUID는 https나 localhost에서만 있음
    requestKey = crypto.randomUUID?.() ?? `${Date.now()}-${Math.random().toString(36).slice(2)}`
  }
  return requestKey
}

async function create() {
  error.value = ''
  saving.value = true
  try {
    const body = {
      edits: editList.value,
      areas: areas.value,
      title: title.value,
      budget: budget.value,
      image: face.value.photo,
      landmarks: face.value.landmarks,
      moodConsent: moodConsent.value,
    }
    const report = await createReport(body, keyFor(body))
    reportId.value = report.id
    router.replace(`/reports/${report.id}`)
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar"><RouterLink class="logo" to="/">역삼언니</RouterLink></header>
    <StepNav :step="2" />

    <div v-if="!changed" class="scroll nothing">
      <h1>아직 바꾼 곳이 없어요</h1>
      <p class="sub">얼굴에서 부위를 바꾸면 관련 시술을 알려드려요.</p>
      <RouterLink class="btn primary" to="/design">얼굴 디자인 하러 가기</RouterLink>
    </div>

    <form v-else class="column" @submit.prevent="create">
      <div class="scroll result form">
        <h1>이 디자인으로 리포트를 만들까요?</h1>
        <div class="pair">
          <figure><div class="crop"><FaceCanvas :image="image" :crop="face?.crop" label="원본 얼굴" /></div><figcaption>원본</figcaption></figure>
          <figure><div class="crop"><FaceCanvas :image="edited ?? image" :crop="face?.crop" label="편집한 얼굴" /></div><figcaption>편집본</figcaption></figure>
        </div>

        <h2>바꾼 곳</h2>
        <ul class="changes">
          <li v-for="edit in editList" :key="edit.filterCode">
            <span>{{ filterName(edit.filterCode) }}</span><b>{{ edit.strength }}</b>
            <div class="meter"><i :style="{ width: edit.strength * 10 + '%' }" /></div>
          </li>
        </ul>

        <h2>리포트 설정</h2>
        <label>
          소제목
          <input v-model="title" maxlength="50" required />
        </label>
        <fieldset>
          <legend>시술 추천 기준</legend>
          <label class="check"><input v-model="budget" type="radio" value="EFFECT" /> 효과 위주</label>
          <label class="check"><input v-model="budget" type="radio" value="VALUE" /> 가성비</label>
        </fieldset>
        <label class="check">
          <input v-model="moodConsent" type="checkbox" />
          <span>지금 내 분위기도 볼래요 (선택)<small class="sub">원본 사진이 외부 AI(Claude)로 전송돼요. 역삼언니는 사진을 저장하지 않아요.</small></span>
        </label>
      </div>
      <div class="dock">
        <p v-if="error" class="error" role="alert">{{ error }}</p>
        <LoadingFace v-if="saving" label="AI가 리포트를 쓰고 있어요" />
        <button class="btn primary" :disabled="saving">리포트 만들기</button>
      </div>
    </form>
  </main>
</template>
