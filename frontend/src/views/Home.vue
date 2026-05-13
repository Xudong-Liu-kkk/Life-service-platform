<template>
  <div class="page">
    <div class="welcome">
      <van-icon name="smile-o" size="48" color="#1989fa" />
      <h2>欢迎回来</h2>
      <p v-if="userInfo">{{ userInfo.username }}</p>
      <p class="subtitle">商家列表和推荐内容即将上线</p>
    </div>

    <div class="nav">
      <van-cell title="个人中心" icon="user-o" is-link to="/profile" />
      <van-cell title="退出登录" icon="revoke" @click="handleLogout" />
    </div>
  </div>
</template>

<script setup>
import { onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const { userInfo } = userStore

onMounted(async () => {
  try {
    await userStore.fetchProfile()
  } catch (err) {
    // token 无效，跳登录
    router.push('/login')
  }
})

async function handleLogout() {
  try {
    await showConfirmDialog({
      title: '提示',
      message: '确定要退出登录吗？'
    })
    userStore.logout()
    showToast('已退出')
    router.push('/login')
  } catch {
    // 用户取消
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
}

.welcome {
  text-align: center;
  padding: 60px 20px 40px;
}
.welcome h2 {
  margin-top: 16px;
  font-size: 22px;
  color: #323233;
}
.welcome p {
  margin-top: 8px;
  font-size: 16px;
  color: #646566;
}
.welcome .subtitle {
  color: #999;
  font-size: 14px;
}

.nav {
  margin-top: 24px;
}
</style>
