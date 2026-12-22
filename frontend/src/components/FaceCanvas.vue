<script setup>
import { onMounted, ref, watch } from 'vue'
import { drawPhoto } from '../face/draw'

const props = defineProps({ image: Object, crop: Object, label: String })
const canvas = ref(null)

function draw() {
  if (props.image) drawPhoto(canvas.value, props.image, props.crop)
}
onMounted(draw)
watch(() => [props.image, props.crop], draw)
</script>

<template>
  <canvas ref="canvas" width="720" height="720" role="img" :aria-label="label" />
</template>
