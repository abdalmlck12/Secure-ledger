import axios, { type AxiosInstance } from 'axios'
import { toApiError, type ApiError } from './errors'

export interface HttpHooks {
  getToken: () => string | null
  onUnauthorized: () => void
  onForbidden: (error: ApiError) => void
}

let hooks: HttpHooks | null = null

export function configureHttp(next: HttpHooks): void {
  hooks = next
}

function createClient(): AxiosInstance {
  return axios.create({ baseURL: '/api', timeout: 15_000, headers: { Accept: 'application/json' } })
}

export const publicHttp = createClient()
publicHttp.interceptors.response.use(undefined, (error: unknown) => {
  if (axios.isCancel(error)) return Promise.reject(error)
  return Promise.reject(toApiError(error))
})

export const http = createClient()

http.interceptors.request.use((config) => {
  const token = hooks?.getToken()
  if (token) config.headers.set('Authorization', `Bearer ${token}`)
  return config
})

http.interceptors.response.use(undefined, (error: unknown) => {
  if (axios.isCancel(error)) return Promise.reject(error)  
  const apiError = toApiError(error)
  if (apiError.status === 401) hooks?.onUnauthorized()
  else if (apiError.status === 403) hooks?.onForbidden(apiError)
  return Promise.reject(apiError)
})
