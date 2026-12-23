<script setup>
// 크레딧이 부족할 때 충전 안내. shortMessage에 문구를 넣으면 열림
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { shortMessage } from '../credit'

const router = useRouter()
const dialog = ref(null)

watch(shortMessage, (message) => { if (message) dialog.value.showModal() })

function charge() {
  dialog.value.close()
  router.push('/credits')
}
</script>

<template>
  <dialog ref="dialog" class="join" aria-labelledby="credit-title" @close="shortMessage = ''">
    <h2 id="credit-title">크레딧을 충전할까요?</h2>
    <p>{{ shortMessage }}</p>
    <button class="btn primary" @click="charge">충전하러 가기</button>
    <button class="swap" @click="dialog.close()">나중에</button>
  </dialog>
</template>
