import { watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { toast } from 'vue-sonner'
import { useAuthStore } from '@/stores/auth'


export function useSessionGuard(): void {
  const auth = useAuthStore()
  const route = useRoute()
  const router = useRouter()

  watch(
    () => auth.isAuthenticated,
    (authenticated) => {
      if (authenticated) return

      const expired = auth.endedBecause === 'expired'
      if (expired) toast.error('Your session has expired. Please sign in again.', { id: 'session-expired' })

      if (route.meta.requiresAuth) {
        void router.replace({
          name: 'login',
          query: expired ? { redirect: route.fullPath } : undefined,
        })
      }
    },
  )
}
