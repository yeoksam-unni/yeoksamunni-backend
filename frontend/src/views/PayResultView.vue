<script setup>
// 토스 결제창에서 돌아온 화면. 카드사 앱을 거치면 로그인이 없는 사파리에서 열릴 수도 있음
import { onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { confirmPayment } from '../api'
import BackButton from '../components/BackButton.vue'
import LoadingFace from '../components/LoadingFace.vue'
import { returnTo } from '../back'
import { member } from '../member'
import { forgetOrder, paymentReturn } from '../payment'

const router = useRouter()
const RETRY = 10         // 확인 중이면 3초마다 최대 10번 다시 물어봄
const result = ref(null) // { status, credits, message }
const waiting = ref(true)
let timer = null

onMounted(() => {
  const back = paymentReturn()
  if (back?.pay === 'success' && back.paymentKey && back.orderId) return check(back, RETRY)
  waiting.value = false
  forgetOrder()
  const canceled = back?.code === 'PAY_PROCESS_CANCELED'
  result.value = { status: canceled ? 'CANCELED' : 'FAILED', message: canceled ? '' : back?.message }
})
onBeforeUnmount(() => clearTimeout(timer))

// 같은 주문으로 여러 번 불러도 서버가 한 번만 충전함
async function check(back, left) {
  waiting.value = true
  try {
    result.value = await confirmPayment({ paymentKey: back.paymentKey, orderId: back.orderId, amount: Number(back.amount) })
  } catch (e) {
    // 400, 404는 다시 해도 같음. 나머지(연결 끊김 등)는 승인됐을 수도 있어서 실패라고 하지 않음
    result.value = [400, 404].includes(e.status) ? { status: 'FAILED', message: e.message } : { status: 'CONFIRMING' }
  }
  if (result.value.status === 'CONFIRMING' && left > 0) {
    timer = setTimeout(() => check(back, left - 1), 3000)
    return
  }
  waiting.value = false
  if (result.value.status !== 'CONFIRMING') forgetOrder()
}

const TITLES = { DONE: '충전했어요', CONFIRMING: '결제를 확인하고 있어요', CANCELED: '결제를 취소했어요', FAILED: '결제하지 못했어요' }
</script>

<template>
  <main class="screen">
    <header class="bar"><div class="bar-left"><BackButton /><span class="logo">역삼언니</span></div></header>
    <div class="scroll nothing" aria-live="polite">
      <LoadingFace v-if="waiting" label="결제를 확인하고 있어요" />
      <template v-else>
        <h1>{{ TITLES[result.status] }}</h1>
        <p v-if="result.status === 'DONE'">{{ result.credits }}크레딧이 들어왔어요. 테스트 결제라 돈은 빠져나가지 않아요.</p>
        <p v-else-if="result.status === 'CONFIRMING'" class="sub">시간이 조금 걸리고 있어요. 확인되면 크레딧이 자동으로 들어오니 다시 결제하지 않아도 돼요.</p>
        <p v-else-if="result.message" class="sub">{{ result.message }}</p>
        <button v-if="member" class="btn primary" @click="returnTo(router, '/credits')">크레딧 보기</button>
        <p v-else class="sub">홈 화면의 역삼언니 앱에서 결제했다면, 이 창을 닫고 앱으로 돌아가서 크레딧을 확인해 주세요.</p>
      </template>
    </div>
  </main>
</template>
