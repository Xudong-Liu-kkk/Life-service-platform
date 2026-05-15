import request from './request'

/** 注册 */
export function registerApi(data) {
  return request.post('/user/register', data)
}

/** 登录 */
export function loginApi(data) {
  return request.post('/user/login', data)
}

/** 刷新 token */
export function refreshTokenApi(refreshToken) {
  return request.post('/user/refresh', null, {
    headers: { 'Refresh-Token': refreshToken }
  })
}

/** 获取个人信息 */
export function getProfileApi() {
  return request.get('/user/profile')
}

/** 修改个人信息 */
export function updateProfileApi(data) {
  return request.put('/user/profile', data)
}

/** 上传头像 */
export function uploadAvatarApi(avatarUrl) {
  return request.post('/user/avatar', { avatarUrl })
}

/** 退出登录 */
export function logoutApi() {
  return request.post('/user/logout')
}
