import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getProfileApi, updateProfileApi, uploadAvatarApi } from '../api/user'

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

  /** 退出登录 */
  function logout() {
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
