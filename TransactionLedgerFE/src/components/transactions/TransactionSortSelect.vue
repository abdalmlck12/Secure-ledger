<script setup lang="ts">
import type { SortValue } from '@/schemas/query'

const model = defineModel<SortValue>({ required: true })

const OPTIONS: { value: SortValue; label: string }[] = [
  { value: 'createdAt,desc', label: 'Newest first' },
  { value: 'createdAt,asc', label: 'Oldest first' },
  { value: 'amount,desc', label: 'Highest amount' },
  { value: 'amount,asc', label: 'Lowest amount' },
]
</script>

<template>
  <label class="flex items-center gap-2 text-sm text-slate-600">
    <span class="shrink-0">Sort by</span>
    <select
      v-model="model"
      class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
    >
      <option v-for="option in OPTIONS" :key="option.value" :value="option.value">{{ option.label }}</option>
    </select>
  </label>
</template>
