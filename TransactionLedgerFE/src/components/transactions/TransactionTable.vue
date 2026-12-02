<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import { splitSort, type SortField, type SortValue } from '@/schemas/query'
import type { Transaction } from '@/schemas/transaction'
import { formatAmount, formatDateTime } from '@/utils/format'
import { formatIban } from '@/utils/iban'

const props = defineProps<{ rows: readonly Transaction[]; sort: SortValue }>()
const emit = defineEmits<{ sortBy: [field: SortField] }>()

const active = computed(() => splitSort(props.sort))

function ariaSort(field: SortField): 'ascending' | 'descending' | 'none' {
  if (active.value.field !== field) return 'none'
  return active.value.direction === 'asc' ? 'ascending' : 'descending'
}

function iconFor(field: SortField): 'chevron-up' | 'chevron-down' {
  return active.value.field === field && active.value.direction === 'asc' ? 'chevron-up' : 'chevron-down'
}
</script>

<template>
  <div class="overflow-hidden rounded-xl border border-slate-200 bg-white shadow-sm">
    <table class="min-w-full divide-y divide-slate-200 text-sm">
      <caption class="sr-only">Your transactions</caption>
      <thead class="bg-slate-50 text-left text-xs font-semibold uppercase tracking-wide text-slate-500">
        <tr>
          <th scope="col" class="px-4 py-3" :aria-sort="ariaSort('createdAt')">
            <button
              type="button"
              class="inline-flex items-center gap-1 uppercase hover:text-slate-900"
              @click="emit('sortBy', 'createdAt')"
            >
              Date
              <AppIcon :name="iconFor('createdAt')" :class="active.field === 'createdAt' ? 'text-indigo-600' : 'opacity-40'" />
            </button>
          </th>
          <th scope="col" class="px-4 py-3 text-right" :aria-sort="ariaSort('amount')">
            <button
              type="button"
              class="inline-flex items-center gap-1 uppercase hover:text-slate-900"
              @click="emit('sortBy', 'amount')"
            >
              Amount
              <AppIcon :name="iconFor('amount')" :class="active.field === 'amount' ? 'text-indigo-600' : 'opacity-40'" />
            </button>
          </th>
          <th scope="col" class="px-4 py-3">Currency</th>
          <th scope="col" class="px-4 py-3">Description</th>
          <th scope="col" class="px-4 py-3">Counterparty IBAN</th>
        </tr>
      </thead>
      <tbody class="divide-y divide-slate-100">
        <tr v-for="row in rows" :key="row.id" class="hover:bg-slate-50/70">
          <td class="whitespace-nowrap px-4 py-3 text-slate-600">{{ formatDateTime(row.createdAt) }}</td>
          <td class="whitespace-nowrap px-4 py-3 text-right font-medium tabular-nums text-slate-900">
            {{ formatAmount(row.amount) }}
          </td>
          <td class="px-4 py-3">
            <span class="rounded-md bg-slate-100 px-2 py-0.5 text-xs font-medium text-slate-700">{{ row.currency }}</span>
          </td>
          <td class="max-w-xs truncate px-4 py-3 text-slate-700" :title="row.description ?? undefined">
            {{ row.description || '—' }}
          </td>
          <td class="whitespace-nowrap px-4 py-3 font-mono text-xs text-slate-600">{{ formatIban(row.counterpartyIban) }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
