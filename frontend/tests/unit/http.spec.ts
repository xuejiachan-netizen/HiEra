import { describe, expect, it } from 'vitest'
import { newIdempotencyKey } from '@/api/http'

describe('newIdempotencyKey', () => {
  it('produces unique keys', () => {
    const a = newIdempotencyKey()
    const b = newIdempotencyKey()
    expect(a).not.toEqual(b)
    expect(a.length).toBeGreaterThan(8)
  })
})
