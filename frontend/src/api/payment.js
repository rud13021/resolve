import http from './http'

/** 토스 승인 · 취소는 오래 걸릴 수 있다. 서버의 토스 호출(60초)보다 조금 길게 기다린다. */
const PAYMENT_TIMEOUT = 65000

export const getPaymentPlans = () => http.get('/api/payments/plans')

export const getMembershipStatus = () => http.get('/api/payments/membership')

export const preparePayment = (planCode) => http.post('/api/payments/prepare', { planCode })

export const confirmPayment = ({ paymentKey, orderId, amount }) =>
  http.post('/api/payments/confirm', { paymentKey, orderId, amount }, { timeout: PAYMENT_TIMEOUT })

export const getMyPaymentOrders = (params = { page: 0, size: 20 }) =>
  http.get('/api/payments/orders', { params })

export const cancelPaymentOrder = (orderId, cancelReason = '') =>
  http.post(
    `/api/payments/orders/${encodeURIComponent(orderId)}/cancel`,
    { cancelReason },
    { timeout: PAYMENT_TIMEOUT },
  )