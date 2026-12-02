import { computed, type Ref } from 'vue'
import { keepPreviousData, useQuery } from '@tanstack/vue-query'
import { fetchTransactions } from '@/api/transactionApi'
import type { TransactionParams } from '@/schemas/query'
import { useAuthStore } from '@/stores/auth'

export const transactionKeys = {
  all: (userId: string | undefined) => ['transactions', userId] as const,
  list: (userId: string | undefined, params: TransactionParams) => ['transactions', userId, 'list', params] as const,
}

export function useTransactionsQuery(params: Ref<TransactionParams>) {
  const auth = useAuthStore()

  return useQuery({
    queryKey: computed(() => transactionKeys.list(auth.user?.id, params.value)),
    queryFn: ({ queryKey, signal }) => fetchTransactions(queryKey[3], signal),
    placeholderData: keepPreviousData,
    enabled: computed(() => auth.isAuthenticated),
  })
}
