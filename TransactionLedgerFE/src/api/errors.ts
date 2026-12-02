import axios from 'axios'
import { z } from 'zod'

const errorBodySchema = z.object({
  message: z.string().nullish(),
  errors: z.array(z.object({ field: z.string(), message: z.string() })).optional(),
})

export type FieldErrors = Record<string, string>

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: FieldErrors

  constructor(status: number, message: string, fieldErrors: FieldErrors = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }

  get isNetworkError(): boolean {
    return this.status === 0
  }

  get isServerError(): boolean {
    return this.status >= 500
  }
}

const GENERIC_MESSAGES: Record<number, string> = {
  400: 'The request was not valid.',
  401: 'Authentication is required. Please sign in again.',
  404: 'We could not find what you asked for.',
  409: 'This conflicts with existing data.',
  422: 'Please check the highlighted fields.',
}

function messageFor(status: number, serverMessage: string | undefined): string {

  if (status >= 500) return 'Something went wrong on our side. Please try again in a moment.'
  if (status === 403) return 'You do not have permission to do that.'
  if (status === 429) return 'Too many requests. Please wait a moment and try again.'
  return serverMessage?.trim() || GENERIC_MESSAGES[status] || 'The request could not be completed.'
}

export function toApiError(error: unknown): ApiError {
  if (error instanceof ApiError) return error

  if (axios.isAxiosError(error)) {
    if (!error.response) {
      return new ApiError(
        0,
        error.code === 'ECONNABORTED'
          ? 'The server took too long to respond. Please try again.'
          : 'Cannot reach the server. Check your connection and try again.',
      )
    }
    const { status, data } = error.response
    const body = errorBodySchema.safeParse(data)
    const fieldErrors: FieldErrors = {}
    if (body.success) {
      for (const item of body.data.errors ?? []) {
        if (item.field && !(item.field in fieldErrors)) fieldErrors[item.field] = item.message
      }
    }
    const serverMessage = body.success ? (body.data.message ?? undefined) : undefined
    return new ApiError(status, messageFor(status, serverMessage), fieldErrors)
  }

  return new ApiError(0, 'Something unexpected happened. Please try again.')
}

export function parseResponse<T>(schema: z.ZodType<T, z.ZodTypeDef, unknown>, data: unknown): T {
  const result = schema.safeParse(data)
  if (!result.success) {
    console.error('Unexpected API response', result.error.issues)
    throw new ApiError(502, 'The server returned an unexpected response.')
  }
  return result.data
}
