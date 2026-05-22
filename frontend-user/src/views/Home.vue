<template>
  <div class="page">
    <van-sticky>
      <div class="top-bar">
        <button class="city-btn" type="button">
          <van-icon name="location-o" />
          <span>{{ cityName }}</span>
        </button>
        <van-search
          v-model="keyword"
          placeholder="搜索商户"
          shape="round"
          readonly
          class="home-search"
          @focus="openSearchPage"
          @click-input="openSearchPage"
          @search="openSearchPage"
        />
      </div>
      <div class="category-grid">
        <button
          v-for="c in displayCategories"
          :key="c.id"
          class="category-tile"
          :class="{ active: activeMerchantCat === c.id }"
          type="button"
          @click="openMerchantList(c)"
        >
          <img :src="categoryImage(c, c._index)" :alt="c.name" />
          <span>{{ c.name }}</span>
        </button>
      </div>
      <div class="note-tabs">
        <button
          v-for="tab in noteTabs"
          :key="tab.value"
          class="note-tab"
          :class="{ active: activeNoteTab === tab.value && !activeMerchantCat }"
          type="button"
          @click="selectNoteTab(tab.value)"
        >
          {{ tab.label }}
        </button>
      </div>
    </van-sticky>

    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-loading v-if="loading" size="24" class="loading" />
      <van-empty v-else-if="posts.length === 0" description="还没有笔记，快来第一个分享" />

      <div class="feed-list" v-else>
        <!-- 笔记卡片 -->
        <div class="post-card" v-for="item in posts" :key="item.id" @click="$router.push(item._merchant ? `/merchant/${item.id}` : `/post/${item.id}`)">
          <template v-if="item._merchant">
            <van-image :src="displayMerchantCover(item)" width="100%" height="160" fit="cover" radius="8" class="post-cover">
              <template #error><img class="merchant-cover-fallback-img" :src="merchantCoverOf(item)" alt="商户" /></template>
            </van-image>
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
            <van-image :src="displayPostCover(item)" width="100%" height="180" fit="cover" radius="8" class="post-cover">
              <template #error><img class="post-cover-fallback-img" :src="postFallbackImage(item)" alt="笔记图片" /></template>
            </van-image>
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
import { getCategoriesApi } from '../api/merchant'
import request from '../api/request'
import { errorToast } from '../utils/toast'
import { displayMerchantCover, merchantCoverOf } from '../utils/merchantCovers'
import { displayPostCover, postFallbackImage } from '../utils/postImages'
import { resolveCityName, defaultCityName } from '../utils/cityLocation'

const router = useRouter()

const categories = ref([])
const posts = ref([])
const activeMerchantCat = ref(null)
const activeNoteTab = ref('recommend')
const keyword = ref('')
const page = ref(1)
const loading = ref(false)
const loadingMore = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const cityName = ref('定位中')
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'
const categoryImages = [
  '/demo-covers/food.svg',
  '/demo-covers/hotel.svg',
  '/demo-covers/entertainment.svg',
  '/demo-covers/shopping.svg',
  '/demo-covers/life-service.svg',
  '/demo-covers/fitness.svg',
  '/demo-covers/education.svg',
  '/demo-covers/health.svg'
]
const fallbackCategories = [
  { id: 'fallback-food', name: '美食', fallback: true },
  { id: 'fallback-hotel', name: '酒店', fallback: true },
  { id: 'fallback-fun', name: '玩乐', fallback: true },
  { id: 'fallback-shop', name: '购物', fallback: true },
  { id: 'fallback-life', name: '生活', fallback: true },
  { id: 'fallback-sport', name: '运动', fallback: true },
  { id: 'fallback-study', name: '教育', fallback: true },
  { id: 'fallback-health', name: '健康', fallback: true }
]
const noteTabs = [
  { label: '推荐', value: 'recommend' },
  { label: '美食', value: 'food' },
  { label: '玩乐', value: 'fun' },
  { label: '探店', value: 'visit' },
  { label: '攻略', value: 'guide' }
]
const displayCategories = ref([])

onMounted(async () => {
  initCityName()
  try {
    const res = await getCategoriesApi()
    categories.value = res.data?.slice(0, 8) || []
  } catch { /* ignore */ }
  displayCategories.value = buildDisplayCategories(categories.value)
  loadFeed()
})

function openSearchPage() {
  router.push('/search')
}

function initCityName() {
  if (!navigator.geolocation) {
    cityName.value = defaultCityName
    return
  }
  navigator.geolocation.getCurrentPosition(
    async (position) => {
      try {
        cityName.value = await resolveCityName(position.coords.latitude, position.coords.longitude)
      } catch {
        cityName.value = defaultCityName
      }
    },
    () => {
      cityName.value = defaultCityName
    },
    {
      enableHighAccuracy: true,
      timeout: 8000,
      maximumAge: 300000
    }
  )
}

async function loadFeed() {
  if (loadingMore.value || finished.value) return
  const isFirst = page.value === 1
  if (isFirst) loading.value = true
  else loadingMore.value = true

  try {
    if (activeMerchantCat.value) {
      // 选了分类 → 加载商家列表
      const res = await request.get('/merchant', { params: { page: page.value, size: 10, categoryId: activeMerchantCat.value } })
      const data = res.data
      posts.value.push(...(data.records || []).map(m => ({
        id: m.id, _merchant: true, title: m.name, content: m.address,
        coverImage: m.coverImage, userName: m.categoryName, avgRating: m.avgRating,
        likeCount: 0, viewCount: 0, liked: false
      })))
      if (!data.records || data.records.length < 10) finished.value = true
    } else {
      // 推荐 → 加载笔记流
      const params = { page: page.value, size: 10 }
      if (activeNoteTab.value !== 'recommend') params.keyword = noteTabs.find(t => t.value === activeNoteTab.value)?.label
      const res = await request.get('/post', { params })
      posts.value.push(...(res.data.records || []))
      if (!res.data.records || res.data.records.length < 10) finished.value = true
    }
    page.value++
  } catch { errorToast('加载失败') } finally {
    loading.value = loadingMore.value = refreshing.value = false
  }
}

function openMerchantList(category) {
  const query = { categoryName: category.name }
  if (category.id) query.categoryId = category.id
  router.push({
    path: '/merchants',
    query
  })
}

function selectNoteTab(tab) {
  activeMerchantCat.value = null
  activeNoteTab.value = tab
  page.value = 1; posts.value = []; finished.value = false
  loadFeed()
}

function onRefresh() { refreshing.value = true; page.value = 1; posts.value = []; finished.value = false; loadFeed() }

function buildDisplayCategories(list) {
  const source = list.length ? list : fallbackCategories
  return source.slice(0, 8).map((item, index) => ({ ...item, _index: index }))
}

function categoryImage(category, index) {
  return category.icon || categoryImages[index % categoryImages.length]
}
</script>

<style scoped>
.page { background:#f7f8fa; min-height:100vh; }
.top-bar { display:flex; align-items:center; gap:10px; padding:10px 12px 8px; background:#fff; }
.city-btn { flex:0 0 auto; max-width:82px; height:34px; border:0; padding:0 4px; background:transparent; color:#323233; display:flex; align-items:center; justify-content:center; gap:3px; font-size:14px; font-weight:600; cursor:pointer; }
.city-btn span { min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.city-btn .van-icon { flex:0 0 auto; color:#1989fa; font-size:17px; }
.home-search { flex:1; }
.category-grid { display:grid; grid-template-columns: repeat(4, 1fr); gap: 12px 8px; padding: 12px 16px 10px; background:#fff; border-top:1px solid #f0f0f0; }
.category-tile { min-width:0; border:0; background:transparent; cursor:pointer; display:flex; flex-direction:column; align-items:center; gap:6px; color:#323233; font-size:12px; }
.category-tile img { width:46px; height:46px; border-radius:12px; object-fit:cover; box-shadow:0 4px 10px rgba(0,0,0,.08); }
.category-tile span { width:100%; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.category-tile.active span { color:#1989fa; font-weight:600; }
.category-tile.active img { outline:2px solid #1989fa; outline-offset:2px; }
.note-tabs { display:flex; gap:8px; padding:8px 16px 10px; background:#fff; overflow-x:auto; border-top:1px solid #f5f5f5; }
.note-tab { flex:0 0 auto; border:0; padding:5px 14px; border-radius:999px; background:#f7f8fa; color:#646566; font-size:13px; cursor:pointer; }
.note-tab.active { background:#1989fa; color:#fff; font-weight:600; }
.loading { text-align:center; padding:60px 0; }
.post-card { margin:12px 16px; padding:16px; background:#fff; border-radius:12px; }
.post-header { display:flex; align-items:center; gap:8px; margin-bottom:10px; }
.post-user { font-size:13px; color:#666; }
.post-title { font-size:16px; font-weight:600; margin-bottom:6px; }
.post-content { font-size:14px; color:#444; line-height:1.6; margin-bottom:10px; }
.post-cover { margin-bottom:10px; }
.merchant-cover-fallback-img { width:100%; height:160px; object-fit:cover; display:block; }
.post-cover-fallback-img { width:100%; height:180px; object-fit:cover; display:block; }
.post-footer { display:flex; align-items:center; gap:16px; font-size:12px; color:#999; }
.post-meta { display:flex; align-items:center; gap:3px; }
.post-meta.liked { color:#ee0a24 !important; }
.load-more { padding:12px 16px 30px; text-align:center; }
.finished-text { font-size:13px; color:#ccc; }
</style>
