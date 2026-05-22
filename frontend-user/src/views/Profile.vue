<template>
  <div class="page">
    <van-nav-bar title="个人中心" left-text="返回" left-arrow @click-left="$router.back()" />

    <!-- 头像区域 -->
    <div class="avatar-section" v-if="userInfo">
      <van-uploader :after-read="handleAvatarUpload" :max-count="1">
        <van-image
          round
          width="80"
          height="80"
          :src="userInfo.avatar || defaultAvatar"
          fit="cover"
        />
      </van-uploader>
      <p class="username">{{ userInfo.username }}</p>
    </div>

    <!-- 功能入口 -->
    <van-cell-group inset style="margin-bottom:12px">
      <van-cell title="我的商家" icon="shop-o" is-link to="/my/merchants" />
      <van-cell title="我的钱包" icon="balance-o" is-link to="/my/wallet" />
      <van-cell title="我的优惠券" icon="coupon-o" is-link to="/my/coupons" />
      <van-cell title="我的订单" icon="bill-o" is-link to="/my/orders" />
      <van-cell title="我的预约" icon="clock-o" is-link to="/my/bookings" />
      <van-cell title="我的关注" icon="friends-o" is-link to="/my/follow" />
      <van-cell title="我的收藏" icon="star-o" is-link to="/my/favorites" />
      <van-cell title="商家入驻" icon="add-o" is-link to="/merchant/create" />
      <van-cell v-if="isAdmin" title="管理后台" icon="shield-o" is-link to="/admin" />
    </van-cell-group>

    <!-- 信息编辑 -->
    <van-form @submit="handleSave" class="form" v-if="userInfo">
      <van-cell-group inset>
        <van-field
          v-model="form.username"
          label="用户名"
          placeholder="请输入用户名"
          :rules="[{ required: true, message: '请输入用户名' }]"
        />
        <van-field
          v-model="form.phone"
          label="手机号"
          placeholder="请输入手机号"
          type="tel"
          maxlength="11"
          :rules="[{ required: true, message: '请输入手机号' }]"
        />
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          保存修改
        </van-button>
      </div>

      <!-- 退出登录 -->
      <div style="margin: 8px 0 16px">
        <van-button round block type="danger" @click="handleLogout" :loading="loggingOut">
          退出登录
        </van-button>
      </div>
    </van-form>

    <!-- 骨架屏 -->
    <van-skeleton v-else title avatar :row="3" style="margin-top: 30px" />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const { userInfo } = userStore

const loading = ref(false)
const loggingOut = ref(false)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

// 判断是否管理员
const isAdmin = ref(false)
try {
  const token = localStorage.getItem('accessToken')
  if (token) {
    const payload = JSON.parse(atob(token.split('.')[1]))
    isAdmin.value = payload.role === 2
  }
} catch { /* ignore */ }

const form = reactive({
  username: '',
  phone: ''
})

onMounted(async () => {
  try {
    await userStore.fetchProfile()
    // 表单回填
    if (userInfo.value) {
      form.username = userInfo.value.username
      form.phone = userInfo.value.phone
    }
  } catch (err) {
    router.push('/login')
  }
})

async function handleLogout() {
  loggingOut.value = true
  try {
    await userStore.logout()
    showToast('已退出登录')
    router.push('/login')
  } catch {
    // logout 内部已清除本地状态
    router.push('/login')
  } finally {
    loggingOut.value = false
  }
}

async function handleSave() {
  loading.value = true
  try {
    await userStore.updateProfile({
      username: form.username,
      phone: form.phone
    })
    showToast('保存成功')
  } catch (err) {
    showToast(err.message || '保存失败')
  } finally {
    loading.value = false
  }
}

async function handleAvatarUpload(file) {
  try {
    // Van Uploader 返回 { file, content }，这里直接存图片的临时 URL
    // 实际生产应上传到 OSS，再拿回 URL
    const url = file.content || URL.createObjectURL(file.file)
    await userStore.uploadAvatar(url)
    showToast('头像更新成功')
  } catch (err) {
    showToast('头像上传失败')
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
}

.avatar-section {
  text-align: center;
  padding: 30px;
}
.avatar-section .username {
  margin-top: 12px;
  font-size: 18px;
  color: #323233;
}

.form {
  margin-top: 8px;
}
</style>
