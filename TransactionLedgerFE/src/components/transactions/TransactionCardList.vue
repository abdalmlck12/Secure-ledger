<script setup lang="ts">
import type { Transaction } from '@/schemas/transaction'
import { formatDateTime, formatMoney } from '@/utils/format'
import { formatIban } from '@/utils/iban'

defineProps<{ rows: readonly Transaction[] }>()
</script>

<template>
  <ul class="space-y-3">
    <li v-for="row in rows" :key="row.id" class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm">
      <div class="flex items-start justify-between gap-3">
        <p class="min-w-0 truncate font-medium text-slate-900">{{ row.description || '—' }}</p>
        <p class="shrink-0 font-semibold tabular-nums text-slate-900">{{ formatMoney(row.amount, row.currency) }}</p>
      </div>
      <p class="mt-1 text-sm text-slate-500">{{ formatDateTime(row.createdAt) }}</p>
      <p class="mt-2 break-all font-mono text-xs text-slate-600">{{ formatIban(row.counterpartyIban) }}</p>
    </li>
  </ul>
</template>
