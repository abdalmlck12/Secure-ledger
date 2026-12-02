const FALLBACK = ['AED', 'AUD', 'CAD', 'CHF', 'CNY', 'EUR', 'GBP', 'JOD', 'JPY', 'KWD', 'SAR', 'USD']

let cache: ReadonlySet<string> | null = null

export function supportedCurrencies(): ReadonlySet<string> {
  if (!cache) {
    const intl = Intl as unknown as { supportedValuesOf?: (key: string) => string[] }
    cache = new Set(intl.supportedValuesOf ? intl.supportedValuesOf('currency') : FALLBACK)
  }
  return cache
}

export function isSupportedCurrency(code: string): boolean {
  return supportedCurrencies().has(code)
}

export function currencyOptions(): string[] {
  return [...supportedCurrencies()].sort()
}
