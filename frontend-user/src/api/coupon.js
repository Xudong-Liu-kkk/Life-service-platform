import request from './request'

/** 商家优惠券列表 */
export function getCouponListApi(merchantId) {
  return request.get('/coupon', { params: { merchantId } })
}

/** 领取优惠券 */
export function claimCouponApi(id) {
  return request.post(`/coupon/${id}/claim`)
}

/** 我的优惠券 */
export function getMyCouponsApi() {
  return request.get('/coupon/my')
}
