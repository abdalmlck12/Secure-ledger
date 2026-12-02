import { describe, expect, it } from 'vitest'
import { DEFAULTS, hasActiveFilters, parseTransactionQuery, serializeTransactionQuery, splitSort } from '../query'

describe('parseTransactionQuery', () => {
  it('uses the defaults for an empty URL', () => {
    expect(parseTransactionQuery({})).toEqual({
      page: 1,
      size: 20,
      sort: 'createdAt,desc',
      from: undefined,
      to: undefined,
      currency: undefined,
      minAmount: undefined,
      maxAmount: undefined,
    })
  })

  it('reads every parameter', () => {
    const params = parseTransactionQuery({
      page: '3',
      size: '50',
      sort: 'amount,asc',
      from: '2026-11-01',
      to: '2026-11-30',
      currency: 'eur',
      minAmount: '10',
      maxAmount: '99.5',
    })
    expect(params).toEqual({
      page: 3,
      size: 50,
      sort: 'amount,asc',
      from: '2026-11-01',
      to: '2026-11-30',
      currency: 'EUR',
      minAmount: 10,
      maxAmount: 99.5,
    })
  })

  it('never trusts the URL: bad values fall back to the defaults', () => {
    const params = parseTransactionQuery({
      page: '-4',
      size: '1000',
      sort: 'user.password,asc', 
      from: 'yesterday',
      currency: 'EURO',
      minAmount: 'lots',
    })
    expect(params.page).toBe(DEFAULTS.page)
    expect(params.size).toBe(DEFAULTS.size)
    expect(params.sort).toBe(DEFAULTS.sort)
    expect(params.from).toBeUndefined()
    expect(params.currency).toBeUndefined()
    expect(params.minAmount).toBeUndefined()
  })

  it('takes the first value when a parameter is repeated', () => {
    expect(parseTransactionQuery({ page: ['2', '9'] }).page).toBe(2)
  })

  it('drops a range that makes no sense', () => {
    const params = parseTransactionQuery({ from: '2026-12-01', to: '2026-11-01', minAmount: '500', maxAmount: '100' })
    expect(params.to).toBeUndefined()
    expect(params.maxAmount).toBeUndefined()
  })
})

describe('serializeTransactionQuery', () => {
  it('leaves defaults out of the URL', () => {
    expect(serializeTransactionQuery(parseTransactionQuery({}))).toEqual({})
  })

  it('round-trips non-default values', () => {
    const original = { page: '2', sort: 'amount,desc', currency: 'USD', minAmount: '5', from: '2026-01-01' }
    const params = parseTransactionQuery(original)
    expect(serializeTransactionQuery(params)).toEqual(original)
  })
})

describe('helpers', () => {
  it('detects active filters', () => {
    expect(hasActiveFilters(parseTransactionQuery({}))).toBe(false)
    expect(hasActiveFilters(parseTransactionQuery({ page: '4', sort: 'amount,asc' }))).toBe(false)
    expect(hasActiveFilters(parseTransactionQuery({ minAmount: '0' }))).toBe(true)
    expect(hasActiveFilters(parseTransactionQuery({ currency: 'EUR' }))).toBe(true)
  })

  it('splits a sort value', () => {
    expect(splitSort('amount,asc')).toEqual({ field: 'amount', direction: 'asc' })
    expect(splitSort('createdAt,desc')).toEqual({ field: 'createdAt', direction: 'desc' })
  })
})
