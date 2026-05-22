import request from './request'

export function createGroupPackageApi(data) {
  return request.post('/group-package', data)
}

export function getGroupPackagesApi(merchantId) {
  return request.get('/group-package', { params: { merchantId } })
}

export function getGroupPackageApi(id) {
  return request.get(`/group-package/${id}`)
}

export function getManageGroupPackagesApi(merchantId) {
  return request.get('/group-package/manage', { params: { merchantId } })
}

export function offlineGroupPackageApi(id) {
  return request.post(`/group-package/${id}/offline`)
}

export function createGroupPackageOrderApi(id, data = {}) {
  return request.post(`/group-package/${id}/orders`, data)
}

export function getGroupPackageOrdersApi() {
  return request.get('/group-package/orders')
}

export function getMerchantGroupPackageOrdersApi(merchantId) {
  return request.get('/group-package/merchant-orders', { params: { merchantId } })
}

export function getGroupPackageOrderApi(orderId) {
  return request.get(`/group-package/orders/${orderId}`)
}

export function getGroupPackageOrderCouponsApi(orderId) {
  return request.get(`/group-package/orders/${orderId}/coupons`)
}

export function getGroupPackageCouponsApi(id) {
  return request.get(`/group-package/${id}/coupons`)
}

export function payGroupPackageOrderApi(orderId, data) {
  return request.post(`/group-package/orders/${orderId}/pay`, data)
}

export function cancelGroupPackageOrderApi(orderId) {
  return request.post(`/group-package/orders/${orderId}/cancel`)
}

export function verifyGroupPackageOrderApi(orderId) {
  return request.post(`/group-package/orders/${orderId}/verify`)
}

export function verifyGroupPackageOrderByCodeApi(code) {
  return request.post('/group-package/orders/verify', null, { params: { code } })
}
