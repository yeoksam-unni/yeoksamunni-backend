// 얼굴 디자인 상태. 디자인 화면과 추천 화면이 같이 씀 (새로고침하면 사라짐)
import { computed, ref, shallowRef, watch } from 'vue'
import { getRegions, renderFace, startFromChugumi } from './api'
import { keepOnReload } from './back'
import { regionMask } from './face/draw'
import { toBase64 } from './face/photo'

export const image = shallowRef(null)   // 원본 사진. 부위를 나누면 AI가 얼굴 주변만 자른 사진으로 바뀜
export const edited = shallowRef(null)  // AI가 보정한 사진. 바꾼 곳이 없으면 null
export const face = shallowRef(null)    // AI가 나눈 부위. 나누기 전이면 null
export const regions = shallowRef([])   // 백엔드의 부위 → 필터 목록
export const strengths = ref({})        // { 필터코드: 강도 0.5~10 }. 0이면 지움
export const past = ref([])
export const future = ref([])
export const rendering = ref(false)     // 보정하는 중
export const renderError = ref('')
export const areas = ref({})            // 브러시 필터로 칠한 면적 (추천 계산에 씀)
export const reportId = ref(null)       // 지금 디자인으로 만든 리포트. 디자인을 바꾸면 null

export const changed = computed(() => Object.keys(strengths.value).length > 0)
keepOnReload(() => changed.value) // 새로고침하면 사라지므로 브라우저가 한 번 물어봄

// 백엔드로 보내는 모양: [{ filterCode, strength }]
export const editList = computed(() =>
  Object.entries(strengths.value).map(([filterCode, strength]) => ({ filterCode, strength })))

export function filterName(code) {
  return regions.value.flatMap((r) => r.filters).find((f) => f.code === code)?.name ?? code
}

export async function loadRegions() {
  if (!regions.value.length) regions.value = await getRegions()
}

export function loadImage(src) {
  return new Promise((resolve, reject) => {
    const img = new Image()
    img.onload = () => resolve(img)
    img.onerror = () => reject(new Error('사진을 열지 못했어요. 다른 사진으로 다시 올려주세요.'))
    img.src = src
  })
}

export function setImage(img) {
  image.value = img
  edited.value = null
  face.value = null
  strengths.value = {}
  past.value = []
  future.value = []
  reportId.value = null
}

export async function setFace(result) {
  image.value = await loadImage('data:image/jpeg;base64,' + result.photo)
  face.value = result
}

/* 강도가 바뀌면 AI에 보정을 요청. 슬라이더를 움직이는 동안은 0.2초 멈췄을 때만 보냄 */
let timer = null
let lastId = 0
watch(strengths, () => {
  clearTimeout(timer)
  const id = ++lastId
  renderError.value = ''
  reportId.value = null
  rendering.value = changed.value && !!face.value
  if (!rendering.value) {
    edited.value = null
    areas.value = {}
  } else timer = setTimeout(() => render(id), 200)
})

async function render(id) {
  const { photo, landmarks, depth } = face.value
  try {
    const result = await renderFace({ image: photo, landmarks, depth, edits: strengths.value, masks: brushMasks() })
    const img = await loadImage('data:image/jpeg;base64,' + result.image)
    if (id === lastId) { // 그사이 강도를 또 바꿨으면 버림
      edited.value = img
      areas.value = result.areas
    }
  } catch (e) {
    if (id === lastId) renderError.value = e.message
  } finally {
    if (id === lastId) rendering.value = false
  }
}

function brushMasks() {
  const masks = {}
  for (const code of Object.keys(strengths.value)) {
    const codes = regions.value.filter((r) => r.filters.some((f) => f.code === code && f.brush)).map((r) => r.code)
    if (codes.length) masks[code] = regionMask(face.value, codes)
  }
  return masks
}

// 추구미 사진의 얼굴 비율에 가까운 강도로 맞춤. 화면에 보여줄 안내 문구를 돌려줌
export async function matchChugumi(img) {
  const chugumi = await toBase64(img)
  const result = await startFromChugumi({ landmarks: face.value.landmarks, chugumi })
  if (result.status === 'ok') {
    record(strengths.value)
    // 원래 고른 피부·볼륨 필터는 그대로 두고 모양 필터만 바꿈
    strengths.value = { ...strengths.value, ...result.edits }
  }
  return result.message
}

export function setStrength(code, value) {
  const next = { ...strengths.value }
  if (value > 0) next[code] = value
  else delete next[code]
  strengths.value = next
}

/* 실행 취소, 다시 실행 */
export function record(before) {
  past.value = [...past.value, before]
  future.value = []
}
export function undo() {
  future.value = [strengths.value, ...future.value]
  strengths.value = past.value.at(-1)
  past.value = past.value.slice(0, -1)
}
export function redo() {
  past.value = [...past.value, strengths.value]
  strengths.value = future.value[0]
  future.value = future.value.slice(1)
}
export function resetAll() {
  record(strengths.value)
  strengths.value = {}
}
