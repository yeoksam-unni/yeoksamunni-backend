<script setup>
// 크레딧 잔액, 테스트 결제로 충전, 사용 내역
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { getCredit, getLedger, getOrder, getProducts } from '../api'
import { allowLeave, useBackClose } from '../back'
import BackButton from '../components/BackButton.vue'
import CreditList from '../components/CreditList.vue'
import TabBar from '../components/TabBar.vue'
import { changed } from '../design'
import { joinMessage, member } from '../member'
import { closePay, forgetOrder, lastOrder, pay, payOpen } from '../payment'

const PAGE = 20 // 서버가 한 번에 주는 내역 수
const credit = ref(null)
const products = ref([])
const ledger = ref([])
const more = ref(false)
const loadingMore = ref(false)
const ledgerTitle = ref(null)
const route = useRoute()
let shown = false // '전체 내역 보기'로 들어왔을 때 한 번만 내역으로 내림
const paying = ref('')
const error = ref('')
const message = ref('')

async function load() {
  try {
    await checkLastOrder()
    const [c, p, l] = await Promise.all([getCredit(), getProducts(), getLedger()])
    credit.value = c
    products.value = p
    ledger.value = l
    more.value = l.length === PAGE
    if (route.query.show === 'ledger' && !shown) {
      shown = true
      await nextTick()
      ledgerTitle.value?.scrollIntoView()
    }
  } catch (e) {
    error.value = e.message
  }
}

// 카드사 앱을 거쳐 사파리에서 결제가 끝나면 이 앱은 결과를 모르므로, 돌아왔을 때 서버에 물어봄
async function checkLastOrder() {
  const id = lastOrder()
  if (!id || member.value?.guest) return
  const order = await getOrder(id).catch((e) => (e.status === 404 ? { status: 'GONE' } : null))
  if (!order) return
  message.value = order.status === 'DONE' ? `${order.credits}크레딧을 충전했어요.`
    : order.status === 'CONFIRMING' ? '결제를 확인하고 있어요. 확인되면 크레딧이 들어와요.' : ''
  if (!['READY', 'CONFIRMING'].includes(order.status)) forgetOrder()
}

const onVisible = () => { if (document.visibilityState === 'visible' && !paying.value) load() }
onMounted(() => { load(); document.addEventListener('visibilitychange', onVisible) })
onBeforeUnmount(() => document.removeEventListener('visibilitychange', onVisible))

async function loadMore() {
  loadingMore.value = true
  try {
    const next = await getLedger(ledger.value.at(-1).id)
    ledger.value.push(...next)
    more.value = next.length === PAGE
  } catch (e) {
    error.value = e.message
  } finally {
    loadingMore.value = false
  }
}

useBackClose(payOpen, closePay)
onBeforeUnmount(closePay)

async function charge(product) {
  if (member.value.guest) {
    joinMessage.value = '크레딧 충전은 가입하면 할 수 있어요.'
    return
  }
  if (changed.value && !confirm('결제하고 돌아오면 편집하던 얼굴 사진이 사라져요. 계속할까요?')) return
  error.value = message.value = ''
  paying.value = product.code
  allowLeave(true) // 위에서 물어봤으므로 토스로 넘어갈 때 다시 묻지 않음
  try {
    await pay(product.code)
  } catch (e) {
    error.value = e.message
  } finally {
    allowLeave(false)
    paying.value = ''
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar">
      <div class="bar-left"><BackButton fallback="/my" /><h1 class="page-title">크레딧</h1></div>
    </header>

    <div class="scroll home">
      <p v-if="error" class="error" role="alert">{{ error }}</p>
      <p v-if="message" class="tip" role="status">{{ message }}</p>
      <p v-if="!credit && !error" class="sub">불러오는 중</p>
      <template v-if="credit">
        <section class="summary balance">
          <span>남은 크레딧</span><strong>{{ credit.balance }}</strong>
        </section>
        <dl class="facts">
          <dt>리포트 만들기</dt><dd>{{ credit.costs.REPORT }}크레딧</dd>
          <dt>챗봇 질문</dt><dd>{{ credit.costs.CHAT }}크레딧</dd>
          <dt>다른 문장 보기</dt><dd>{{ credit.costs.PURSUIT }}크레딧</dd>
        </dl>

        <template v-if="!member?.guest">
        <div class="title-row"><h2>충전</h2><span class="level strong">테스트 결제</span></div>
        <p class="sub small">토스페이먼츠 테스트 결제창이 열려요. 실제로 돈이 빠져나가지 않아요.</p>
        <ul class="cards products">
          <li v-for="product in products" :key="product.code">
            <button class="card product" :disabled="!!paying" @click="charge(product)">
              <b>{{ product.credits }}크레딧</b>
              <span class="accent">{{ paying === product.code ? '여는 중' : `${product.amount.toLocaleString()}원` }}</span>
            </button>
          </li>
        </ul>

        </template>
        <p v-else class="sub small">크레딧 충전은 가입하면 할 수 있어요. <RouterLink class="accent" to="/signup">회원가입</RouterLink></p>

        <h2 ref="ledgerTitle">사용 내역</h2>
        <CreditList :entries="ledger" />
        <button v-if="more" class="text accent" :disabled="loadingMore" @click="loadMore">더 보기</button>
      </template>
    </div>
    <TabBar />
  </main>
</template>
