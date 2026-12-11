import http from './http'

export const getPaymentPlans = () => http.get('/api/payments/plans')

export const getMembershipStatus = () => http.get('/api/payments/membership')

export const preparePayment = (planCode) => http.post('/api/payments/prepare', { planCode })

export const confirmPayment = ({ paymentKey, orderId, amount }) =>
  http.post('/api/payments/confirm', { paymentKey, orderId, amount })

export const getMyPaymentOrders = (params = { page: 0, size: 20 }) =>
  http.get('/api/payments/orders', { params })

export const cancelPaymentOrder = (orderId, cancelReason = '') =>
  http.post(`/api/payments/orders/${encodeURIComponent(orderId)}/cancel`, { cancelReason })
