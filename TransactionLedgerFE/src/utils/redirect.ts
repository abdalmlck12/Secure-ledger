export function safeRedirect(value: unknown): string {
  if (typeof value !== 'string') return '/'
  if (!value.startsWith('/') || value.startsWith('//')) return '/'
  if (value.includes('\\') || /[\u0000-\u001f]/.test(value)) return '/'
  if (value === '/login' || value.startsWith('/login?')) return '/'
  return value
}
