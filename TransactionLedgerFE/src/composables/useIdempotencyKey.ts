import { newUuid } from '@/utils/uuid'


export function useIdempotencyKey() {
  let key = newUuid()
  let lastFingerprint: string | null = null

  return {
    keyFor(payload: unknown): string {
      const fingerprint = JSON.stringify(payload)
      if (lastFingerprint !== null && fingerprint !== lastFingerprint) key = newUuid()
      lastFingerprint = fingerprint
      return key
    },
    reset(): void {
      key = newUuid()
      lastFingerprint = null
    },
  }
}
