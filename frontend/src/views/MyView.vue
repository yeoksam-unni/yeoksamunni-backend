<script setup>
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { getCredit, getLedger, getPhone, getPosts, getReports, getSchedules, logout, updatePhone } from '../api'
import BackButton from '../components/BackButton.vue'
import CreditList from '../components/CreditList.vue'
import GmsKey from '../components/GmsKey.vue'
import PhoneInput from '../components/PhoneInput.vue'
import TabBar from '../components/TabBar.vue'
import WithdrawDialog from '../components/WithdrawDialog.vue'
import { useBackClose } from '../back'
import { changed } from '../design'
import { dateTimeText, phoneText } from '../format'
import { member } from '../member'
import { forgetOpening } from '../opening'
import { goLogin } from '../router'
import { setTheme, theme } from '../theme'

const reports = ref([])
const schedules = ref([])
const posts = ref([])
const credit = ref(null)
const ledger = ref([])
const loading = ref(true)
const error = ref('')
const phone = ref('')
const newPhone = ref('')
const editing = ref(false)
const saving = ref(false)
const phoneError = ref('')
const phoneInput = ref(null)
const editButton = ref(null)
const withdrawDialog = ref(null)
const left = ref(false) // 탈퇴를 마친 상태
const loggingOut = ref(false)
let leaving = null
const THEMES = { system: '기기 설정', light: '라이트', dark: '다크' }
useBackClose(() => editing.value, () => closePhone())

onMounted(async () => {
  try {
    const [r, s, p, my, c, l] = await Promise.all([getReports(), getSchedules(), getPosts({ mine: true }), member.value.guest ? null : getPhone(), getCredit(), getLedger()])
    credit.value = c
    ledger.value = l.slice(0, 3)
    phone.value = phoneText(my?.phone)
    reports.value = r
    schedules.value = s.slice(0, 3)
    posts.value = p.posts.slice(0, 5)
  } catch (e) {
    error.value = e.message
  } finally {
    loading.value = false
  }
})

async function editPhone() {
  newPhone.value = phone.value
  phoneError.value = ''
  editing.value = true
  await nextTick()
  phoneInput.value.focus()
}

async function closePhone() {
  editing.value = false
  await nextTick()
  editButton.value.focus()
}

async function savePhone() {
  phoneError.value = ''
  saving.value = true
  try {
    phone.value = phoneText((await updatePhone(newPhone.value)).phone)
    await closePhone()
  } catch (e) {
    phoneError.value = e.message
  } finally {
    saving.value = false
  }
}

// 인사 문구가 천천히 나타나고(1.5초, style.css의 .farewell) 1초 더 보인 뒤 오프닝으로. 움직임 줄이기면 1.5초만 보여줌
function onWithdrawn() {
  left.value = true
  const still = window.matchMedia('(prefers-reduced-motion: reduce)').matches
  leaving = setTimeout(() => {
    forgetOpening()
    goLogin('/opening')
  }, still ? 1500 : 2500)
}
onBeforeUnmount(() => clearTimeout(leaving))

async function onLogout() {
  if (member.value?.guest && !confirm('둘러보기를 끝낼까요? 만든 리포트와 일정이 사라지고 다시 볼 수 없어요.')) return
  if (!member.value?.guest && changed.value && !confirm('로그아웃하면 편집하던 얼굴 디자인이 사라져요. 로그아웃할까요?')) return
  loggingOut.value = true
  try {
    await logout()
    await goLogin()
  } catch (e) {
    error.value = e.message
  } finally {
    loggingOut.value = false
  }
}
</script>

<template>
  <main v-if="left" class="screen farewell"><p role="alert">탈퇴했어요.<br />그동안 이용해 주셔서 감사해요</p></main>
  <main v-else class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton /><h1 class="page-title">마이</h1></div>
      <button class="text" :disabled="loggingOut" @click="onLogout">로그아웃</button>
    </header>

    <div class="scroll home">
      <h2>{{ member?.nickname }}님, 안녕하세요?</h2>
      <section v-if="member?.guest" class="summary">
        <p>둘러보기 중이에요. 로그아웃하거나 24시간이 지나면 기록이 사라지고 다시 들어올 수 없어요.</p>
        <RouterLink class="btn primary" to="/signup">가입하고 기록 남기기</RouterLink>
      </section>
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-else-if="loading" class="sub">불러오는 중</p>

      <template v-else>
        <h2>크레딧</h2>
        <p class="credit-left">{{ credit.balance }}<span class="sub small"> 남음</span></p>
        <div :class="['credit-actions', { two: !member?.guest }]">
          <RouterLink v-if="!member?.guest" class="btn primary" to="/credits">충전하기</RouterLink>
          <RouterLink class="btn line" to="/credits?show=ledger">전체 내역 보기</RouterLink>
        </div>
        <CreditList :entries="ledger" />
        <GmsKey />

        <template v-if="!member?.guest">
          <h2>내 정보</h2>
          <dl class="info">
            <div class="info-row"><dt class="sub">이메일</dt><dd>{{ member?.email }}</dd></div>
            <div v-if="!editing" class="info-row">
              <dt class="sub">전화번호</dt><dd aria-live="polite">{{ phone || '아직 없어요' }}</dd>
              <button ref="editButton" class="text accent" aria-label="전화번호 수정" @click="editPhone">수정</button>
            </div>
          </dl>
          <form v-if="editing" class="form phone-form" @submit.prevent="savePhone" @keydown.esc="closePhone">
            <PhoneInput ref="phoneInput" v-model="newPhone" aria-label="새 전화번호" />
            <p v-if="phoneError" class="error" role="alert">{{ phoneError }}</p>
            <div class="two phone-actions">
              <button type="button" class="btn line" @click="closePhone">취소</button>
              <button class="btn primary" :disabled="saving">{{ saving ? '저장하는 중' : '저장' }}</button>
            </div>
          </form>
          <p class="sub small info-note">전화번호는 리포트 알림을 보내드릴 때만 써요</p>
        </template>

        <h2>내 리포트</h2>
        <p v-if="!reports.length" class="sub">아직 만든 리포트가 없어요. <RouterLink class="accent" to="/design">얼굴 디자인 시작하기</RouterLink></p>
        <ul class="cards">
          <li v-for="report in reports" :key="report.id">
            <RouterLink class="card" :to="`/reports/${report.id}`">
              <h3>{{ report.title ?? '나의 디자인' }}</h3>
              <p>{{ report.topProcedures.join(', ') || '연결된 시술 없음' }}</p>
              <small class="sub">{{ dateTimeText(report.createdAt) }}, {{ report.editCount }}곳 바꿈</small>
            </RouterLink>
          </li>
        </ul>

        <h2>다가오는 일정</h2>
        <p v-if="!schedules.length" class="sub">잡아둔 일정이 없어요. <RouterLink class="accent" to="/calendar">캘린더 열기</RouterLink></p>
        <ul class="links">
          <li v-for="s in schedules" :key="s.id"><RouterLink to="/calendar"><b>{{ s.title }}</b><span class="sub">{{ dateTimeText(s.scheduledAt) }}</span></RouterLink></li>
        </ul>

        <h2>내가 쓴 글</h2>
        <p v-if="!posts.length" class="sub">아직 쓴 글이 없어요. <RouterLink class="accent" to="/posts">수다방 가기</RouterLink></p>
        <ul class="links">
          <li v-for="post in posts" :key="post.id"><RouterLink :to="`/posts/${post.id}`"><b>{{ post.title }}</b><span class="sub">댓글 {{ post.commentCount }}</span></RouterLink></li>
        </ul>
      </template>
      <h2>화면 모드</h2>
      <div class="segments" role="group" aria-label="화면 모드">
        <button v-for="(name, key) in THEMES" :key="key" :class="{ on: theme === key }" :aria-pressed="theme === key" @click="setTheme(key)">{{ name }}</button>
      </div>
      <button v-if="member && !member.guest" class="text sub withdraw" @click="withdrawDialog.open()">회원 탈퇴</button>
    </div>
    <WithdrawDialog ref="withdrawDialog" @done="onWithdrawn" />
    <TabBar />
  </main>
</template>
