<script setup lang="ts">
import { ApiError } from '@/api/errors'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseInput from '@/components/ui/BaseInput.vue'
import ErrorAlert from '@/components/ui/ErrorAlert.vue'
import { useCreateTransaction } from '@/composables/useCreateTransaction'
import { useIdempotencyKey } from '@/composables/useIdempotencyKey'
import { validateOnBlurThenOnInput } from '@/composables/validationTriggers'
import { createTransactionFormSchema, MAX_DESCRIPTION } from '@/schemas/transaction'
import { currencyOptions } from '@/utils/currency'
import { formatIban } from '@/utils/iban'
import { toTypedSchema } from '@vee-validate/zod'
import { useForm } from 'vee-validate'
import { nextTick, ref, useId } from 'vue'
import { toast } from 'vue-sonner'

const emit = defineEmits<{ created: []; cancel: [] }>()

const { defineField, errors, handleSubmit, isSubmitting, setErrors } = useForm({
  validationSchema: toTypedSchema(createTransactionFormSchema),
  initialValues: { amount: '', currency: 'EUR', description: '', counterpartyIban: '' },
})
const [amount, amountAttrs] = defineField('amount', validateOnBlurThenOnInput)
const [currency, currencyAttrs] = defineField('currency', validateOnBlurThenOnInput)
const [description, descriptionAttrs] = defineField('description', validateOnBlurThenOnInput)
const [iban, ibanAttrs] = defineField('counterpartyIban', validateOnBlurThenOnInput)

const { mutateAsync } = useCreateTransaction()
const idempotency = useIdempotencyKey()
const formError = ref<string | null>(null)
const currencyListId = useId()
const currencies = currencyOptions()

const submit = handleSubmit(
  async (input) => {
    formError.value = null
    try {
      await mutateAsync({ input, idempotencyKey: idempotency.keyFor(input) })
      toast.success('Transaction recorded')
      emit('created')
    } catch (error) {
      const apiError = error instanceof ApiError ? error : new ApiError(0, 'Something unexpected happened. Please try again.')
      setErrors(apiError.fieldErrors as Partial<Record<'amount' | 'currency' | 'description' | 'counterpartyIban', string>>)
      formError.value = apiError.message
    }
  },
  async () => {
    await nextTick()
    document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
  },
)

function formatIbanField(): void {
  const current = iban.value?.trim()
  if (current) iban.value = formatIban(current)
}
</script>

<template>
  <form class="space-y-4" novalidate @submit.prevent="submit">
    <ErrorAlert v-if="formError" :message="formError" />

    <div class="grid grid-cols-3 gap-4">
      <div class="col-span-2">
        <BaseInput
          v-model="amount"
          v-bind="amountAttrs"
          label="Amount"
          inputmode="decimal"
          placeholder="0.00"
          autocomplete="off"
          data-autofocus
          :error="errors.amount"
        />
      </div>
      <BaseInput
        v-model="currency"
        v-bind="currencyAttrs"
        label="Currency"
        maxlength="3"
        autocomplete="off"
        class="uppercase"
        :list="currencyListId"
        :error="errors.currency"
      />
    </div>
    <datalist :id="currencyListId">
      <option v-for="code in currencies" :key="code" :value="code" />
    </datalist>

    <BaseInput
      v-model="description"
      v-bind="descriptionAttrs"
      label="Description"
      autocomplete="off"
      placeholder="What is this payment for?"
      :hint="`${description?.length ?? 0}/${MAX_DESCRIPTION}`"
      :error="errors.description"
    />

    <BaseInput
      v-model="iban"
      v-bind="ibanAttrs"
      label="Counterparty IBAN"
      autocomplete="off"
      spellcheck="false"
      placeholder="GB82 WEST 1234 5698 7654 32"
      class="font-mono"
      :error="errors.counterpartyIban"
      @blur="formatIbanField"
    />

    <div class="flex justify-end gap-2 pt-2">
      <BaseButton variant="secondary" :disabled="isSubmitting" @click="emit('cancel')">Cancel</BaseButton>
      <BaseButton type="submit" :loading="isSubmitting">Record transaction</BaseButton>
    </div>
  </form>
</template>
