import { MutationCache, QueryCache, QueryClient } from '@tanstack/vue-query'
import { toast } from 'vue-sonner'
import { ApiError } from '@/api/errors'

export const STALE_TIME_MS = 5 * 60 * 1000

function reportTechnicalFailure(error: unknown): void {
  if (error instanceof ApiError && (error.isServerError || error.isNetworkError)) {
    toast.error(error.message, { id: 'technical-error' })
  }
}

export const queryClient = new QueryClient({
  queryCache: new QueryCache({ onError: reportTechnicalFailure }),
  mutationCache: new MutationCache({ onError: reportTechnicalFailure }),
  defaultOptions: {
    queries: {
      staleTime: STALE_TIME_MS,
      gcTime: 30 * 60 * 1000,
      refetchOnWindowFocus: false,
      retry: (failureCount, error) => {
        if (error instanceof ApiError && error.status >= 400 && error.status < 500) return false
        return failureCount < 2
      },
    },
  },
})
