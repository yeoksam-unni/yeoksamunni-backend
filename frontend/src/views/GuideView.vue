<script setup>
import { computed, ref } from 'vue'
import { useRouter } from 'vue-router'
import BackButton from '../components/BackButton.vue'
import { returnTo, useBackClose } from '../back'
import { finishGuide } from '../guide'

const router = useRouter()
const steps = [
  { image: '/guide/1.jpg', title: '정면 사진을 올려요', text: '올리거나 바로 찍을 수 있어요. 닮고 싶은 추구미 사진이 있으면 같이 올려보세요.' },
  { image: '/guide/2.jpg', title: '바꾸고 싶은 부위를 눌러요', text: 'AI가 얼굴을 부위별로 나눠줘요. 누른 부위에 맞는 도구가 아래에 나와요.' },
  { image: '/guide/3.jpg', title: '막대를 움직여 바꿔봐요', text: '원본과 나란히 비교하고, 마음에 안 들면 전체 초기화로 되돌려요.' },
  { image: '/guide/4.jpg', title: '리포트를 들고 상담 가요', text: '관련 시술과 의사에게 물어볼 질문을 정리해서 PDF로 받을 수 있어요.' },
]
const now = ref(0)
const last = computed(() => now.value === steps.length - 1)

useBackClose(() => now.value > 0, () => now.value--) // 뒤로가기는 앞 설명으로

function start() {
  finishGuide()
  returnTo(router, '/design', 'replace')
}
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton /><span class="logo">역삼언니</span></div>
      <button class="text" @click="start">건너뛰기</button>
    </header>
    <div class="scroll guide">
      <img :src="steps[now].image" alt="" />
      <div aria-live="polite">
        <h1>{{ steps[now].title }}</h1>
        <p class="sub">{{ steps[now].text }}</p>
      </div>
      <p class="count">{{ now + 1 }} / {{ steps.length }}</p>
    </div>
    <div class="dock two">
      <button class="btn line" :disabled="now === 0" @click="now--">이전</button>
      <button class="btn primary" @click="last ? start() : now++">{{ last ? '시작하기' : '다음' }}</button>
    </div>
  </main>
</template>
