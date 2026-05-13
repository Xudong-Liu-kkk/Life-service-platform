import request from './request'

/** 用户预约 */
export function createBookingApi(data) {
  return request.post('/booking', data)
}

/** 我的预约 */
export function getMyBookingsApi() {
  return request.get('/booking/my')
}
