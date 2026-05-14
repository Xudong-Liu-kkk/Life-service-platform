<template>
  <div class="page">
    <van-sticky>
      <van-search v-model="keyword" placeholder="搜索笔记" shape="round" @search="handleSearch" />
      <div class="category-row">
        <div class="cat-item" :class="{ active: !activeCat }" @click="selectCat(null)">推荐</div>
        <div class="cat-item" v-for="c in categories" :key="c.id" :class="{ active: activeCat === c.id }" @click="selectCat(c.id)">{{ c.name }}</div>
      </div>
    </van-sticky>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-loading v-if="loading" size="24" class="loading" />
      <van-empty v-else-if="posts.length === 0" description="还没有笔记，快来第一个分享" />

      <div class="feed-list" v-else>
        <!-- 笔记卡片 -->
        <div class="post-card" v-for="item in posts" :key="item.id" @click="$router.push(item._merchant ? `/merchant/${item.id}` : `/post/${item.id}`)">
          <template v-if="item._merchant">
            <van-image v-if="item.coverImage" :src="item.coverImage" width="100%" height="160" fit="cover" radius="8" class="post-cover" />
            <h3 class="post-title">{{ item.title }}</h3>
            <van-rate :model-value="item.avgRating||0" :size="14" readonly style="margin-bottom:4px" />
            <span style="font-size:12px;color:#f5a623">{{ (item.avgRating||0).toFixed(1) }}分</span>
            <p class="post-content">{{ item.content }}</p>
            <van-tag type="primary" size="small">{{ item.userName }}</van-tag>
          </template>
          <template v-else>
            <div class="post-header">
              <van-image round width="32" height="32" :src="item.userAvatar || defaultAvatar" fit="cover" @click.stop="$router.push(`/user/${item.userId}`)" />
              <span class="post-user">{{ item.userName }}</span>
            </div>
            <h3 class="post-title">{{ item.title }}</h3>
            <p class="post-content">{{ item.content?.substring(0, 120) }}{{ item.content?.length > 120 ? '...' : '' }}</p>
            <van-image v-if="item.coverImage" :src="item.coverImage" width="100%" height="180" fit="cover" radius="8" class="post-cover" />
            <div class="post-footer">
              <span class="post-meta"><van-icon name="good-job-o" :class="{ liked: item.liked }" /> {{ item.likeCount || 0 }}</span>
              <span class="post-meta"><van-icon name="eye-o" /> {{ item.viewCount || 0 }}</span>
              <van-tag v-if="item.merchantName" type="warning" size="mini" plain>@{{ item.merchantName }}</van-tag>
            </div>
          </template>
        </div>

        <div class="load-more">
          <van-button v-if="!finished" type="default" size="small" block :loading="loadingMore" @click="loadFeed">加载更多</van-button>
          <p v-else class="finished-text">— 没有更多了 —</p>
        </div>
      </div>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getCategoriesApi } from '../api/merchant'
import request from '../api/request'

const router = useRouter()

const categories = ref([])
const posts = ref([])
const activeCat = ref(null)
const keyword = ref('')
const page = ref(1)
const loading = ref(false)
const loadingMore = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try { const res = await getCategoriesApi(); categories.value = res.data?.slice(0, 8) || [] } catch { /* ignore */ }
  loadFeed()
})

function handleSearch() {
  if (keyword.value) router.push(`/search?q=${encodeURIComponent(keyword.value)}`)
}

async function loadFeed() {
  if (loadingMore.value || finished.value) return
  const isFirst = page.value === 1
  if (isFirst) loading.value = true
  else loadingMore.value = true

  try {
    if (activeCat.value) {
      // 选了分类 → 加载商家列表
      const res = await request.get('/merchant', { params: { page: page.value, size: 10, categoryId: activeCat.value } })
      const data = res.data
      posts.value.push(...(data.records || []).map(m => ({
        id: m.id, _merchant: true, title: m.name, content: m.address,
        coverImage: m.coverImage, userName: m.categoryName, avgRating: m.avgRating,
        likeCount: 0, viewCount: 0, liked: false
      })))
      if (!data.records || data.records.length < 10) finished.value = true
    } else {
      // 推荐 → 加载笔记流
      const res = await request.get('/post', { params: { page: page.value, size: 10 } })
      posts.value.push(...(res.data.records || []))
      if (!res.data.records || res.data.records.length < 10) finished.value = true
    }
    page.value++
  } catch { showToast('加载失败') } finally {
    loading.value = loadingMore.value = refreshing.value = false
  }
}

function selectCat(catId) {
  activeCat.value = catId
  page.value = 1; posts.value = []; finished.value = false
  loadFeed()
}

function onRefresh() { refreshing.value = true; page.value = 1; posts.value = []; finished.value = false; loadFeed() }
</script>

<style scoped>
.page { background:#f7f8fa; min-height:100vh; }
.category-row { display:flex; gap:4px; padding:8px 16px; background:#fff; overflow-x:auto; border-top:1px solid #f0f0f0; }
.cat-item { flex-shrink:0; padding:4px 14px; border-radius:20px; font-size:13px; background:#f7f8fa; cursor:pointer; }
.cat-item.active { background:#1989fa; color:#fff; }
.loading { text-align:center; padding:60px 0; }
.post-card { margin:12px 16px; padding:16px; background:#fff; border-radius:12px; }
.post-header { display:flex; align-items:center; gap:8px; margin-bottom:10px; }
.post-user { font-size:13px; color:#666; }
.post-title { font-size:16px; font-weight:600; margin-bottom:6px; }
.post-content { font-size:14px; color:#444; line-height:1.6; margin-bottom:10px; }
.post-cover { margin-bottom:10px; }
.post-footer { display:flex; align-items:center; gap:16px; font-size:12px; color:#999; }
.post-meta { display:flex; align-items:center; gap:3px; }
.post-meta.liked { color:#ee0a24 !important; }
.load-more { padding:12px 16px 30px; text-align:center; }
.finished-text { font-size:13px; color:#ccc; }
</style>
