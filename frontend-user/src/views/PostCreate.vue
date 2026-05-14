<template>
  <div class="page">
    <van-nav-bar title="发表笔记" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" style="padding:16px">
      <!-- 图片上传（必选） -->
      <div class="upload-section">
        <div class="upload-label">图片 <span style="color:#ee0a24">*</span></div>
        <van-uploader
          v-model="imageList"
          :after-read="handleUpload"
          multiple
          :max-count="9"
          :preview-full-image="true"
        />
        <p class="hint" v-if="imageList.length === 0">上传探店图片（必选，最多9张）</p>
        <p class="hint uploaded" v-else>已上传 {{ imageList.length }} 张图片</p>
      </div>

      <van-field v-model="form.title" label="标题" placeholder="给笔记取个标题"
        :rules="[{ required: true, message: '请输入标题' }]" />
      <van-field v-model="form.content" type="textarea" rows="6" label="内容"
        placeholder="分享你的探店体验..." show-word-limit maxlength="2000"
        :rules="[{ required: true, message: '请输入内容' }]" />
      <van-field v-model="form.merchantId" type="number" label="关联商家" placeholder="商家ID（可选）" />

      <div style="margin-top:24px">
        <van-button round block type="primary" native-type="submit"
          :loading="loading" :disabled="!canSubmit">
          {{ imageList.length === 0 ? '请先上传图片' : '发布笔记' }}
        </van-button>
      </div>
    </van-form>
  </div>
</template>

<script setup>
import { ref, reactive, computed } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import request from '../api/request'

const router = useRouter()
const loading = ref(false)
const uploading = ref(false)
const imageList = ref([])
const uploadedUrls = ref([])

const form = reactive({
  title: '', content: '', merchantId: ''
})

const canSubmit = computed(() => {
  return imageList.value.length > 0 && form.title && form.content
})

async function handleUpload(file) {
  uploading.value = true
  try {
    const fd = new FormData()
    fd.append('file', file.file)
    const res = await request.post('/upload', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    // 把上传返回的 URL 存到对应图片状态中
    uploadedUrls.value.push(res.data.url)
    showToast('上传成功')
  } catch {
    showToast('上传失败')
    // 移除失败的文件
    imageList.value.pop()
  } finally {
    uploading.value = false
  }
}

async function handleSubmit() {
  if (uploadedUrls.value.length === 0) {
    showToast('请先上传图片')
    return
  }
  loading.value = true
  try {
    const payload = {
      title: form.title,
      content: form.content,
      merchantId: form.merchantId ? parseInt(form.merchantId) : null,
      coverImage: uploadedUrls.value[0],
      images: JSON.stringify(uploadedUrls.value)
    }
    await request.post('/post', payload)
    showToast('发表成功')
    router.push('/')
  } catch (err) {
    showToast(err.message || '发表失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.upload-section { padding:12px 16px; background:#fff; border-radius:8px; margin-bottom:12px; }
.upload-label { font-size:14px; color:#646566; margin-bottom:10px; }
.hint { font-size:12px; color:#999; margin-top:8px; }
.hint.uploaded { color:#07c160; }
</style>
