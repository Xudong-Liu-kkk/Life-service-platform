<template>
  <div class="page">
    <van-nav-bar title="注册" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleRegister" class="form">
      <van-cell-group inset>
        <van-field
          v-model="form.username"
          name="username"
          label="用户名"
          placeholder="请输入用户名"
          :rules="[{ required: true, message: '请输入用户名' }]"
        />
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
          placeholder="请设置密码（至少6位）"
          type="password"
          :rules="[
            { required: true, message: '请设置密码' },
            { validator: (val) => val.length >= 6, message: '密码至少6位' }
          ]"
        />
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          注册
        </van-button>
      </div>
    </van-form>

    <div class="footer">
      <router-link to="/login">已有账号？去登录</router-link>
    </div>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { registerApi } from '../api/user'

const router = useRouter()
const loading = ref(false)

const form = reactive({
  username: '',
  phone: '',
  password: '',
  role: 0  // 默认普通用户
})

async function handleRegister() {
  loading.value = true
  try {
    await registerApi(form)
    showToast('注册成功，请登录')
    router.push('/login')
  } catch (err) {
    showToast(err.message || '注册失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
}

.form {
  margin-top: 16px;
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
