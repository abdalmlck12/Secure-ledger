import { describe, expect, it } from 'vitest'
import { safeRedirect } from '../redirect'

describe('safeRedirect', () => {
  it('keeps same-site paths, including the query string', () => {
    expect(safeRedirect('/')).toBe('/')
    expect(safeRedirect('/?page=2&sort=amount,asc')).toBe('/?page=2&sort=amount,asc')
  })

  it.each([
    'https://evil.example',
    '//evil.example',
    '/\\evil.example',
    'javascript:alert(1)',
    'evil.example',
    '/login',
    '/login?redirect=/',
    '/ok\nSet-Cookie: x=1',
    '',
  ])('falls back to home for %j', (value) => {
    expect(safeRedirect(value)).toBe('/')
  })

  it('falls back to home for anything that is not a string', () => {
    expect(safeRedirect(undefined)).toBe('/')
    expect(safeRedirect(['/a', '/b'])).toBe('/')
    expect(safeRedirect(42)).toBe('/')
  })
})
