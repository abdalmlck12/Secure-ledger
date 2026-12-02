import { describe, expect, it } from 'vitest'
import { createTransactionFormSchema, transactionFilterFormSchema, transactionPageSchema } from '../transaction'

const valid = {
  amount: '250.00',
  currency: 'EUR',
  description: 'Invoice 114',
  counterpartyIban: 'GB82WEST12345698765432',
}

function firstErrors(result: { success: boolean; error?: { issues: { path: PropertyKey[]; message: string }[] } }) {
  const errors: Record<string, string> = {}
  for (const issue of result.error?.issues ?? []) {
    const field = String(issue.path[0] ?? '')
    if (!(field in errors)) errors[field] = issue.message
  }
  return errors
}

describe('createTransactionFormSchema', () => {
  it('turns form text into the exact payload the API expects', () => {
    const result = createTransactionFormSchema.safeParse({
      amount: ' 250,50 ', 
      currency: 'eur',
      description: '  Invoice 114  ',
      counterpartyIban: 'gb82 west 1234 5698 7654 32',
    })

    expect(result.success).toBe(true)
    expect(result.data).toEqual({
      amount: 250.5,
      currency: 'EUR',
      description: 'Invoice 114',
      counterpartyIban: 'GB82WEST12345698765432', 
    })
  })

  it.each(['0.01', '999999999.99', '1000000000'])('accepts the amount %s', (amount) => {
    expect(createTransactionFormSchema.safeParse({ ...valid, amount }).success).toBe(true)
  })

  it.each(['', '0', '-5', '10.123', 'abc', '1000000000.01', '1e3'])('rejects the amount %j', (amount) => {
    const result = createTransactionFormSchema.safeParse({ ...valid, amount })
    expect(result.success).toBe(false)
    expect(Object.keys(firstErrors(result))).toEqual(['amount'])
  })

  it.each(['', 'EU', 'EURO', 'XYZ', 'E1R'])('rejects the currency %j', (currency) => {
    const result = createTransactionFormSchema.safeParse({ ...valid, currency })
    expect(result.success).toBe(false)
    expect(Object.keys(firstErrors(result))).toEqual(['currency'])
  })

  it('limits the description to 140 characters and requires it', () => {
    expect(createTransactionFormSchema.safeParse({ ...valid, description: 'x'.repeat(140) }).success).toBe(true)
    expect(createTransactionFormSchema.safeParse({ ...valid, description: 'x'.repeat(141) }).success).toBe(false)
    expect(createTransactionFormSchema.safeParse({ ...valid, description: '   ' }).success).toBe(false)
  })

  it('rejects an IBAN with a bad checksum', () => {
    const result = createTransactionFormSchema.safeParse({ ...valid, counterpartyIban: 'GB82WEST12345698765433' })
    expect(firstErrors(result).counterpartyIban).toMatch(/not valid/i)
  })

  it('reports every invalid field at once', () => {
    const result = createTransactionFormSchema.safeParse({ amount: '-5', currency: 'XYZ', description: '', counterpartyIban: 'bad' })
    expect(Object.keys(firstErrors(result)).sort()).toEqual(['amount', 'counterpartyIban', 'currency', 'description'])
  })
})

describe('transactionFilterFormSchema', () => {
  const empty = { from: '', to: '', currency: '', minAmount: '', maxAmount: '' }

  it('treats empty inputs as "no filter"', () => {
    const result = transactionFilterFormSchema.safeParse(empty)
    expect(result.success).toBe(true)
    expect(result.data).toEqual({ from: undefined, to: undefined, currency: undefined, minAmount: undefined, maxAmount: undefined })
  })

  it('treats omitted optional inputs as "no filter"', () => {
    const result = transactionFilterFormSchema.safeParse({})
    expect(result.success).toBe(true)
    expect(result.data).toEqual({ from: undefined, to: undefined, currency: undefined, minAmount: undefined, maxAmount: undefined })
  })

  it('allows any single bound on its own', () => {
    expect(transactionFilterFormSchema.safeParse({ ...empty, from: '2026-11-01' }).success).toBe(true)
    expect(transactionFilterFormSchema.safeParse({ ...empty, to: '2026-11-30' }).success).toBe(true)
    expect(transactionFilterFormSchema.safeParse({ ...empty, minAmount: '10' }).success).toBe(true)
    expect(transactionFilterFormSchema.safeParse({ ...empty, maxAmount: '10' }).success).toBe(true)
  })

  it('parses a full filter', () => {
    const result = transactionFilterFormSchema.safeParse({
      from: '2026-11-01',
      to: '2026-11-30',
      currency: 'eur',
      minAmount: '10',
      maxAmount: '20,5',
    })
    expect(result.data).toEqual({ from: '2026-11-01', to: '2026-11-30', currency: 'EUR', minAmount: 10, maxAmount: 20.5 })
  })

  it('rejects an end date before the start date', () => {
    const result = transactionFilterFormSchema.safeParse({ ...empty, from: '2026-12-01', to: '2026-11-01' })
    expect(firstErrors(result).to).toMatch(/before/i)
  })

  it('rejects a maximum below the minimum', () => {
    const result = transactionFilterFormSchema.safeParse({ ...empty, minAmount: '500', maxAmount: '100' })
    expect(firstErrors(result).maxAmount).toBeDefined()
  })

  it('rejects malformed values', () => {
    expect(transactionFilterFormSchema.safeParse({ ...empty, from: '01/11/2026' }).success).toBe(false)
    expect(transactionFilterFormSchema.safeParse({ ...empty, currency: 'EU' }).success).toBe(false)
    expect(transactionFilterFormSchema.safeParse({ ...empty, minAmount: '-1' }).success).toBe(false)
  })
})

describe('transactionPageSchema (the API contract)', () => {
  const page = {
    content: [
      {
        id: '3aa2c547-20c6-45df-9981-899db81237bf',
        amount: 42,
        currency: 'EUR',
        description: 'Invoice',
        counterpartyIban: 'GB82WEST12345698765432',
        createdAt: '2026-11-29T17:57:36.165196Z',
      },
    ],
    page: 0,
    size: 20,
    totalElements: 1,
    totalPages: 1,
  }

  it('accepts what the backend sends, including microsecond timestamps', () => {
    expect(transactionPageSchema.safeParse(page).success).toBe(true)
  })

  it('accepts a missing description', () => {
    const noDescription = { ...page, content: [{ ...page.content[0], description: null }] }
    expect(transactionPageSchema.safeParse(noDescription).success).toBe(true)
  })

  it('rejects a body that does not match the contract', () => {
    expect(transactionPageSchema.safeParse({ ...page, totalElements: 'many' }).success).toBe(false)
    expect(transactionPageSchema.safeParse({ ...page, content: [{ id: 'not-a-uuid' }] }).success).toBe(false)
    expect(transactionPageSchema.safeParse(null).success).toBe(false)
  })
})
