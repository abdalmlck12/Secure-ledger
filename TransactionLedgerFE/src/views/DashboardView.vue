<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import AppIcon from '@/components/ui/AppIcon.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import ErrorAlert from '@/components/ui/ErrorAlert.vue'
import CreateTransactionModal from '@/components/transactions/CreateTransactionModal.vue'
import TransactionCardList from '@/components/transactions/TransactionCardList.vue'
import TransactionFilters from '@/components/transactions/TransactionFilters.vue'
import TransactionPagination from '@/components/transactions/TransactionPagination.vue'
import TransactionSortSelect from '@/components/transactions/TransactionSortSelect.vue'
import TransactionTable from '@/components/transactions/TransactionTable.vue'
import { useTransactionParams } from '@/composables/useTransactionParams'
import { useTransactionsQuery } from '@/composables/useTransactionsQuery'
import { DEFAULTS, hasActiveFilters, splitSort, type SortField, type SortValue } from '@/schemas/query'
import type { TransactionFilterValues } from '@/schemas/transaction'

const { params, update } = useTransactionParams()
const { data, isPending, isError, error, isFetching, isPlaceholderData, refetch } = useTransactionsQuery(params)

const showCreate = ref(false)

const rows = computed(() => data.value?.content ?? [])
const filtersActive = computed(() => hasActiveFilters(params.value))

watch(data, (page) => {
  if (page && page.totalPages > 0 && params.value.page > page.totalPages) {
    void update({ page: page.totalPages })
  }
})

function applyFilters(filter: TransactionFilterValues): void {
  void update(
    { from: filter.from, to: filter.to, currency: filter.currency, minAmount: filter.minAmount, maxAmount: filter.maxAmount },
    { resetPage: true },
  )
}

function clearFilters(): void {
  void update(
    { from: undefined, to: undefined, currency: undefined, minAmount: undefined, maxAmount: undefined },
    { resetPage: true },
  )
}

function sortBy(field: SortField): void {
  const current = splitSort(params.value.sort)
  const direction = current.field === field && current.direction === 'desc' ? 'asc' : 'desc'
  void update({ sort: `${field},${direction}` as SortValue }, { resetPage: true })
}

function onCreated(): void {
  showCreate.value = false
  void update({ page: 1, sort: DEFAULTS.sort })
}
</script>

<template>
  <main class="mx-auto w-full max-w-6xl px-4 py-8 sm:px-6 lg:px-8">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-2xl font-semibold tracking-tight text-slate-900">Transactions</h1>
        <p class="mt-1 text-sm text-slate-600">Every payment you have recorded, with your own filters and sorting.</p>
      </div>
      <div class="flex items-center gap-2">
        <BaseButton variant="secondary" :loading="isFetching && !isPending" @click="refetch()">
          <AppIcon name="refresh" />
          Refresh
        </BaseButton>
        <BaseButton @click="showCreate = true">
          <AppIcon name="plus" />
          New transaction
        </BaseButton>
      </div>
    </div>

    <TransactionFilters class="mt-6" :applied="params" @apply="applyFilters" @clear="clearFilters" />

    <section class="mt-6" aria-live="polite">
      <div v-if="isPending" class="space-y-3" aria-busy="true">
        <div v-for="n in 6" :key="n" class="h-14 animate-pulse rounded-xl bg-slate-200/70" />
        <span class="sr-only">Loading transactions</span>
      </div>

      <ErrorAlert v-else-if="isError && !data" title="Transactions could not be loaded" :message="error?.message ?? 'Please try again.'">
        <BaseButton size="sm" variant="secondary" @click="refetch()">Try again</BaseButton>
      </ErrorAlert>

      <div
        v-else-if="rows.length === 0"
        class="rounded-xl border border-dashed border-slate-300 bg-white px-6 py-14 text-center"
      >
        <AppIcon name="inbox" class="mx-auto size-8 text-slate-400" />
        <h2 class="mt-4 text-base font-semibold text-slate-900">
          {{ filtersActive ? 'No transactions match your filters' : 'No transactions yet' }}
        </h2>
        <p class="mt-1 text-sm text-slate-600">
          {{ filtersActive ? 'Try widening the date range or amounts.' : 'Record your first transaction to see it here.' }}
        </p>
        <div class="mt-5">
          <BaseButton v-if="filtersActive" variant="secondary" @click="clearFilters">Clear filters</BaseButton>
          <BaseButton v-else @click="showCreate = true">
            <AppIcon name="plus" />
            New transaction
          </BaseButton>
        </div>
      </div>

      <div v-else :class="['space-y-4 transition-opacity', isPlaceholderData ? 'opacity-60' : '']">
        <ErrorAlert v-if="isError" message="Showing the last data we have. Refreshing failed.">
          <BaseButton size="sm" variant="secondary" @click="refetch()">Try again</BaseButton>
        </ErrorAlert>

        <div class="md:hidden">
          <TransactionSortSelect :model-value="params.sort" @update:model-value="(sort) => update({ sort }, { resetPage: true })" />
        </div>

        <div class="hidden md:block">
          <TransactionTable :rows="rows" :sort="params.sort" @sort-by="sortBy" />
        </div>
        <div class="md:hidden">
          <TransactionCardList :rows="rows" />
        </div>

        <TransactionPagination
          v-if="data"
          :page="params.page"
          :size="params.size"
          :total-pages="data.totalPages"
          :total-elements="data.totalElements"
          :disabled="isPlaceholderData"
          @update:page="(page) => update({ page })"
          @update:size="(size) => update({ size }, { resetPage: true })"
        />
      </div>
    </section>

    <CreateTransactionModal v-if="showCreate" @close="showCreate = false" @created="onCreated" />
  </main>
</template>
