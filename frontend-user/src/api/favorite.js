import request from './request'

export function toggleFavoriteApi(merchantId) {
  return request.post(`/favorite/${merchantId}/toggle`)
}

export function getMyFavoritesApi() {
  return request.get('/favorite/my')
}

export function checkFavoriteApi(merchantId) {
  return request.get('/favorite/check', { params: { merchantId } })
}
