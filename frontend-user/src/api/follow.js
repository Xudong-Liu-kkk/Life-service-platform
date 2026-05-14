import request from './request'

export function toggleFollowApi(userId) {
  return request.post(`/follow/${userId}/toggle`)
}

export function getUserProfileApi(userId) {
  return request.get(`/user/${userId}/profile`)
}

export function getFollowingApi(userId) {
  return request.get(`/follow/following/${userId}`)
}

export function getFollowersApi(userId) {
  return request.get(`/follow/followers/${userId}`)
}
