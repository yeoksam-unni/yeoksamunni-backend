<script setup>
import CreditDialog from './components/CreditDialog.vue'
import JoinDialog from './components/JoinDialog.vue'
import Toast from './components/Toast.vue'
</script>

<template>
  <div :class="['app', { wide: $route.query.big }]">
    <!-- 주소의 번호만 바뀌어도 새로 그림 (/posts/1 → /posts/2) -->
    <RouterView v-slot="{ Component, route }"><component :is="Component" :key="route.path" /></RouterView>
    <JoinDialog />
    <CreditDialog />
    <Toast />
  </div>
</template>
