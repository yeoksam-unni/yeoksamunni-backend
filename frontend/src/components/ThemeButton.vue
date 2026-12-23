<script setup>
import { dark, setTheme } from '../theme'
</script>

<template>
  <button type="button" class="icon" :aria-label="dark ? '라이트 모드로 바꾸기' : '다크 모드로 바꾸기'" @click="setTheme(dark ? 'light' : 'dark')">
    <svg v-if="dark" viewBox="0 0 24 24"><path d="M12 16a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7M17 17l1.4 1.4M18.4 5.6 17 7M7 17l-1.4 1.4" /></svg>
    <svg v-else viewBox="0 0 24 24"><path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z" /></svg>
  </button>
</template>
