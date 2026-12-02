import { computed, ref } from 'vue'
import { defineStore } from 'pinia'
import * as authApi from '@/api/authApi'
import { ApiError } from '@/api/errors'
import { queryClient } from '@/lib/queryClient'
import type { LoginPayload } from '@/schemas/auth'
import { readClaims } from '@/utils/jwt'

export type SessionEnd = 'logout' | 'expired'

export interface SessionUser {
  id: string
  email: string
}

export const useAuthStore = defineStore('auth', () => {
  let token: string | null = null
  let expiryTimer: ReturnType<typeof setTimeout> | undefined

  const user = ref<SessionUser | null>(null)
  const endedBecause = ref<SessionEnd | null>(null)
  const isAuthenticated = computed(() => user.value !== null)

  function getToken(): string | null {
    return token
  }

  async function login(credentials: LoginPayload): Promise<void> {
    const response = await authApi.login(credentials)
    const claims = readClaims(response.accessToken)
    if (!claims) throw new ApiError(502, 'The server returned an unexpected response.')

    queryClient.clear() 
    token = response.accessToken
    user.value = { id: claims.sub, email: claims.email }
    endedBecause.value = null

    clearTimeout(expiryTimer)
    expiryTimer = setTimeout(() => endSession('expired'), response.expiresInSeconds * 1000)
  }

  function endSession(reason: SessionEnd): void {
    clearTimeout(expiryTimer)
    token = null
    user.value = null
    endedBecause.value = reason
    queryClient.clear()
  }

  return { user, endedBecause, isAuthenticated, getToken, login, endSession }
})
