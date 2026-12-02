<script setup lang="ts">
import { computed, ref, useId, watch } from 'vue'
import { toTypedSchema } from '@vee-validate/zod'
import { useForm } from 'vee-validate'
import AppIcon from '@/components/ui/AppIcon.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseInput from '@/components/ui/BaseInput.vue'
import { validateOnBlurThenOnInput } from '@/composables/validationTriggers'
import { hasActiveFilters, type TransactionParams } from '@/schemas/query'
import {
  transactionFilterFormSchema,
  type TransactionFilterFormValues,
  type TransactionFilterValues,
} from '@/schemas/transaction'
import { currencyOptions } from '@/utils/currency'

const props = defineProps<{ applied: TransactionParams }>()
const emit = defineEmits<{ apply: [filter: TransactionFilterValues]; clear: [] }>()

const EMPTY: TransactionFilterFormValues = { from: '', to: '', currency: '', minAmount: '', maxAmount: '' }

function toFormValues(params: TransactionParams): TransactionFilterFormValues {
  return {
    from: params.from ?? '',
    to: params.to ?? '',
    currency: params.currency ?? '',
    minAmount: params.minAmount === undefined ? '' : String(params.minAmount),
    maxAmount: params.maxAmount === undefined ? '' : String(params.maxAmount),
  }
}

const { defineField, errors, handleSubmit, resetForm, values } = useForm({
  validationSchema: toTypedSchema(transactionFilterFormSchema),
  initialValues: toFormValues(props.applied),
})
const [from, fromAttrs] = defineField('from', validateOnBlurThenOnInput)
const [to, toAttrs] = defineField('to', validateOnBlurThenOnInput)
const [currency, currencyAttrs] = defineField('currency', validateOnBlurThenOnInput)
const [minAmount, minAmountAttrs] = defineField('minAmount', validateOnBlurThenOnInput)
const [maxAmount, maxAmountAttrs] = defineField('maxAmount', validateOnBlurThenOnInput)

const currencyListId = useId()
const currencies = currencyOptions()
const expanded = ref(false)

watch(
  () => JSON.stringify(toFormValues(props.applied)),
  () => resetForm({ values: toFormValues(props.applied) }),
)

const activeCount = computed(() => Object.values(toFormValues(props.applied)).filter((value) => value !== '').length)
const canClear = computed(
  () => hasActiveFilters(props.applied) || Object.values(values).some((value) => value !== undefined && value !== ''),
)

const submit = handleSubmit((filter) => emit('apply', filter))

function clear(): void {
  resetForm({ values: EMPTY })
  emit('clear')
}
</script>

<template>
  <section class="rounded-xl border border-slate-200 bg-white p-4 shadow-sm" aria-label="Filters">
    <div class="flex items-center justify-between md:hidden">
      <button type="button" class="inline-flex items-center gap-2 text-sm font-medium text-slate-700"
        :aria-expanded="expanded" @click="expanded = !expanded">
        <AppIcon name="filter" />
        Filters
        <span v-if="activeCount" class="rounded-full bg-indigo-100 px-2 py-0.5 text-xs text-indigo-700">{{ activeCount
          }}</span>
      </button>
    </div>

    <form :class="[expanded ? 'mt-4 block' : 'hidden', 'md:mt-0 md:block']" novalidate @submit.prevent="submit">
      <div class="grid gap-4 sm:grid-cols-2 lg:grid-cols-5">
        <BaseInput v-model="from" v-bind="fromAttrs" label="From" type="date" :error="errors.from" />
        <BaseInput v-model="to" v-bind="toAttrs" label="To" type="date" :error="errors.to" />
        <BaseInput v-model="currency" v-bind="currencyAttrs" label="Currency" placeholder="Any" maxlength="3"
          autocomplete="off" class="uppercase" :list="currencyListId" :error="errors.currency" />
        <BaseInput v-model="minAmount" v-bind="minAmountAttrs" label="Min amount" inputmode="decimal" placeholder="0.00"
          autocomplete="off" :error="errors.minAmount" />
        <BaseInput v-model="maxAmount" v-bind="maxAmountAttrs" label="Max amount" inputmode="decimal" placeholder="Any"
          autocomplete="off" :error="errors.maxAmount" />
      </div>
      <datalist :id="currencyListId">
        <option v-for="code in currencies" :key="code" :value="code" />
      </datalist>

      <div class="mt-4 flex items-center justify-end gap-2">
        <BaseButton v-if="canClear" variant="ghost" @click="clear">Clear</BaseButton>
        <BaseButton type="submit">Apply filters</BaseButton>
      </div>
    </form>
  </section>
</template>
