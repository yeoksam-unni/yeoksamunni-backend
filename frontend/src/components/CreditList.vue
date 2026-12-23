<script setup>
// 크레딧 사용 내역
import { amountText, entryName } from '../credit'
import { dateTimeText } from '../format'

defineProps({ entries: Array })
</script>

<template>
  <ul class="ledger">
    <li v-for="entry in entries" :key="entry.id">
      <span><b>{{ entryName(entry) }}</b><small class="sub">{{ dateTimeText(entry.createdAt) }}</small></span>
      <span :class="['credit-amount', { accent: entry.amount > 0 }]">{{ amountText(entry.amount) }}</span>
    </li>
  </ul>
</template>
