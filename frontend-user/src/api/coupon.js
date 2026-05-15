import request from './request'

/** 商家优惠券列表 */
export function getCouponListApi(merchantId) {
  return request.get('/coupon', { params: { merchantId } })
}

/** 领取/抢购优惠券 */
export function claimCouponApi(id) {
  return request.post(`/coupon/${id}/claim`)
}

/** 我的优惠券 */
export function getMyCouponsApi() {
  return request.get('/coupon/my')
}

/** 创建优惠券（普通券/秒杀券） */
export function createCouponApi(data) {
  return request.post('/coupon', data)
}

/** 删除优惠券 */
export function deleteCouponApi(id) {
  return request.delete(`/coupon/${id}`)
}
