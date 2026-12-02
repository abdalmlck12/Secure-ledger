import { z } from 'zod'
import { isSupportedCurrency } from '@/utils/currency'
import { isValidIban, normalizeIban } from '@/utils/iban'

export const MAX_AMOUNT = 1_000_000_000
export const MAX_DESCRIPTION = 140


export const transactionSchema = z.object({
  id: z.string().uuid(),
  amount: z.number(),
  currency: z.string(),
  description: z.string().nullish(),
  counterpartyIban: z.string(),
  createdAt: z.string().datetime({ offset: true }),
})
export type Transaction = z.infer<typeof transactionSchema>

export const transactionPageSchema = z.object({
  content: z.array(transactionSchema),
  page: z.number().int().nonnegative(),
  size: z.number().int().positive(),
  totalElements: z.number().int().nonnegative(),
  totalPages: z.number().int().nonnegative(),
})
export type TransactionPage = z.infer<typeof transactionPageSchema>


const amountField = z
  .string()
  .trim()
  .min(1, 'Amount is required')
  .regex(/^\d+(?:[.,]\d{1,2})?$/, 'Use a positive number with at most 2 decimals')
  .transform((value) => Number(value.replace(',', '.')))
  .pipe(
    z
      .number()
      .positive('Amount must be greater than 0')
      .max(MAX_AMOUNT, 'Amount is too large'),
  )

const currencyField = z
  .string()
  .trim()
  .toUpperCase()
  .regex(/^[A-Z]{3}$/, 'Use a 3-letter currency code, for example EUR')
  .refine(isSupportedCurrency, 'Unknown currency code')

const descriptionField = z
  .string()
  .trim()
  .min(1, 'Description is required')
  .max(MAX_DESCRIPTION, `Use at most ${MAX_DESCRIPTION} characters`)

const ibanField = z
  .string()
  .trim()
  .min(1, 'IBAN is required')
  .refine(isValidIban, 'This IBAN is not valid. Check the number and try again')
  .transform(normalizeIban) 

export const createTransactionFormSchema = z.object({
  amount: amountField,
  currency: currencyField,
  description: descriptionField,
  counterpartyIban: ibanField,
})
export type CreateTransactionFormValues = z.input<typeof createTransactionFormSchema>
export type CreateTransactionInput = z.output<typeof createTransactionFormSchema>


const optionalFilterString = z.string().optional().transform((value) => value ?? '')

const dateFilter = optionalFilterString
  .pipe(
    z
      .string()
      .trim()
      .regex(/^(\d{4}-\d{2}-\d{2})?$/, 'Use a valid date')
      .refine((value) => value === '' || !Number.isNaN(Date.parse(value)), 'Use a valid date'),
  )
  .transform((value) => value || undefined)

const currencyFilter = optionalFilterString
  .pipe(z.string().trim().toUpperCase().regex(/^([A-Z]{3})?$/, 'Use a 3-letter currency code'))
  .transform((value) => value || undefined)

const amountFilter = optionalFilterString
  .pipe(
    z
      .string()
      .trim()
      .regex(/^(\d+(?:[.,]\d{1,2})?)?$/, 'Enter a valid amount')
      .transform((value) => (value === '' ? undefined : Number(value.replace(',', '.')))),
  )
  .pipe(z.number().min(0).max(MAX_AMOUNT, 'Amount is too large').optional())

export const transactionFilterFormSchema = z
  .object({
    from: dateFilter,
    to: dateFilter,
    currency: currencyFilter,
    minAmount: amountFilter,
    maxAmount: amountFilter,
  })
  .superRefine((value, ctx) => {
    if (value.from && value.to && value.from > value.to) {
      ctx.addIssue({ code: 'custom', path: ['to'], message: '"To" must not be before "From"' })
    }
    if (value.minAmount !== undefined && value.maxAmount !== undefined && value.minAmount > value.maxAmount) {
      ctx.addIssue({ code: 'custom', path: ['maxAmount'], message: 'Maximum must not be below minimum' })
    }
  })
export type TransactionFilterFormValues = z.input<typeof transactionFilterFormSchema>
export type TransactionFilterValues = z.output<typeof transactionFilterFormSchema>
