<template>
  <div class="page">
    <!-- 顶栏 -->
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
      />
    </div>

    <!-- 热搜关键词 -->
    <div class="hot-words" v-if="hotKeywords.length > 0">
      <span class="hot-label">热搜：</span>
      <van-tag
        v-for="hw in hotKeywords"
        :key="hw.keyword"
        plain
        size="medium"
        type="warning"
        @click="clickHotWord(hw.keyword)"
      >{{ hw.keyword }}</van-tag>
    </div>

    <!-- 分类 + 排序 -->
    <div class="tabs-row">
      <div class="category-tabs">
        <van-tag
          :type="!activeCategory ? 'primary' : 'default'"
          size="medium"
          @click="selectCategory(null)"
        >全部</van-tag>
        <van-tag
          v-for="cat in categories"
          :key="cat.id"
          :type="activeCategory === cat.id ? 'primary' : 'default'"
          size="medium"
          @click="selectCategory(cat.id)"
        >{{ cat.name }}</van-tag>
      </div>
      <div class="sort-tabs">
        <span :class="{ active: sortBy === 'latest' }" @click="switchSort('latest')">最新</span>
        <span :class="{ active: sortBy === 'popular' }" @click="switchSort('popular')">最热</span>
      </div>
    </div>

    <!-- 商家列表 -->
    <van-pull-refresh v-model="refreshing" @refresh="onRefresh">
      <van-list
        v-model:loading="loading"
        :finished="finished"
        finished-text="没有更多了"
        @load="loadMore"
      >
        <van-cell
          v-for="item in merchants"
          :key="item.id"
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
              width="64"
              height="64"
              fit="cover"
              radius="6"
              style="margin-right:12px"
            />
          </template>
        </van-cell>
      </van-list>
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
  if (activeCategory.value === catId) return
  activeCategory.value = catId
  resetAndReload()
}

function switchSort(s) {
  if (sortBy.value === s) return
  sortBy.value = s
  resetAndReload()
}

function clickHotWord(word) {
  keyword.value = word
  // 记录搜索
  request.post('/search/record', { keyword: word }).catch(() => {})
  resetAndReload()
}

function handleSearch() {
  if (keyword.value) {
    request.post('/search/record', { keyword: keyword.value }).catch(() => {})
  }
  resetAndReload()
}

function resetAndReload() {
  page.value = 1
  merchants.value = []
  finished.value = false
  loadMerchants()
}

async function loadMerchants() {
  if (loading.value || finished.value) return
  loading.value = true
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

function loadMore() {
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

.tabs-row {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 8px 16px;
  background: #fff;
  border-top: 1px solid #f0f0f0;
}
.category-tabs {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
  flex: 1;
}
.sort-tabs {
  display: flex;
  gap: 8px;
  font-size: 13px;
  color: #999;
  padding-left: 8px;
  white-space: nowrap;
}
.sort-tabs span {
  cursor: pointer;
}
.sort-tabs span.active {
  color: #1989fa;
  font-weight: 600;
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
</style>
