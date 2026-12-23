<script setup>
// 게스트가 쓸 수 없는 기능을 눌렀을 때 가입 안내. joinMessage에 문구를 넣으면 열림
import { ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { joinMessage } from '../member'

const router = useRouter()
const dialog = ref(null)

watch(joinMessage, (message) => { if (message) dialog.value.showModal() })

function join() {
  dialog.value.close()
  router.push('/signup')
}
</script>

<template>
  <dialog ref="dialog" class="join" aria-labelledby="join-title" @close="joinMessage = ''">
    <h2 id="join-title">가입하고 이어서 쓸까요?</h2>
    <p>{{ joinMessage }}</p>
    <p class="sub small">지금까지 만든 리포트와 일정은 그대로 남아요.</p>
    <button class="btn primary" @click="join">회원가입</button>
    <button class="swap" @click="dialog.close()">나중에</button>
  </dialog>
</template>
