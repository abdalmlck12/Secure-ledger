<script setup lang="ts">
import { computed } from 'vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import { PAGE_SIZES } from '@/schemas/query'

const props = defineProps<{
  page: number 
  size: number
  totalPages: number
  totalElements: number
  disabled?: boolean
}>()
const emit = defineEmits<{ 'update:page': [page: number]; 'update:size': [size: number] }>()

const firstShown = computed(() => (props.totalElements === 0 ? 0 : (props.page - 1) * props.size + 1))
const lastShown = computed(() => Math.min(props.page * props.size, props.totalElements))

const pages = computed<(number | '…')[]>(() => {
  const total = props.totalPages
  if (total <= 7) return Array.from({ length: total }, (_, index) => index + 1)

  const wanted = new Set([1, total, props.page - 1, props.page, props.page + 1])
  const sorted = [...wanted].filter((n) => n >= 1 && n <= total).sort((a, b) => a - b)
  const result: (number | '…')[] = []
  sorted.forEach((n, index) => {
    const previous = sorted[index - 1]
    if (previous !== undefined && n - previous > 1) result.push('…')
    result.push(n)
  })
  return result
})

function go(page: number): void {
  if (props.disabled || page < 1 || page > props.totalPages || page === props.page) return
  emit('update:page', page)
}

function onSize(event: Event): void {
  emit('update:size', Number((event.target as HTMLSelectElement).value))
}
</script>

<template>
  <nav class="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between" aria-label="Pagination">
    <p class="text-sm text-slate-600">
      Showing <span class="font-medium text-slate-900">{{ firstShown }}–{{ lastShown }}</span> of
      <span class="font-medium text-slate-900">{{ totalElements }}</span>
    </p>

    <div class="flex flex-wrap items-center gap-3">
      <label class="flex items-center gap-2 text-sm text-slate-600">
        Rows per page
        <select
          :value="size"
          class="rounded-lg border border-slate-300 bg-white px-2 py-1.5 text-sm text-slate-900 shadow-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
          @change="onSize"
        >
          <option v-for="option in PAGE_SIZES" :key="option" :value="option">{{ option }}</option>
        </select>
      </label>

      <div class="flex items-center gap-1">
        <button
          type="button"
          class="rounded-lg p-2 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
          aria-label="Previous page"
          :disabled="disabled || page <= 1"
          @click="go(page - 1)"
        >
          <AppIcon name="chevron-left" />
        </button>

        <template v-for="(item, index) in pages" :key="`${item}-${index}`">
          <span v-if="item === '…'" class="px-1 text-slate-400" aria-hidden="true">…</span>
          <button
            v-else
            type="button"
            :class="[
              'min-w-9 rounded-lg px-2.5 py-1.5 text-sm font-medium tabular-nums',
              item === page ? 'bg-indigo-600 text-white shadow-sm' : 'text-slate-700 hover:bg-slate-100',
            ]"
            :aria-current="item === page ? 'page' : undefined"
            :aria-label="`Page ${item}`"
            :disabled="disabled"
            @click="go(item)"
          >
            {{ item }}
          </button>
        </template>

        <button
          type="button"
          class="rounded-lg p-2 text-slate-600 hover:bg-slate-100 disabled:cursor-not-allowed disabled:opacity-40"
          aria-label="Next page"
          :disabled="disabled || page >= totalPages"
          @click="go(page + 1)"
        >
          <AppIcon name="chevron-right" />
        </button>
      </div>
    </div>
  </nav>
</template>
