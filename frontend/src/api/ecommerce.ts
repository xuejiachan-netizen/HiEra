import { http } from './http'
import type { CartItem, CheckoutQuote, OrderView, SkuItem } from '@/types'

const BUYER_KEY = 'hiera-buyer-id'

export function buyerId(): string {
  let id = localStorage.getItem(BUYER_KEY)
  if (!id) {
    id = `buyer-${Date.now()}-${Math.random().toString(16).slice(2, 8)}`
    localStorage.setItem(BUYER_KEY, id)
  }
  return id
}

function buyerHeaders() {
  return { 'X-User-Id': buyerId() }
}

export const ecommerceApi = {
  async listSkus(): Promise<SkuItem[]> {
    return (await http.get<SkuItem[]>('/v1/catalog/skus')).data
  },
  async listCart(): Promise<CartItem[]> {
    return (await http.get<CartItem[]>('/v1/cart/items', { headers: buyerHeaders() })).data
  },
  async addToCart(skuId: string, quantity = 1): Promise<void> {
    await http.post('/v1/cart/items', { skuId, quantity }, { headers: buyerHeaders() })
  },
  async setQuantity(skuId: string, quantity: number): Promise<void> {
    await http.post(`/v1/cart/items/${skuId}/quantity`, null, {
      headers: buyerHeaders(),
      params: { quantity },
    })
  },
  async quote(): Promise<CheckoutQuote> {
    return (await http.get<CheckoutQuote>('/v1/checkout/quote', { headers: buyerHeaders() })).data
  },
  async placeOrder(idempotencyKey: string): Promise<OrderView> {
    return (await http.post<OrderView>('/v1/orders', { idempotencyKey, addressJson: '{"city":"Hangzhou"}' }, {
      headers: buyerHeaders(),
    })).data
  },
  async listOrders(): Promise<OrderView[]> {
    return (await http.get<OrderView[]>('/v1/orders', { headers: buyerHeaders() })).data
  },
  async createPayment(orderId: string, idempotencyKey: string): Promise<{ id: string; status: string }> {
    return (await http.post(`/v1/orders/${orderId}/payments`, { idempotencyKey })).data
  },
  async confirmPayment(paymentId: string): Promise<{ id: string; status: string }> {
    return (await http.post(`/v1/payments/${paymentId}/confirm`)).data
  },
  async ledgerHealth(): Promise<{ chainIntact: boolean }> {
    return (await http.get('/v1/ledger/health')).data
  },
}
