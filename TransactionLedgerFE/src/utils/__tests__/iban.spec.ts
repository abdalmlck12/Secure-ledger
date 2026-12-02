import { describe, expect, it } from 'vitest'
import { formatIban, isValidIban, normalizeIban } from '../iban'

describe('isValidIban', () => {
  it.each([
    'GB82WEST12345698765432',
    'DE89370400440532013000',
    'FR1420041010050500013M02606',
    'gb82 west 1234 5698 7654 32', 
  ])('accepts %s', (iban) => {
    expect(isValidIban(iban)).toBe(true)
  })

  it.each([
    'GB82WEST12345698765433', 
    'DE89370400440532013001',
    'GB00WEST12345698765432', 
    '12345',
    'GB82',
    'GB82-WEST-1234-5698-7654-32',
    '',
  ])('rejects %s', (iban) => {
    expect(isValidIban(iban)).toBe(false)
  })
})

describe('normalizeIban / formatIban', () => {
  it('strips spaces and upper-cases', () => {
    expect(normalizeIban(' gb82 west 1234 5698 7654 32 ')).toBe('GB82WEST12345698765432')
  })

  it('groups in fours for display', () => {
    expect(formatIban('GB82WEST12345698765432')).toBe('GB82 WEST 1234 5698 7654 32')
  })
})
