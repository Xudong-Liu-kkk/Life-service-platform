<template>
  <div class="page">
    <van-nav-bar title="笔记详情" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />

    <template v-else-if="post.id">
      <div class="post-card">
        <div class="post-header">
          <van-image round width="40" height="40" :src="post.userAvatar || defaultAvatar" fit="cover" @click.stop="$router.push(`/user/${post.userId}`)" />
          <div>
            <div class="post-user">{{ post.userName }}</div>
            <div class="post-time">{{ post.createdAt?.substring(0, 16) }}</div>
          </div>
        </div>
        <h2>{{ post.title }}</h2>
        <p class="content">{{ post.content }}</p>
        <!-- 图片展示 -->
        <div class="image-grid" v-if="imageUrls.length > 0">
          <van-image v-for="(url, i) in imageUrls" :key="i" :src="url"
            width="32%" height="120" fit="cover" radius="6" class="grid-img"
            @click="previewImages(i)">
            <template #error><img class="grid-fallback-img" :src="postFallbackImage(post, i)" alt="笔记图片" /></template>
          </van-image>
        </div>

        <van-cell v-if="post.merchantId" title="关联商家" is-link :value="post.merchantName"
          @click="$router.push(`/merchant/${post.merchantId}`)" />

        <div class="actions">
          <van-button :icon="post.liked ? 'like' : 'like-o'" :type="post.liked ? 'danger' : 'default'"
            size="small" @click="handleLike">{{ post.likeCount }}</van-button>
          <span class="view-count"><van-icon name="eye-o" /> {{ post.viewCount }}</span>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { showToast, ImagePreview } from 'vant'
import request from '../api/request'
import { parsePostImages, postFallbackImage } from '../utils/postImages'

const route = useRoute()
const post = ref({})
const loading = ref(true)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

const imageUrls = computed(() => {
  return parsePostImages(post.value)
})

function previewImages(startIndex) {
  ImagePreview({ images: imageUrls.value, startPosition: startIndex })
}

onMounted(async () => {
  try {
    const res = await request.get(`/post/${route.params.id}`)
    post.value = res.data
  } catch { showToast('加载失败') } finally { loading.value = false }
})

async function handleLike() {
  try {
    const res = await request.post(`/post/${route.params.id}/like`)
    post.value.liked = res.data.liked
    post.value.likeCount += res.data.liked ? 1 : -1
  } catch { /* ignore */ }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.loading { text-align:center; padding:60px 0; }
.post-card { margin:12px 16px; padding:20px; background:#fff; border-radius:12px; }
.post-header { display:flex; align-items:center; gap:10px; margin-bottom:16px; }
.post-user { font-size:15px; font-weight:500; }
.post-time { font-size:12px; color:#999; }
.post-card h2 { font-size:20px; margin-bottom:12px; }
.content { font-size:15px; line-height:1.8; color:#333; white-space:pre-wrap; }
.actions { display:flex; align-items:center; gap:20px; margin-top:16px; padding-top:16px; border-top:1px solid #f0f0f0; }
.view-count { font-size:13px; color:#999; }
.image-grid { display:flex; flex-wrap:wrap; gap:2%; margin:12px 0; }
.grid-img { cursor:pointer; }
.grid-fallback-img { width:100%; height:120px; object-fit:cover; display:block; }
</style>
