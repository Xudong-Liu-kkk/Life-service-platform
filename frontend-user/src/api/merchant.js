import request from './request'

/** 获取所有分类 */
export function getCategoriesApi() {
  return request.get('/merchant/categories')
}

/** 获取商家列表 */
export function getMerchantListApi(params) {
  return request.get('/merchant', { params })
}

/** 获取我的商家列表 */
export function getMyMerchantListApi() {
  return request.get('/merchant/my')
}

/** 获取商家经营中心数据 */
export function getMerchantDashboardApi(id) {
  return request.get(`/merchant/${id}/dashboard`)
}

/** 获取商家详情 */
export function getMerchantDetailApi(id) {
  return request.get(`/merchant/${id}`)
}

/** 商家入驻 */
export function createMerchantApi(data) {
  return request.post('/merchant', data)
}
