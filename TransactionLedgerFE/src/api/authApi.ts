import { parseResponse } from './errors'
import { publicHttp } from './http'
import { loginResponseSchema, type LoginPayload, type LoginResponse } from '@/schemas/auth'

export async function login(credentials: LoginPayload): Promise<LoginResponse> {
  const { data } = await publicHttp.post<unknown>('/auth/login', credentials)
  return parseResponse(loginResponseSchema, data)
}
