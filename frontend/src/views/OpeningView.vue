<script setup>
// 로그인 전 첫 화면: 증명사진이 차례로 바뀜 → 문구 → ㅇㅅㅇㄴ이 역삼언니로 → 로그인 버튼
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import GuestStart from '../components/GuestStart.vue'
import { BRAND, LINE, firstOpening, loadPhotos } from '../opening'

const PHOTO_GAP = 100    // 사진 한 장이 보이는 시간
const PHOTO_TIME = 1000  // 문구가 나오기 전까지 사진만 보여주는 시간. 사진은 그 뒤에도 배경에서 계속 넘어감
const TYPE_GAP = 80
const TYPE_STEPS = BRAND.reduce((sum, forms) => sum + forms.length - 1, 0)

const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches
// 이미 봤거나 움직임을 줄인 경우에는 완성된 화면부터
const instant = ref(!firstOpening() || still)
const photos = ref([])       // 불러온 사진 주소
const now = ref(0)           // 지금 맨 위에 보이는 사진
const away = ref(false)      // 사진이 뒤로 물러났는지
const line = ref(false)
const brand = ref(false)
const typed = ref(0)         // 한글 조합이 몇 단계 진행됐는지
const done = ref(false)      // 로그인 버튼까지 나온 상태
let timers = []
let flip = null              // 사진을 넘기는 반복 타이머
let left = false

const letters = computed(() => {
  let rest = typed.value
  return BRAND.map((forms) => {
    const step = Math.min(rest, forms.length - 1)
    rest -= step
    return forms[step]
  })
})

const at = (ms, action) => timers.push(setTimeout(action, ms))

onMounted(async () => {
  if (instant.value) finish()
  const urls = await loadPhotos()
  if (left) return
  photos.value = urls
  if (!still && urls.length > 1) flip = setInterval(() => { now.value = (now.value + 1) % urls.length }, PHOTO_GAP)
  if (!done.value) play(urls.length) // 기다리는 사이에 건너뛰었으면 재생하지 않음
})

function play(count) {
  const start = count ? PHOTO_TIME : 0 // 사진이 하나도 없으면 문구부터
  at(start, () => { away.value = line.value = true })
  at(start + 800, () => { brand.value = true })
  for (let i = 1; i <= TYPE_STEPS; i++) at(start + 1150 + i * TYPE_GAP, () => { typed.value = i })
  at(start + 1800, finish)
}

function finish() {
  timers.forEach(clearTimeout)
  typed.value = TYPE_STEPS
  away.value = line.value = brand.value = done.value = true
}

function skip() {
  if (done.value) return
  instant.value = true
  finish()
}

onBeforeUnmount(() => {
  left = true
  clearInterval(flip)
  timers.forEach(clearTimeout)
})
</script>

<template>
  <main :class="['screen', 'opening', { instant }]" @click="skip">
    <header class="bar"><button v-if="!done" class="text sub" @click.stop="skip">건너뛰기</button></header>

    <div class="opening-stage">
      <div :class="['pile', { away }]" aria-hidden="true">
        <img v-for="(url, i) in photos" :key="url" :class="{ now: i === now }" :src="url" alt="" />
      </div>
      <p :class="['opening-line', { show: line }]">{{ LINE }}</p>
      <h1 :class="['opening-brand', { show: brand }]" aria-label="역삼언니"><span v-for="(letter, i) in letters" :key="i" aria-hidden="true">{{ letter }}</span></h1>
    </div>

    <div :class="['opening-foot', { show: done }]">
      <RouterLink class="btn primary" to="/login">이메일로 로그인하기</RouterLink>
      <GuestStart />
      <RouterLink class="swap" to="/signup">처음이에요? 회원가입</RouterLink>
    </div>
  </main>
</template>
