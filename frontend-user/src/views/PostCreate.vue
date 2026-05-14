<template>
  <div class="page">
    <van-nav-bar title="发表笔记" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" class="form" style="padding:16px">
      <van-field v-model="form.title" placeholder="标题" :rules="[{ required: true, message: '请输入标题' }]" />
      <van-field v-model="form.content" type="textarea" rows="6" placeholder="分享你的探店体验..." show-word-limit maxlength="2000" :rules="[{ required: true, message: '请输入内容' }]" />
      <van-field v-model="form.merchantId" type="number" placeholder="关联商家ID（可选）" />
      <van-field v-model="form.coverImage" placeholder="封面图URL（可选）" />

      <div style="margin-top:20px">
        <van-button round block type="primary" native-type="submit" :loading="loading">发布笔记</van-button>
      </div>
    </van-form>
  </div>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import request from '../api/request'

const router = useRouter()
const loading = ref(false)
const form = reactive({ title: '', content: '', merchantId: '', coverImage: '' })

async function handleSubmit() {
  loading.value = true
  try {
    const payload = {
      title: form.title,
      content: form.content,
      merchantId: form.merchantId ? parseInt(form.merchantId) : null,
      coverImage: form.coverImage || null
    }
    await request.post('/post', payload)
    showToast('发表成功')
    router.push('/')
  } catch (err) { showToast(err.message || '发表失败') } finally { loading.value = false }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
</style>
