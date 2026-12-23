<script setup>
import { computed, onMounted, ref, shallowRef } from 'vue'
import BackButton from '../components/BackButton.vue'
import FacePhoto from '../components/FacePhoto.vue'
import LoadingFace from '../components/LoadingFace.vue'
import PhotoPicker from '../components/PhotoPicker.vue'
import StepNav from '../components/StepNav.vue'
import {
  changed, edited, face, future, image, loadImage, loadRegions, matchChugumi, past, record, redo, regions,
  renderError, rendering, resetAll, setFace, setImage, setStrength, strengths, undo,
} from '../design'
import { areaPath } from '../face/areas'
import { detectFace } from '../face/detect'
import { VIEW } from '../face/draw'
import { useZoom } from '../face/zoom'

const status = ref('')       // '' | 'busy' (나누는 중) | 'match' (추구미에 맞추는 중)
const error = ref('')
const regionCode = ref('')   // 고른 부위
const filterCode = ref('')   // 고른 필터
const original = ref(false)  // 원본 보기
const sliding = ref(false)   // 강도를 움직이는 중 (바뀌는 모습이 보이게 부위 표시를 숨김)
const side = ref(false)      // 원본과 나란히 보기
const message = ref('')      // 안내 문구
const chugumi = shallowRef(null) // 추구미 사진 (부위를 나눈 뒤에 맞춤)
const chugumiInput = ref(null)
const zoom = useZoom()
const { zoomed } = zoom
const viewBox = [VIEW.x, VIEW.y, VIEW.w, VIEW.h].map((v) => v * 1000).join(' ')

const region = computed(() => regions.value.find((r) => r.code === regionCode.value))
const filter = computed(() => region.value?.filters.find((f) => f.code === filterCode.value))
// AI를 기다리는 동안 보여줄 문구. 기다리는 게 없으면 ''
const waiting = computed(() => {
  if (status.value === 'busy') return 'AI가 얼굴을 부위별로 나누고 있어요'
  if (status.value === 'match') return '추구미에 맞추고 있어요'
  return rendering.value ? '보정하고 있어요' : ''
})
const strength = computed(() => strengths.value[filterCode.value] ?? 0)

// 얼굴 위에서 누를 수 있는 부위. 고른 부위만 마스크로 보임. '얼굴 전체'는 아래 버튼으로만 고르고, 고른 부위는 맨 위에 그림
const shapes = computed(() => regions.value
  .filter((r) => r.code !== 'face' && face.value?.areas[r.code])
  .map((r) => ({ code: r.code, paths: face.value.areas[r.code].map(areaPath) }))
  .sort((a, b) => (a.code === regionCode.value) - (b.code === regionCode.value)))

onMounted(async () => {
  try {
    if (!image.value) setImage(await loadImage('/opening/15.jpg')) // 사진을 올리기 전 예시 얼굴
    await loadRegions()
  } catch (e) {
    error.value = e.message
  }
})

function onPhoto(img) {
  if (changed.value && !confirm('사진을 바꾸면 지금까지 편집한 내용이 사라져요. 바꿀까요?')) return
  zoom.reset()
  setImage(img)
  regionCode.value = ''
  original.value = false
  side.value = false
  error.value = ''
  message.value = ''
}

// 추구미 사진: 부위를 나누기 전이면 기억해두고, 나눈 뒤면 바로 맞춤
async function onChugumi(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file) return
  error.value = ''
  try {
    chugumi.value = await loadImage(URL.createObjectURL(file))
    if (face.value) await match()
  } catch (e) {
    error.value = e.message
  }
}

async function match() {
  status.value = 'match'
  message.value = ''
  try {
    message.value = await matchChugumi(chugumi.value)
  } catch (e) {
    error.value = e.message
  } finally {
    status.value = ''
  }
}

// 버튼을 누르면 AI가 얼굴을 부위별로 나눔
async function split() {
  error.value = ''
  status.value = 'busy'
  const target = image.value
  try {
    await loadRegions()
    const result = await detectFace(target)
    if (target !== image.value) return // 나누는 사이에 사진을 바꿨으면 버림
    await setFace(result)
    zoom.reset() // 얼굴에 맞춰 다시 잘리므로 확대도 처음부터
    if (chugumi.value) await match()
  } catch (e) {
    error.value = e.message
  } finally {
    status.value = ''
  }
}

function chooseRegion(code) {
  if (code !== regionCode.value) {
    regionCode.value = code
    // 필터가 하나뿐이면 바로 고름
    const filters = region.value?.filters ?? []
    filterCode.value = filters.length === 1 ? filters[0].code : ''
  }
  original.value = false
  message.value = ''
}

// 슬라이더를 움직이는 동안은 화면만 바꾸고, 손을 떼면 실행 취소 기록을 남김
let before = null
function onSlide(event) {
  before ??= strengths.value
  sliding.value = true
  original.value = false
  setStrength(filterCode.value, Number(event.target.value))
}
// 제자리로 돌려놓고 떼면 change가 오지 않아서, 부위 표시는 pointerup·touchend에서도 되돌림
function onSlideEnd() {
  sliding.value = false
  if (before) record(before)
  before = null
}

const isRegionChanged = (r) => r.filters.some((f) => strengths.value[f.code])
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton /><RouterLink class="logo" to="/">역삼언니</RouterLink></div>
      <div class="history">
        <button class="icon" aria-label="실행 취소" :disabled="!past.length" @click="undo">
          <svg viewBox="0 0 24 24"><path d="M9 14 4 9l5-5M4 9h10.5a5.5 5.5 0 0 1 0 11H11" /></svg>
        </button>
        <button class="icon" aria-label="다시 실행" :disabled="!future.length" @click="redo">
          <svg viewBox="0 0 24 24"><path d="m15 14 5-5-5-5M20 9H9.5a5.5 5.5 0 0 0 0 11H13" /></svg>
        </button>
      </div>
      <div class="history">
        <RouterLink class="icon" to="/guide" aria-label="사용 방법">
          <svg viewBox="0 0 24 24"><path d="M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM9.5 9.5a2.5 2.5 0 1 1 3.5 2.3c-.6.3-1 .8-1 1.5v.4M12 16.8v.1" /></svg>
        </RouterLink>
        <RouterLink class="text next" to="/result">다음</RouterLink>
      </div>
    </header>
    <StepNav :step="1" />

    <div class="stage" @click="chooseRegion('')">
      <!-- 원본과 나란히 보기 -->
      <div v-if="side" class="sides">
        <div><FacePhoto class="zoomable" :image="image" :crop="face?.crop" :zoom="zoom" label="원본 얼굴" v-on="zoom.on" @click.capture="zoom.onClickCapture" /><span class="badge">원본</span></div>
        <div><FacePhoto class="zoomable" :image="edited ?? image" :crop="face?.crop" :zoom="zoom" label="편집한 얼굴" v-on="zoom.on" @click.capture="zoom.onClickCapture" /><span class="badge">편집본</span></div>
      </div>
      <FacePhoto v-else class="zoomable" :image="original ? image : edited ?? image" :crop="face?.crop" :zoom="zoom" :label="original ? '원본 얼굴' : '편집 중인 얼굴'" v-on="zoom.on" @click.capture="zoom.onClickCapture">
        <svg v-if="face && !original" :class="{ sliding }" :viewBox="viewBox" aria-hidden="true">
          <g v-for="shape in shapes" :key="shape.code" :class="['area', { on: shape.code === regionCode }]" :data-region="shape.code" @click.stop="chooseRegion(shape.code)">
            <path v-for="path in shape.paths" :key="path" :d="path" />
          </g>
        </svg>
      </FacePhoto>
      <span v-if="!side" class="badge">{{ changed && !original ? '편집본' : '원본' }}</span>
      <PhotoPicker v-if="!side" @photo="onPhoto" @error="error = $event" />
      <button v-if="zoomed" type="button" class="zoom-reset" @click.stop="zoom.reset">원래 크기로</button>
      <div class="stage-foot">
        <LoadingFace v-if="waiting" :label="waiting" />
        <p v-if="error || renderError" class="alert" role="alert">{{ error || renderError }}</p>
        <p v-else-if="message" class="alert info" role="status">{{ message }}</p>
      </div>
    </div>

    <div class="compare">
      <button class="text" :disabled="!changed" @click="original = !original; side = false">{{ original ? '편집본 보기' : '원본 보기' }}</button>
      <button class="text" :disabled="!changed" @click="side = !side; original = false">{{ side ? '크게 보기' : '나란히 보기' }}</button>
      <button v-if="face" class="text" :disabled="!!status" @click="chugumiInput.click()">추구미 맞추기</button>
      <button class="text" :disabled="!changed" @click="resetAll(); original = side = false">전체 초기화</button>
      <input ref="chugumiInput" type="file" accept="image/*" aria-label="추구미 사진 선택" hidden @change="onChugumi" />
    </div>

    <!-- 부위를 나누기 전 -->
    <section v-if="!face" class="panel split">
      <p>AI가 얼굴을 부위별로 나눠드려요</p>
      <button class="text chugumi" :disabled="!!status" @click="chugumiInput.click()">
        <img v-if="chugumi" :src="chugumi.src" alt="" />{{ chugumi ? '추구미 사진 바꾸기' : '+ 추구미 사진 올리기 (선택)' }}
      </button>
      <button class="btn primary" :disabled="!image || status === 'busy'" @click="split">눌러서 부위 나누기</button>
      <p class="hint">사진은 AI 분석에만 쓰고 저장하지 않아요</p>
    </section>

    <!-- 부위 → 필터 → 강도 -->
    <section v-else class="panel">
      <div class="chips" role="group" aria-label="부위">
        <button v-for="r in regions" :key="r.code" :class="['chip', { on: r.code === regionCode }]" :aria-pressed="r.code === regionCode" @click="chooseRegion(r.code)">
          {{ r.name }}<i v-if="isRegionChanged(r)" class="dot" />
        </button>
      </div>

      <p v-if="!region" class="hint empty">얼굴에서 바꾸고 싶은 부위를 눌러보세요</p>
      <template v-else>
        <div class="tools" role="group" :aria-label="region.name + ' 필터'">
          <button v-for="f in region.filters" :key="f.code" :class="['tool', { on: f.code === filterCode }]" :aria-pressed="f.code === filterCode" @click="filterCode = f.code; original = false">
            {{ f.name }}<i v-if="strengths[f.code]" class="dot" />
          </button>
        </div>
        <div class="control">
          <template v-if="filter">
            <output>{{ strength }}</output>
            <input type="range" min="0" max="10" step="0.5" :value="strength" :aria-label="filter.name + ' 강도'" :style="{ '--fill': strength * 10 + '%' }" @input="onSlide" @change="onSlideEnd" @pointerup="sliding = false" @touchend="sliding = false" />
          </template>
          <p v-else class="hint">바꾸고 싶은 항목을 골라주세요</p>
        </div>
      </template>
    </section>
  </main>
</template>
