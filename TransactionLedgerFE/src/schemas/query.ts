import { z } from 'zod'
import { MAX_AMOUNT } from './transaction'


export const PAGE_SIZES = [10, 20, 50] as const
export const SORT_VALUES = ['createdAt,desc', 'createdAt,asc', 'amount,desc', 'amount,asc'] as const
export type SortValue = (typeof SORT_VALUES)[number]
export type SortField = 'createdAt' | 'amount'

export const DEFAULTS = { page: 1, size: 20, sort: 'createdAt,desc' as SortValue }

const optionalDate = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/)
  .refine((value) => !Number.isNaN(Date.parse(value)))
  .optional()
  .catch(undefined)

const optionalCurrency = z
  .string()
  .regex(/^[A-Za-z]{3}$/)
  .transform((value) => value.toUpperCase())
  .optional()
  .catch(undefined)

const optionalAmount = z.preprocess(
  (value) => (value === '' ? undefined : value),
  z.coerce.number().min(0).max(MAX_AMOUNT).optional().catch(undefined),
)

const querySchema = z.object({
  page: z.coerce.number().int().min(1).max(100_000).catch(DEFAULTS.page),
  size: z.coerce
    .number()
    .refine((value) => (PAGE_SIZES as readonly number[]).includes(value))
    .catch(DEFAULTS.size),
  sort: z.enum(SORT_VALUES).catch(DEFAULTS.sort),
  from: optionalDate,
  to: optionalDate,
  currency: optionalCurrency,
  minAmount: optionalAmount,
  maxAmount: optionalAmount,
})

export type TransactionParams = z.output<typeof querySchema>

type RawQuery = Record<string, string | null | (string | null)[] | undefined>

function first(value: string | null | (string | null)[] | undefined): string | undefined {
  const single = Array.isArray(value) ? value[0] : value
  return single ?? undefined
}

export function parseTransactionQuery(query: RawQuery): TransactionParams {
  const parsed = querySchema.parse({
    page: first(query.page),
    size: first(query.size),
    sort: first(query.sort),
    from: first(query.from),
    to: first(query.to),
    currency: first(query.currency),
    minAmount: first(query.minAmount),
    maxAmount: first(query.maxAmount),
  })
  if (parsed.from && parsed.to && parsed.from > parsed.to) parsed.to = undefined
  if (parsed.minAmount !== undefined && parsed.maxAmount !== undefined && parsed.minAmount > parsed.maxAmount) {
    parsed.maxAmount = undefined
  }
  return parsed
}

export function serializeTransactionQuery(params: TransactionParams): Record<string, string> {
  const query: Record<string, string> = {}
  if (params.page !== DEFAULTS.page) query.page = String(params.page)
  if (params.size !== DEFAULTS.size) query.size = String(params.size)
  if (params.sort !== DEFAULTS.sort) query.sort = params.sort
  if (params.from) query.from = params.from
  if (params.to) query.to = params.to
  if (params.currency) query.currency = params.currency
  if (params.minAmount !== undefined) query.minAmount = String(params.minAmount)
  if (params.maxAmount !== undefined) query.maxAmount = String(params.maxAmount)
  return query
}

export function hasActiveFilters(params: TransactionParams): boolean {
  return Boolean(
    params.from || params.to || params.currency || params.minAmount !== undefined || params.maxAmount !== undefined,
  )
}

export function splitSort(sort: SortValue): { field: SortField; direction: 'asc' | 'desc' } {
  const [field, direction] = sort.split(',') as [SortField, 'asc' | 'desc']
  return { field, direction }
}
