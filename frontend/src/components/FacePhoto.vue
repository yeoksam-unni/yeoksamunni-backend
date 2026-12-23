<script setup>
// 얼굴 사진. 어디서나 3:4. zoom(useZoom)을 넘기면 확대·이동한 상태로 보임. slot은 사진 위에 겹치는 것
import { onMounted, ref, watch } from 'vue'
import { drawPhoto } from '../face/draw'

const props = defineProps({ image: Object, crop: Object, label: String, zoom: Object })
const canvas = ref(null)

function draw() {
  if (props.image) drawPhoto(canvas.value, props.image, props.crop)
}
onMounted(draw)
watch(() => [props.image, props.crop], draw)
</script>

<template>
  <div class="photo">
    <div class="photo-layer" :style="zoom?.style.value">
      <canvas ref="canvas" width="1080" height="1440" role="img" :aria-label="label" />
      <slot />
    </div>
  </div>
</template>
