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

    <!-- 分类标签 -->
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

const categories = ref([])
const merchants = ref([])
const activeCategory = ref(null)
const keyword = ref('')
const page = ref(1)
const loading = ref(false)
const finished = ref(false)
const refreshing = ref(false)
const defaultCover = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try {
    const res = await getCategoriesApi()
    categories.value = res.data
  } catch { /* 分类加载失败不影响列表 */ }
  loadMerchants()
})

function selectCategory(catId) {
  if (activeCategory.value === catId) return
  activeCategory.value = catId
  resetAndReload()
}

function handleSearch() {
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
      keyword: keyword.value || undefined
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

.category-tabs {
  padding: 10px 16px;
  background: #fff;
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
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
