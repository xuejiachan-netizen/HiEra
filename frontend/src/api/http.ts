import axios, { type AxiosError } from 'axios'
import { ElMessage } from 'element-plus'
import type { ApiError } from '@/types'

/**
 * Shared Axios instance. Requests go to the relative `/v1` prefix, which Vite proxies
 * to the backend (http://localhost:18880) during development.
 */
export const http = axios.create({
  baseURL: '/',
  timeout: 15_000,
  headers: { 'Content-Type': 'application/json' },
})

http.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiError>) => {
    const body = error.response?.data
    const message = body?.message ?? error.message ?? '请求失败'
    ElMessage.error(body?.code ? `[${body.code}] ${message}` : message)
    return Promise.reject(error)
  },
)

/** Generates a client-side idempotency key (falls back when crypto.randomUUID is missing). */
export function newIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `idem-${Date.now()}-${Math.random().toString(16).slice(2)}`
}
