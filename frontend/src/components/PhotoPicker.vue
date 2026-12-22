<script setup>
// 사진 올리기 + 카메라 촬영. 고른 사진을 photo 이벤트로 보냄 (HTMLImageElement)
import { onBeforeUnmount, ref } from 'vue'
import { loadImage } from '../design'

const emit = defineEmits(['photo', 'error'])
const fileInput = ref(null)
const cameraInput = ref(null)
const dialog = ref(null)
const video = ref(null)
let stream = null

async function onFile(event) {
  const file = event.target.files[0]
  event.target.value = '' // 같은 사진을 다시 골라도 동작하게
  if (!file) return
  try {
    emit('photo', await loadImage(URL.createObjectURL(file)))
  } catch (e) {
    emit('error', e.message)
  }
}

async function openCamera() {
  // 화면 안 카메라는 https나 localhost에서만 됨. 아니면 폰의 기본 카메라 앱을 엶
  if (!navigator.mediaDevices?.getUserMedia) return cameraInput.value.click()
  try {
    stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user', width: { ideal: 1280 }, height: { ideal: 1280 } } })
  } catch {
    return emit('error', '카메라를 열지 못했어요. 브라우저의 카메라 권한을 확인해주세요.')
  }
  dialog.value.showModal()
  video.value.srcObject = stream
}

async function shoot() {
  const canvas = document.createElement('canvas')
  canvas.width = video.value.videoWidth
  canvas.height = video.value.videoHeight
  if (!canvas.width) return // 아직 화면이 안 나온 상태
  canvas.getContext('2d').drawImage(video.value, 0, 0)
  dialog.value.close()
  emit('photo', await loadImage(canvas.toDataURL('image/jpeg', 0.95)))
}

function stopCamera() {
  stream?.getTracks().forEach((track) => track.stop())
  stream = null
}
onBeforeUnmount(stopCamera)
</script>

<template>
  <div class="picker" @click.stop>
    <button type="button" @click="fileInput.click()">사진 올리기</button>
    <button type="button" @click="openCamera">촬영</button>
    <input ref="fileInput" type="file" accept="image/*" aria-label="사진 선택" hidden @change="onFile" />
    <input ref="cameraInput" type="file" accept="image/*" capture="user" aria-label="카메라" hidden @change="onFile" />

    <dialog ref="dialog" class="camera" aria-label="카메라" @close="stopCamera">
      <video ref="video" autoplay playsinline muted />
      <div class="oval" />
      <p>얼굴을 타원에 맞추고 정면을 봐주세요</p>
      <div class="camera-bar">
        <button type="button" class="text" @click="dialog.close()">취소</button>
        <button type="button" class="shutter" aria-label="찍기" @click="shoot" />
        <span />
      </div>
    </dialog>
  </div>
</template>
