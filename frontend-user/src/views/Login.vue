<template>
  <div class="page">
    <div class="header">
      <h1>生活服务平台</h1>
      <p>发现身边的好店</p>
    </div>

    <van-form @submit="handleLogin" class="form">
      <van-cell-group inset>
        <van-field
          v-model="form.phone"
          name="phone"
          label="手机号"
          placeholder="请输入手机号"
          type="tel"
          maxlength="11"
          :rules="[{ required: true, message: '请输入手机号' }]"
        />
        <van-field
          v-model="form.password"
          name="password"
          label="密码"
          placeholder="请输入密码"
          type="password"
          :rules="[{ required: true, message: '请输入密码' }]"
        />
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          登录
        </van-button>
      </div>
    </van-form>

    <div class="footer">
      <router-link to="/register">没有账号？去注册</router-link>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { loginApi } from '../api/user'

const router = useRouter()
const loading = ref(false)

const form = reactive({
  phone: '',
  password: ''
})

async function handleLogin() {
  loading.value = true
  try {
    const res = await loginApi({
      phone: form.phone,
      password: form.password
    })
    localStorage.setItem('accessToken', res.data.accessToken)
    localStorage.setItem('refreshToken', res.data.refreshToken)
    showToast({ message: '登录成功', duration: 1500 })
    // 等 toast 显示后再跳转，否则页面切换会把 toast 吞掉
    setTimeout(() => router.push('/'), 800)
  } catch (err) {
    showToast({ message: err.message || '手机号或密码错误', duration: 2000 })
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  justify-content: center;
  padding: 20px;
}

.header {
  text-align: center;
  margin-bottom: 40px;
}
.header h1 {
  font-size: 28px;
  color: #1989fa;
  margin-bottom: 8px;
}
.header p {
  font-size: 14px;
  color: #999;
}

.form {
  width: 100%;
}

.footer {
  text-align: center;
  margin-top: 24px;
}
.footer a {
  color: #1989fa;
  font-size: 14px;
  text-decoration: none;
}
</style>
