<script setup>
import CreditDialog from './components/CreditDialog.vue'
import JoinDialog from './components/JoinDialog.vue'
</script>

<template>
  <div class="app">
    <RouterView />
    <JoinDialog />
    <CreditDialog />
  </div>
</template>
