import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { parseTransactionQuery, serializeTransactionQuery, type TransactionParams } from '@/schemas/query'

export function useTransactionParams() {
  const route = useRoute()
  const router = useRouter()

  const params = computed<TransactionParams>(() => parseTransactionQuery(route.query))

  function update(patch: Partial<TransactionParams>, options: { resetPage?: boolean } = {}) {
    const next: TransactionParams = { ...params.value, ...patch }
    if (options.resetPage) next.page = 1
    return router.push({ name: 'home', query: serializeTransactionQuery(next) })
  }

  return { params, update }
}
