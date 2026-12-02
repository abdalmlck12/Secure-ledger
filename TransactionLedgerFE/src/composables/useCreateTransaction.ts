import { useMutation, useQueryClient } from '@tanstack/vue-query'
import { createTransaction } from '@/api/transactionApi'
import type { CreateTransactionInput } from '@/schemas/transaction'
import { useAuthStore } from '@/stores/auth'
import { transactionKeys } from './useTransactionsQuery'

export function useCreateTransaction() {
  const queryClient = useQueryClient()
  const auth = useAuthStore()

  return useMutation({
    mutationFn: (variables: { input: CreateTransactionInput; idempotencyKey: string }) =>
      createTransaction(variables.input, variables.idempotencyKey),

    onSuccess: () => queryClient.invalidateQueries({ queryKey: transactionKeys.all(auth.user?.id) }),
  })
}
