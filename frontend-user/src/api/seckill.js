import request from './request'

/** 秒杀抢购 */
export function grabSeckillApi(couponId) {
  return request.post(`/seckill/${couponId}/grab`)
}

/** 我的秒杀订单 */
export function getSeckillOrdersApi() {
  return request.get('/seckill/orders')
}

/** 支付秒杀订单 */
export function paySeckillOrderApi(orderId) {
  return request.post(`/seckill/orders/${orderId}/pay`)
}
