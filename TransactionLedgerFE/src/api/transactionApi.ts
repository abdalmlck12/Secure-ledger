import { parseResponse } from './errors'
import { http } from './http'
import type { TransactionParams } from '@/schemas/query'
import {
  transactionPageSchema,
  transactionSchema,
  type CreateTransactionInput,
  type Transaction,
  type TransactionPage,
} from '@/schemas/transaction'

function toQueryString(params: TransactionParams): Record<string, string | number> {
  const entries: [string, string | number | undefined][] = [
    ['page', params.page - 1],
    ['size', params.size],
    ['sort', params.sort],
    ['from', params.from],
    ['to', params.to],
    ['currency', params.currency],
    ['minAmount', params.minAmount],
    ['maxAmount', params.maxAmount],
  ]
  const query: Record<string, string | number> = {}
  for (const [key, value] of entries) {
    if (value !== undefined && value !== '') query[key] = value
  }
  return query
}

export async function fetchTransactions(params: TransactionParams, signal?: AbortSignal): Promise<TransactionPage> {
  const { data } = await http.get<unknown>('/transactions', { params: toQueryString(params), signal })
  return parseResponse(transactionPageSchema, data)
}

export async function createTransaction(input: CreateTransactionInput, idempotencyKey: string): Promise<Transaction> {
  const { data } = await http.post<unknown>('/transactions', input, {
    headers: { 'Idempotency-Key': idempotencyKey },
  })
  return parseResponse(transactionSchema, data)
}
