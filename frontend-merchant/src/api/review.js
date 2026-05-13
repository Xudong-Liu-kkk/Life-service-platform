import request from './request'

/** 获取评价列表 */
export function getReviewListApi(params) {
  return request.get('/review', { params })
}

/** 发表评价 */
export function createReviewApi(data) {
  return request.post('/review', data)
}

/** 删除评价 */
export function deleteReviewApi(id) {
  return request.delete(`/review/${id}`)
}
