<script setup>
import { current, hideToast } from '../toast'
</script>

<template>
  <div class="toast-area" :role="current?.type === 'error' ? 'alert' : 'status'" aria-live="polite">
    <Transition name="toast">
      <div v-if="current" :key="current.text" :class="['toast', current.type]">
        <i aria-hidden="true" />
        <p>{{ current.text }}</p>
        <button v-if="current.type !== 'loading'" type="button" aria-label="알림 닫기" @click="hideToast">
          <svg viewBox="0 0 24 24"><path d="m7 7 10 10M17 7 7 17" /></svg>
        </button>
      </div>
    </Transition>
  </div>
</template>
