<template>
  <div class="page">
    <van-nav-bar title="用户主页" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />

    <template v-else-if="profile">
      <!-- 头像 + 信息 -->
      <div class="profile-header">
        <van-image round width="72" height="72" :src="profile.avatar || defaultAvatar" fit="cover" />
        <h2>{{ profile.username }}</h2>
        <p class="phone">{{ profile.phone?.replace(/(\d{3})\d{4}(\d{4})/, '$1****$2') }}</p>

        <div class="stats">
          <div @click="$router.push(`/user/${profile.id}/follow?tab=followers`)"><strong>{{ profile.followerCount }}</strong><span>粉丝</span></div>
          <div @click="$router.push(`/user/${profile.id}/follow`)"><strong>{{ profile.followingCount }}</strong><span>关注</span></div>
          <div><strong>{{ profile.likeCount }}</strong><span>获赞</span></div>
        </div>

        <van-button
          v-if="profile.id !== currentUserId"
          :type="profile.followed ? 'default' : 'primary'"
          size="small" round
          @click="handleFollow"
        >{{ profile.followed ? '已关注' : '+ 关注' }}</van-button>
      </div>

      <!-- 笔记和评价 Tab -->
      <van-tabs v-model:active="tab" class="tabs">
        <van-tab title="笔记">
          <div v-if="posts.length === 0"><van-empty description="还没有笔记" /></div>
          <div class="post-card" v-for="p in posts" :key="p.id" @click="$router.push(`/post/${p.id}`)">
            <h4>{{ p.title }}</h4>
            <p class="post-snippet">{{ p.content?.substring(0, 100) }}</p>
            <div class="post-meta"><van-icon name="good-job-o" /> {{ p.likeCount || 0 }}</div>
          </div>
        </van-tab>

        <van-tab title="评价">
          <div v-if="reviews.length === 0"><van-empty description="还没有评价" /></div>
          <van-cell v-for="r in reviews" :key="r.id" :title="r.content"
            :label="'评分: ' + r.rating + '星 · ' + (r.createdAt?.substring(0,10))">
            <template #value><van-rate :model-value="r.rating" :size="12" readonly /></template>
          </van-cell>
        </van-tab>
      </van-tabs>
    </template>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import request from '../api/request'

const route = useRoute()
const router = useRouter()
const profile = ref(null)
const posts = ref([])
const reviews = ref([])
const loading = ref(true)
const tab = ref(0)
const currentUserId = ref(0)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try {
    const token = localStorage.getItem('accessToken')
    if (token) {
      const p = JSON.parse(atob(token.split('.')[1]))
      currentUserId.value = p.userId
    }
  } catch { /* ignore */ }

  try {
    const userId = route.params.id
    const res = await request.get(`/user/${userId}/profile`)
    profile.value = res.data
    // 加载该用户的笔记
    const pr = await request.get('/post', { params: { userId, page: 1, size: 20 } })
    posts.value = pr.data?.records || []
  } catch { showToast('加载失败') } finally { loading.value = false }
})

async function handleFollow() {
  try {
    const res = await request.post(`/follow/${route.params.id}/toggle`)
    profile.value.followed = res.data.followed
    profile.value.followerCount += res.data.followed ? 1 : -1
  } catch { /* ignore */ }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.loading { text-align:center; padding:60px 0; }
.profile-header { text-align:center; padding:30px 20px 20px; background:#fff; }
.profile-header h2 { margin-top:12px; font-size:20px; }
.phone { font-size:13px; color:#999; margin-top:4px; }
.stats { display:flex; justify-content:center; gap:32px; margin:16px 0; }
.stats div { text-align:center; }
.stats strong { font-size:18px; display:block; }
.stats span { font-size:12px; color:#999; }
.tabs { margin-top:12px; }
.post-card { padding:16px; background:#fff; border-bottom:1px solid #f0f0f0; }
.post-card h4 { font-size:15px; margin-bottom:4px; }
.post-snippet { font-size:13px; color:#666; }
.post-meta { font-size:12px; color:#999; margin-top:4px; }
</style>
