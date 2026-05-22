<template>
  <div class="page">
    <van-sticky>
      <div class="top-bar">
        <van-search
          :model-value="categoryName || ''"
          :placeholder="`搜索${categoryName || '商户'}`"
          shape="round"
          show-action
          readonly
          @focus="openSearchPage"
          @click-input="openSearchPage"
          @search="openSearchPage"
          @cancel="$router.back()"
        />
      </div>
      <div class="sort-tabs">
        <button
          v-for="item in sortTabs"
          :key="item.value"
          type="button"
          :class="{ active: sortBy === item.value }"
          @click="changeSort(item.value)"
        >
          {{ item.label }}
        </button>
      </div>
    </van-sticky>

    <van-pull-refresh v-model="refreshing" @refresh="reload">
      <van-loading v-if="loading" size="24" class="loading" />
      <van-empty v-else-if="merchants.length === 0" description="暂无商户" />

      <div v-else class="merchant-list">
        <div
          v-for="item in merchants"
          :key="item.id"
          class="merchant-card"
          @click="$router.push(`/merchant/${item.id}`)"
        >
          <van-image :src="displayMerchantCover(item)" width="96" height="96" fit="cover" radius="8">
            <template #error><img class="image-fallback-img" :src="merchantCoverOf(item)" alt="商户" /></template>
          </van-image>
          <div class="merchant-info">
            <div class="title-row">
              <h3>{{ item.name }}</h3>
              <span class="rating">{{ formatRating(item.avgRating) }}分</span>
            </div>
            <div class="meta-row">
              <span>{{ item.categoryName || '商户' }}</span>
              <span>评价 {{ item.reviewCount || 0 }}</span>
            </div>
            <p class="address">{{ item.address || item.description || '暂无地址' }}</p>
            <div class="bottom-row">
              <span v-if="item.distanceKm != null" class="distance">距你 {{ formatDistance(item.distanceKm) }}</span>
              <span v-else></span>
              <span class="hours">{{ item.businessHours || '营业时间待完善' }}</span>
            </div>
          </div>
        </div>

        <div class="load-more">
          <van-button v-if="!finished" type="default" size="small" block :loading="loadingMore" @click="loadMerchants">加载更多</van-button>
          <p v-else class="finished-text">没有更多了</p>
        </div>
      </div>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMerchantListApi } from '../api/merchant'
import { errorToast, toast } from '../utils/toast'
import { displayMerchantCover, merchantCoverOf } from '../utils/merchantCovers'

const route = useRoute()
const router = useRouter()
const categoryId = route.query.categoryId || ''
const categoryName = route.query.categoryName || ''
const sortBy = ref('nearby')
const page = ref(1)
const merchants = ref([])
const loading = ref(false)
const loadingMore = ref(false)
const refreshing = ref(false)
const finished = ref(false)
const location = ref(null)

const sortTabs = [
  { label: '附近', value: 'nearby' },
  { label: '评分最高', value: 'rating' },
  { label: '最新入驻', value: 'latest' }
]

onMounted(async () => {
  await initLocation()
  loadMerchants()
})

async function initLocation() {
  if (!navigator.geolocation) {
    return
  }
  try {
    const position = await new Promise((resolve, reject) => {
      navigator.geolocation.getCurrentPosition(resolve, reject, {
        enableHighAccuracy: true,
        timeout: 5000,
        maximumAge: 60000
      })
    })
    location.value = {
      lat: position.coords.latitude,
      lng: position.coords.longitude
    }
  } catch {
    toast('开启定位后可查看附近商户')
  }
}

async function loadMerchants() {
  if (loadingMore.value || finished.value) return
  const firstPage = page.value === 1
  if (firstPage) loading.value = true
  else loadingMore.value = true

  try {
    const params = {
      page: page.value,
      size: 10,
      sortBy: sortBy.value,
      categoryId: categoryId || undefined
    }
    if (sortBy.value === 'nearby' && location.value) {
      params.lat = location.value.lat
      params.lng = location.value.lng
      params.radiusKm = 10
    }
    const res = await getMerchantListApi(params)
    const data = res.data || {}
    const records = data.records || []
    merchants.value.push(...records)
    if (records.length < 10) finished.value = true
    page.value += 1
  } catch (err) {
    errorToast(err, '商户加载失败')
  } finally {
    loading.value = false
    loadingMore.value = false
    refreshing.value = false
  }
}

function openSearchPage() {
  const query = {}
  if (categoryId) query.merchantCategoryId = categoryId
  if (categoryName) query.merchantCategoryName = categoryName
  router.push({ path: '/search', query })
}

function reload() {
  page.value = 1
  merchants.value = []
  finished.value = false
  loadMerchants()
}

async function changeSort(value) {
  if (value === 'nearby' && !location.value) {
    await initLocation()
  }
  sortBy.value = value
  reload()
}

function formatRating(value) {
  return Number(value || 0).toFixed(1)
}

function formatDistance(value) {
  const distance = Number(value || 0)
  if (distance < 1) return `${Math.round(distance * 1000)}m`
  return `${distance.toFixed(1)}km`
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.top-bar { background:#fff; }
.sort-tabs { display:flex; gap:8px; padding:8px 16px 10px; background:#fff; border-top:1px solid #f5f5f5; overflow-x:auto; }
.sort-tabs button { border:0; padding:6px 14px; border-radius:999px; background:#f7f8fa; color:#646566; font-size:13px; }
.sort-tabs button.active { background:#1989fa; color:#fff; font-weight:600; }
.loading { text-align:center; padding:60px 0; }
.merchant-list { padding:10px 12px 24px; }
.merchant-card { display:flex; gap:12px; padding:12px; margin-bottom:10px; background:#fff; border-radius:8px; box-shadow:0 2px 10px rgba(0,0,0,.03); }
.image-fallback-img { width:96px; height:96px; object-fit:cover; display:block; }
.merchant-info { flex:1; min-width:0; display:flex; flex-direction:column; }
.title-row { display:flex; align-items:flex-start; justify-content:space-between; gap:8px; margin-bottom:6px; }
.title-row h3 { flex:1; min-width:0; font-size:16px; line-height:1.3; color:#323233; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.rating { flex-shrink:0; font-size:13px; color:#f5a623; font-weight:600; }
.meta-row { display:flex; gap:8px; color:#969799; font-size:12px; margin-bottom:7px; }
.address { color:#646566; font-size:13px; line-height:1.45; margin-bottom:auto; overflow:hidden; display:-webkit-box; -webkit-line-clamp:2; -webkit-box-orient:vertical; }
.bottom-row { display:flex; justify-content:space-between; align-items:center; gap:8px; margin-top:8px; font-size:12px; }
.distance { color:#1989fa; font-weight:600; }
.hours { color:#969799; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.load-more { padding:8px 4px 28px; text-align:center; }
.finished-text { color:#c8c9cc; font-size:13px; }
</style>
