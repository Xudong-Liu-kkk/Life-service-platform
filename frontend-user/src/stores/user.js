import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getProfileApi, updateProfileApi, uploadAvatarApi, logoutApi } from '../api/user'

/**
 * 用户状态管理
 */
export const useUserStore = defineStore('user', () => {
  // 当前用户信息
  const userInfo = ref(null)

  // 是否已登录
  const isLoggedIn = ref(!!localStorage.getItem('accessToken'))

  /** 获取个人信息 */
  async function fetchProfile() {
    const res = await getProfileApi()
    userInfo.value = res.data
    isLoggedIn.value = true
    return res.data
  }

  /** 更新个人信息 */
  async function updateProfile(data) {
    const res = await updateProfileApi(data)
    userInfo.value = res.data
    return res.data
  }

  /** 上传头像 */
  async function uploadAvatar(url) {
    const res = await uploadAvatarApi(url)
    if (userInfo.value) {
      userInfo.value.avatar = url
    }
    return res.data
  }

  /** 退出登录——清除服务端 refresh_token + 本地状态 */
  async function logout() {
    try {
      // 通知服务端清除 refresh_token
      await logoutApi()
    } catch {
      // 即使接口失败也要清除本地状态
    }
    localStorage.removeItem('accessToken')
    localStorage.removeItem('refreshToken')
    userInfo.value = null
    isLoggedIn.value = false
  }

  return {
    userInfo,
    isLoggedIn,
    fetchProfile,
    updateProfile,
    uploadAvatar,
    logout
  }
})
