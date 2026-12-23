<script setup>
import { onMounted, ref, shallowRef } from 'vue'
import { readFortune } from '../api'
import BackButton from '../components/BackButton.vue'
import FacePhoto from '../components/FacePhoto.vue'
import LoadingFace from '../components/LoadingFace.vue'
import PhotoPicker from '../components/PhotoPicker.vue'
import TabBar from '../components/TabBar.vue'
import { face as designFace, image as designImage } from '../design'
import { detectFace } from '../face/detect'

const photo = shallowRef(null)
const face = shallowRef(null)
const result = ref(null)
const busy = ref(false)
const error = ref('')

// 얼굴 디자인에서 쓰던 사진이 있으면 그대로 씀
onMounted(() => {
  if (!designFace.value) return
  photo.value = designImage.value
  face.value = designFace.value
})

function onPhoto(img) {
  photo.value = img
  face.value = null
  result.value = null
  error.value = ''
}

async function read() {
  error.value = ''
  busy.value = true
  const target = photo.value
  try {
    const found = face.value ?? await detectFace(target)
    const fortune = await readFortune({ image: found.photo, landmarks: found.landmarks })
    if (target === photo.value) result.value = fortune // 그사이 사진을 바꿨으면 버림
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <main class="screen">
    <header class="bar"><div class="bar-left"><BackButton /><h1 class="page-title">관상 AI</h1></div></header>

    <div class="scroll fortune">
      <div class="fortune-photo">
        <FacePhoto v-if="photo" :image="photo" :crop="face?.crop" label="관상을 볼 얼굴" />
        <p v-else class="sub">정면 사진을 올리거나 찍어주세요</p>
        <PhotoPicker @photo="onPhoto" @error="error = $event" />
      </div>
      <p v-if="error" class="error" role="alert">{{ error }}</p>

      <LoadingFace v-if="busy" label="얼굴을 보고 있어요" />
      <button v-if="!result" class="btn primary" :disabled="!photo || busy" @click="read">관상 보기</button>
      <section v-else aria-live="polite">
        <p class="accent small">{{ result.faceShape }}</p>
        <h1>{{ result.title }}</h1>
        <p>{{ result.summary }}</p>
        <dl class="facts">
          <template v-for="r in result.readings" :key="r.part"><dt>{{ r.part }}</dt><dd>{{ r.text }}</dd></template>
        </dl>
        <section v-if="result.lookalike" class="lookalike">
          <p class="accent small">닮은 연예인</p>
          <h2>{{ result.lookalike.celebs[0].name }} 닮은 {{ result.lookalike.faceType ?? '얼굴' }}</h2>
          <p v-if="result.lookalike.typeText">{{ result.lookalike.typeText }}</p>
          <ol class="celebs">
            <li v-for="c in result.lookalike.celebs" :key="c.name">
              <span>{{ c.name }}<small v-if="c.type" class="sub"> · {{ c.type }}</small></span>
              <span class="score">{{ c.score }}%</span>
            </li>
          </ol>
        </section>
        <p class="notice sub">{{ result.notice }}</p>
      </section>
      <p v-if="!result" class="sub small">재미로 보는 기능이에요. 사진은 얼굴형을 볼 때만 쓰고 저장하지 않아요.</p>
    </div>
    <TabBar />
  </main>
</template>
