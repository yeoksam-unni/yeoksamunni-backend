<script setup>
import { computed, ref, watch } from 'vue'
import { createSchedule, deleteSchedule, getSchedules, updateSchedule } from '../api'
import BackButton from '../components/BackButton.vue'
import TabBar from '../components/TabBar.vue'
import { useBackClose, useUnsaved } from '../back'
import { dateText, dayKey, timeText } from '../format'
import { downtimeDays, downtimeSplit, parseDowntime } from '../downtime'
import { loadProcedures, procedureGroups, procedures } from '../procedures'

const today = new Date()
const month = ref(new Date(today.getFullYear(), today.getMonth(), 1)) // 보고 있는 달의 1일
const selected = ref(dayKey(today))
const schedules = ref([])
const lastMonth = ref([])   // 지난달 말 시술의 회복 기간이 이번 달로 넘어올 수 있어서 같이 불러옴
const form = ref(null)       // 입력 중인 일정. 없으면 null
const saving = ref(false)
const error = ref('')

// 앞의 빈칸(null) + 1일부터 말일까지
const days = computed(() => {
  const y = month.value.getFullYear()
  const m = month.value.getMonth()
  const count = new Date(y, m + 1, 0).getDate()
  return [
    ...Array(month.value.getDay()).fill(null),
    ...Array.from({ length: count }, (_, i) => dayKey(new Date(y, m, i + 1))),
  ]
})
const daily = computed(() => schedules.value.filter((s) => s.scheduledAt.startsWith(selected.value)))
const busyDays = computed(() => new Set(schedules.value.map((s) => s.scheduledAt.slice(0, 10))))
const picked = computed(() => procedures.value.find((p) => p.id === form.value?.procedureId))
// 회복 기간 표시: 앞 60%는 진하게, 나머지는 연하게
// 입력 중인 일정도 저장 전에 미리 보여줌 (수정 중이면 원래 일정 대신)
const draft = computed(() =>
  form.value && picked.value && form.value.date
    ? [{ scheduledAt: `${form.value.date}T00:00`, downtimeText: picked.value.downtimeText }]
    : [],
)
const shown = computed(() =>
  [...lastMonth.value, ...schedules.value].filter((s) => s.id !== form.value?.id).concat(draft.value))
const marks = computed(() => downtimeDays(shown.value, dayKey))
const hasMarks = computed(() => days.value.some((d) => d && marks.value[d]))
// 이번 달 달력에 실제로 칠해진 일정들의 증상 (중복 없이)
const monthSymptoms = computed(() => {
  const painted = shown.value.filter((s) => {
    const own = downtimeDays([s], dayKey)
    return days.value.some((d) => d && own[d])
  })
  return [...new Set(painted.flatMap((s) => parseDowntime(s.downtimeText).symptoms))]
})
const pickedDown = computed(() => {
  const d = parseDowntime(picked.value?.downtimeText)
  return { ...d, ...downtimeSplit(d.days) }
})

watch(month, load, { immediate: true })
loadProcedures().catch((e) => { error.value = e.message })

async function load() {
  const target = month.value
  try {
    const prev = new Date(target.getFullYear(), target.getMonth() - 1, 1)
    const [before, list] = await Promise.all([getSchedules(dayKey(prev).slice(0, 7)), getSchedules(dayKey(target).slice(0, 7))])
    if (target !== month.value) return // 그사이 달을 또 넘겼으면 버림
    lastMonth.value = before
    schedules.value = list
  } catch (e) {
    error.value = e.message
  }
}

// 입력하던 일정 닫기. 바꾼 내용이 있으면 먼저 물어봄
let before = ''
const LOSE = '입력하던 일정이 저장되지 않아요. 나갈까요?'
const dirty = () => !!form.value && JSON.stringify(form.value) !== before
function closeForm() {
  if (dirty() && !confirm(LOSE)) return false
  form.value = null
  return true
}
useBackClose(() => !!form.value, closeForm)
useUnsaved(dirty, LOSE)

function pick(day) {
  if (closeForm()) selected.value = day
}

function move(step) {
  if (!closeForm()) return
  month.value = new Date(month.value.getFullYear(), month.value.getMonth() + step, 1)
  selected.value = dayKey(month.value)
}

function open(schedule) {
  error.value = ''
  form.value = schedule
    ? { id: schedule.id, procedureId: schedule.procedureId, title: schedule.customTitle ?? '', date: schedule.scheduledAt.slice(0, 10), time: schedule.scheduledAt.slice(11, 16), memo: schedule.memo ?? '' }
    : { id: null, procedureId: null, title: '', date: selected.value, time: '14:00', memo: '' }
  before = JSON.stringify(form.value)
}

// 이름을 비워두면 '시술 이름 + 상담'으로 보여줌. 이름은 저장하지 않으니 시술을 바꾸거나 시술 이름이 바뀌어도 따라감
const autoTitle = computed(() => (picked.value ? `${picked.value.name} 상담` : ''))

async function save() {
  const { id, procedureId, title, date, time, memo } = form.value
  const body = { procedureId, title: title.trim() || null, memo, scheduledAt: `${date}T${time}:00` }
  await run(async () => {
    await (id ? updateSchedule(id, body) : createSchedule(body))
    selected.value = date
    const [y, m] = date.split('-').map(Number)
    month.value = new Date(y, m - 1, 1) // 다른 달로 옮겼을 수 있음 (watch가 다시 불러옴)
  })
}

function remove() {
  if (confirm('이 일정을 삭제할까요?')) run(() => deleteSchedule(form.value.id).then(load))
}

async function run(action) {
  error.value = ''
  saving.value = true
  try {
    await action()
    form.value = null
  } catch (e) {
    error.value = e.message
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar"><div class="bar-left"><BackButton /><h1 class="page-title">시술 캘린더</h1></div></header>

    <div class="scroll">
      <div class="month">
        <button class="icon" aria-label="이전 달" @click="move(-1)"><svg viewBox="0 0 24 24"><path d="m14 6-6 6 6 6" /></svg></button>
        <h2>{{ month.getFullYear() }}년 {{ month.getMonth() + 1 }}월</h2>
        <button class="icon" aria-label="다음 달" @click="move(1)"><svg viewBox="0 0 24 24"><path d="m10 6 6 6-6 6" /></svg></button>
      </div>
      <div class="days">
        <span v-for="name in '일월화수목금토'" :key="name" class="sub">{{ name }}</span>
        <template v-for="(day, i) in days" :key="day ?? `빈칸${i}`">
          <span v-if="!day" />
          <button v-else :class="[{ on: day === selected, today: day === dayKey(today) }, marks[day] && 'down-' + marks[day]]" :aria-pressed="day === selected" :aria-label="dateText(day) + (busyDays.has(day) ? ', 일정 있음' : '') + (marks[day] ? ', 회복 기간' : '')" @click="pick(day)">
            {{ Number(day.slice(8)) }}<i v-if="busyDays.has(day)" />
          </button>
        </template>
      </div>


      <p v-if="error" class="error" role="alert">{{ error }}</p>

      <form v-if="form" class="form sheet" @submit.prevent="save">
        <div v-if="pickedDown.days" class="downtime">
          <p><b>예상 회복 약 {{ pickedDown.days }}일</b><span v-if="pickedDown.symptoms.length"> · {{ pickedDown.symptoms.join(', ') }}</span></p>
          <p v-if="hasMarks" class="legend sub">
            <i class="strong" />{{ monthSymptoms.length ? monthSymptoms.join('·') + ' 심할 수 있어요' : '회복 초반기' }}
            <i class="light" />회복 후반기
          </p>
        </div>
        <p v-else-if="picked" class="downtime sub"> 당일 회복이라 일상생활에 큰 지장이 없어요 </p>
        <h2>{{ form.id ? '일정 수정' : '일정 추가' }}</h2>
        <label>
          시술 (선택)
          <select v-model="form.procedureId">
            <option :value="null">목록에 없음 (직접 입력) </option>
            <optgroup v-for="g in procedureGroups" :key="g.category" :label="g.category">
              <option v-for="p in g.items" :key="p.id" :value="p.id">{{ p.name }}</option>
            </optgroup>
          </select>
        </label>
        <p v-if="picked" class="tip">회복: {{ picked.downtimeText }}<br />유지: {{ picked.durationText }}</p>
        <label>일정 이름<input v-model="form.title" maxlength="50" :placeholder="autoTitle" :required="!picked" /></label>
        <div class="two">
          <label>날짜<input v-model="form.date" type="date" required /></label>
          <label>시간<input v-model="form.time" type="time" required /></label>
        </div>
        <label>메모<textarea v-model="form.memo" maxlength="500" rows="3" placeholder="병원 이름, 물어볼 것" /></label>
        <div class="two">
          <button type="button" class="btn line" @click="closeForm">취소</button>
          <button class="btn primary" :disabled="saving">저장</button>
        </div>
        <button v-if="form.id" type="button" class="text danger" :disabled="saving" @click="remove">이 일정 삭제</button>
      </form>

      <section v-else>
        <div class="title-row"><h2>{{ dateText(selected) }}</h2><button class="text accent" @click="open(null)">일정 추가</button></div>
        <p v-if="!daily.length" class="sub">계획된 일정이 없어요.</p>
        <ul class="links">
          <li v-for="s in daily" :key="s.id">
            <button @click="open(s)">
              <b>{{ timeText(s.scheduledAt) }} {{ s.title }}</b>
              <span v-if="s.memo" class="sub">{{ s.memo }}</span>
              <span v-if="s.downtimeText" class="sub">회복: {{ s.downtimeText }}</span>
            </button>
          </li>
        </ul>
      </section>
    </div>
    <TabBar />
  </main>
</template>
