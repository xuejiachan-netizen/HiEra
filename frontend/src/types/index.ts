export interface ApiError {
  code?: string
  message?: string
}

export interface SkuItem {
  id: string
  spu_id: string
  sku_code: string
  title: string
  price: string | null
  currency: string
  attributes?: Record<string, string>
}

export interface CartItem {
  id: string
  sku_id: string
  quantity: number
  selected: boolean
  sku_status: string
  title: string
}

export interface CheckoutQuote {
  userId: string
  lines: Array<{
    skuId: string
    quantity: number
    priceId: string
    unitPrice: string
    subtotal: string
    currency: string
  }>
  subtotal: string
  discount: string
  freight: string
  payable: string
  currency: string
  quotedAt: string
}

export interface OrderView {
  id: string
  order_no: string
  user_id: string
  subtotal: string
  discount: string
  freight: string
  payable: string
  currency: string
  status: string
  created_at: string
}
