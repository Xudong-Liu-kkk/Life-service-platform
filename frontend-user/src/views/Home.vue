<template>
  <div class="page">
    <van-nav-bar title="生活服务" fixed>
      <template #right>
        <van-icon name="user-o" size="20" @click="$router.push('/profile')" />
      </template>
    </van-nav-bar>

    <!-- 搜索栏 -->
    <div class="search-bar">
      <van-search
        v-model="keyword"
        placeholder="搜索商家名称或地址"
        shape="round"
        @search="handleSearch"
        @clear="handleClear"
      />
    </div>

    <!-- 热搜 -->
    <div class="hot-words" v-if="hotKeywords.length">
      <span class="hot-label">热搜：</span>
      <van-tag
        v-for="hw in hotKeywords" :key="hw.keyword"
        plain size="medium" type="warning"
        @click="clickHotWord(hw.keyword)"
      >{{ hw.keyword }}</van-tag>
    </div>

    <!-- 分类 -->
    <div class="category-tabs">
      <van-tag :type="!activeCategory ? 'primary' : 'default'" size="medium" @click="selectCategory(null)">全部</van-tag>
      <van-tag
        v-for="cat in categories" :key="cat.id"
        :type="activeCategory === cat.id ? 'primary' : 'default'"
        size="medium" @click="selectCategory(cat.id)"
      >{{ cat.name }}</van-tag>
    </div>

    <!-- 排序栏 -->
    <div class="sort-bar">
      <span :class="{ active: sortBy === 'latest' }" @click="switchSort('latest')">最新</span>
      <span :class="{ active: sortBy === 'popular' }" @click="switchSort('popular')">最热</span>
    </div>

    <!-- 商家列表 -->
    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <div v-if="loading && merchants.length === 0" class="loading-wrap">
        <van-loading size="24" />
        <p>加载中...</p>
      </div>

      <div v-else-if="!loading && merchants.length === 0" class="empty-wrap">
        <van-empty description="暂无商家" />
      </div>

      <van-cell
        v-else
        v-for="item in merchants" :key="item.id"
        @click="$router.push(`/merchant/${item.id}`)"
      >
        <template #title>
          <span class="merchant-name">{{ item.name }}</span>
          <van-tag type="warning" size="mini" style="margin-left:6px">{{ item.categoryName }}</van-tag>
        </template>
        <template #label>
          <div class="merchant-info">
            <span>{{ item.address }}</span>
          </div>
        </template>
        <template #icon>
          <van-image
            :src="item.coverImage || defaultCover"
            width="64" height="64" fit="cover" radius="6"
            style="margin-right:12px"
          />
        </template>
      </van-cell>

      <!-- 加载更多 -->
      <div class="load-more" v-if="merchants.length > 0">
        <van-button
          v-if="!finished"
          type="default" size="small" block :loading="loadingMore"
          @click="loadMerchants"
        >加载更多</van-button>
        <p v-else class="finished-text">— 没有更多了 —</p>
      </div>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { showToast } from 'vant'
import { getCategoriesApi, getMerchantListApi } from '../api/merchant'
import request from '../api/request'

const categories = ref([])
const merchants = ref([])
const hotKeywords = ref([])
const activeCategory = ref(null)
const keyword = ref('')
const sortBy = ref('latest')
const page = ref(1)
const loading = ref(false)
const loadingMore = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const defaultCover = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try {
    const catRes = await getCategoriesApi()
    categories.value = catRes.data
  } catch { /* ignore */ }
  try {
    const hotRes = await request.get('/search/hot-keywords', { params: { limit: 8 } })
    hotKeywords.value = hotRes.data
  } catch { /* ignore */ }
  loadMerchants()
})

function selectCategory(catId) {
  activeCategory.value = catId
  resetAndLoad()
}

function switchSort(s) {
  sortBy.value = s
  resetAndLoad()
}

function clickHotWord(word) {
  keyword.value = word
  request.post('/search/record', { keyword: word }).catch(() => {})
  resetAndLoad()
}

function handleSearch() {
  if (keyword.value) {
    request.post('/search/record', { keyword: keyword.value }).catch(() => {})
  }
  resetAndLoad()
}

function handleClear() {
  keyword.value = ''
  resetAndLoad()
}

function resetAndLoad() {
  page.value = 1
  merchants.value = []
  finished.value = false
  loadMerchants()
}

async function loadMerchants() {
  if (loadingMore.value || finished.value) return
  // 首次加载用 loading（全屏loading），后续用 loadingMore（按钮loading）
  const isFirst = page.value === 1
  if (isFirst) loading.value = true
  else loadingMore.value = true

  try {
    const res = await getMerchantListApi({
      page: page.value,
      size: 10,
      categoryId: activeCategory.value || undefined,
      keyword: keyword.value || undefined,
      sortBy: sortBy.value
    })
    const data = res.data
    merchants.value.push(...data.records)
    if (data.records.length < 10 || page.value >= data.pages) {
      finished.value = true
    }
    page.value++
  } catch {
    showToast('加载失败')
  } finally {
    loading.value = false
    loadingMore.value = false
    refreshing.value = false
  }
}

function onRefresh() {
  refreshing.value = true
  page.value = 1
  merchants.value = []
  finished.value = false
  loadMerchants()
}
</script>

<style scoped>
.page {
  background: #f7f8fa;
  min-height: 100vh;
  padding-top: 46px;
}
.search-bar {
  background: #fff;
  padding: 0 16px;
}
.hot-words {
  padding: 8px 16px 12px;
  background: #fff;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  align-items: center;
}
.hot-label {
  font-size: 13px;
  color: #ee0a24;
  font-weight: 500;
}
.category-tabs {
  padding: 8px 16px;
  background: #fff;
  border-top: 1px solid #f0f0f0;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}
.sort-bar {
  padding: 6px 20px;
  background: #fff;
  display: flex;
  gap: 16px;
  font-size: 13px;
  color: #999;
  border-top: 1px solid #f0f0f0;
}
.sort-bar span {
  cursor: pointer;
}
.sort-bar span.active {
  color: #1989fa;
  font-weight: 600;
}
.loading-wrap {
  text-align: center;
  padding: 60px 0;
  color: #999;
}
.loading-wrap p {
  margin-top: 12px;
  font-size: 14px;
}
.empty-wrap {
  padding-top: 40px;
}
.merchant-name {
  font-size: 15px;
  font-weight: 500;
}
.merchant-info {
  margin-top: 4px;
  font-size: 12px;
  color: #999;
}
.load-more {
  padding: 16px;
  text-align: center;
}
.finished-text {
  font-size: 13px;
  color: #ccc;
}
</style>
