<template>
  <div class="page">
    <van-nav-bar title="搜索" left-text="返回" left-arrow @click-left="$router.back()" />

    <div class="search-box">
      <van-search
        v-model="keyword"
        :placeholder="searchPlaceholder"
        shape="round"
        autofocus
        show-action
        @focus="handleSearchFocus"
        @update:model-value="handleKeywordChange"
        @search="submitSearch"
        @cancel="$router.back()"
      />
      <div v-if="showSuggestionDropdown" class="suggestion-panel">
        <van-loading v-if="suggestionLoading" size="18" class="suggestion-loading" />
        <template v-else>
          <button
            v-for="item in merchantSuggestions"
            :key="item.id"
            type="button"
            class="suggestion-item"
            @click="useMerchantSuggestion(item)"
          >
            <van-image :src="displayMerchantCover(item)" width="42" height="42" fit="cover" radius="6">
              <template #error><img class="suggestion-fallback-img" :src="merchantCoverOf(item)" alt="商户" /></template>
            </van-image>
            <span class="suggestion-main">
              <strong v-html="merchantTitleHtml(item)"></strong>
              <small>{{ item.categoryName || '商户' }} · {{ item.address || item.desc || '暂无地址' }}</small>
            </span>
          </button>
        </template>
        <div v-if="!suggestionLoading && merchantSuggestions.length === 0" class="suggestion-empty">
          暂无匹配商户
        </div>
      </div>
    </div>

    <section v-if="hasResultKeyword" class="result-page">
      <div class="type-tabs">
        <button
          v-for="item in typeTabs"
          :key="item.value"
          type="button"
          :class="{ active: activeType === item.value }"
          @click="activeType = item.value"
        >
          {{ item.label }}
        </button>
      </div>

      <div v-if="activeType === 'merchant'" class="merchant-filter-panel">
        <div v-if="contextCategoryId" class="context-tip">
          <span>仅搜索 {{ contextCategoryName || '当前分类' }} 商户</span>
          <button type="button" @click="clearContextCategory">取消限定</button>
        </div>
        <div class="merchant-filter-bar">
          <button
            type="button"
            :class="{ active: activeCategoryId !== null }"
            :disabled="contextCategoryId || merchantCategories.length === 0"
            @click="showCategoryPicker = true"
          >
            {{ contextCategoryName || activeCategoryName || '分类' }}
          </button>
          <button type="button" :class="{ active: merchantSort === 'nearby' }" @click="changeMerchantSort('nearby')">附近</button>
          <button type="button" :class="{ active: merchantSort === 'rating' }" @click="changeMerchantSort('rating')">评分最高</button>
          <button type="button" :class="{ active: merchantSort === 'latest' }" @click="changeMerchantSort('latest')">最近入驻</button>
        </div>
      </div>

      <van-loading v-if="loading" size="22" class="loading" />

      <template v-else>
        <div v-if="activeType === 'merchant'" class="result-list">
          <article
            v-for="item in filteredMerchants"
            :key="item.id"
            class="merchant-card"
            @click="$router.push(`/merchant/${item.id}`)"
          >
            <van-image :src="displayMerchantCover(item)" width="96" height="96" fit="cover" radius="8">
              <template #error><img class="image-fallback-img" :src="merchantCoverOf(item)" alt="商户" /></template>
            </van-image>
            <div class="merchant-info">
              <div class="title-row">
                <h3 v-html="merchantTitleHtml(item)"></h3>
                <span class="rating">{{ formatRating(item.avgRating) }}分</span>
              </div>
              <div class="meta-row">
                <span>{{ item.categoryName || '商户' }}</span>
                <span>评价 {{ item.reviewCount || 0 }}</span>
              </div>
              <p class="address">{{ item.address || item.desc || item.description || '暂无地址' }}</p>
              <div class="bottom-row">
                <span v-if="distanceText(item)" class="distance">距你 {{ distanceText(item) }}</span>
                <span v-else-if="item.score" class="distance">匹配度 {{ item.score }}</span>
                <span v-else></span>
                <span class="hours">{{ item.businessHours || '营业时间待完善' }}</span>
              </div>
            </div>
          </article>
          <van-empty v-if="filteredMerchants.length === 0" image-size="72" description="没有匹配的商户" />
        </div>

        <div v-if="activeType === 'user'" class="result-list">
          <article
            v-for="item in users"
            :key="item.id"
            class="simple-card"
            @click="$router.push(`/user/${item.id}`)"
          >
            <van-image round :src="item.cover || defaultAvatar" width="48" height="48" fit="cover" />
            <div>
              <h3>{{ item.title }}</h3>
              <p>{{ item.desc }}</p>
            </div>
          </article>
          <van-empty v-if="users.length === 0" image-size="72" description="没有匹配的用户" />
        </div>

        <div v-if="activeType === 'post'" class="result-list">
          <article
            v-for="item in posts"
            :key="item.id"
            class="merchant-card"
            @click="$router.push(`/post/${item.id}`)"
          >
            <van-image :src="displayPostCover(item)" width="76" height="76" fit="cover" radius="8">
              <template #error><img class="post-fallback-img" :src="postFallbackImage(item)" alt="笔记" /></template>
            </van-image>
            <div class="merchant-main">
              <div class="merchant-title"><h3>{{ item.title }}</h3><span>笔记</span></div>
              <p>{{ brief(item.desc) }}</p>
              <div class="merchant-meta">
                <span><van-icon name="good-job-o" /> {{ item.likeCount || 0 }}</span>
                <span><van-icon name="eye-o" /> {{ item.viewCount || 0 }}</span>
              </div>
            </div>
          </article>
          <van-empty v-if="posts.length === 0" image-size="72" description="没有匹配的笔记" />
        </div>
      </template>
    </section>

    <section v-else class="search-home">
      <div v-if="historyKeywords.length" class="keyword-section">
        <div class="section-title">
          <span>历史搜索</span>
          <button type="button" @click="toggleDeleteMode">
            <van-icon :name="deleteMode ? 'success' : 'delete-o'" />
          </button>
        </div>
        <div class="keyword-chips">
          <span
            v-for="item in historyKeywords"
            :key="item"
            class="keyword-chip history-chip"
          >
            <button type="button" class="keyword-use" @click="useKeyword(item)">
              {{ item }}
            </button>
            <button
              v-if="deleteMode"
              type="button"
              class="keyword-remove"
              :aria-label="`删除历史搜索 ${item}`"
              @click.stop="removeHistory(item)"
            >
              <van-icon name="cross" />
            </button>
          </span>
        </div>
      </div>

      <div class="keyword-section">
        <div class="section-title"><span>热门搜索</span></div>
        <van-loading v-if="hotLoading" size="20" class="inline-loading" />
        <div v-else class="keyword-chips">
          <button
            v-for="item in hotKeywords"
            :key="item"
            type="button"
            class="keyword-chip"
            @click="useKeyword(item)"
          >
            {{ item }}
          </button>
        </div>
      </div>
    </section>

    <van-action-sheet v-model:show="showCategoryPicker" title="选择分类">
      <div class="category-sheet">
        <button type="button" :class="{ active: activeCategoryId === null }" @click="selectCategory(null)">全部分类</button>
        <button
          v-for="item in merchantCategories"
          :key="item.id"
          type="button"
          :class="{ active: activeCategoryId === item.id }"
          @click="selectCategory(item)"
        >
          {{ item.name }} <span>{{ item.count }}</span>
        </button>
      </div>
    </van-action-sheet>
  </div>
</template>

<script setup>
import { computed, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import request from '../api/request'
import { toast } from '../utils/toast'
import { displayMerchantCover, merchantCoverOf } from '../utils/merchantCovers'
import { displayPostCover, postFallbackImage } from '../utils/postImages'

const route = useRoute()
const router = useRouter()
const HISTORY_KEY = 'life_search_history'
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

const keyword = ref(route.query.q || '')
const resultKeyword = ref(route.query.q || '')
const contextCategoryId = ref(route.query.merchantCategoryId ? Number(route.query.merchantCategoryId) : null)
const contextCategoryName = ref(route.query.merchantCategoryName || '')
const merchants = ref([])
const users = ref([])
const posts = ref([])
const merchantCategories = ref([])
const merchantSuggestions = ref([])
const historyKeywords = ref(loadHistory())
const hotKeywords = ref([])
const loading = ref(false)
const hotLoading = ref(false)
const suggestionLoading = ref(false)
const showSuggestionDropdown = ref(false)
const deleteMode = ref(false)
const activeType = ref('merchant')
const merchantSort = ref('latest')
const activeCategoryId = ref(null)
const activeCategoryName = ref('')
const showCategoryPicker = ref(false)
const location = ref(null)
let suggestTimer = null

const typeTabs = [
  { label: '商户', value: 'merchant' },
  { label: '用户', value: 'user' },
  { label: '笔记', value: 'post' }
]
const hasResultKeyword = computed(() => resultKeyword.value.trim().length > 0)
const searchPlaceholder = computed(() => {
  if (contextCategoryName.value) return `搜索${contextCategoryName.value}商户 / 用户 / 笔记`
  return '搜索商户 / 用户 / 笔记'
})
const filteredMerchants = computed(() => {
  let list = merchants.value
  if (!contextCategoryId.value && activeCategoryId.value !== null) {
    list = list.filter(item => item.categoryId === activeCategoryId.value)
  }
  if (merchantSort.value === 'nearby' && location.value && !list.some(item => item.distanceKm != null)) {
    return [...list].sort((a, b) => distanceOf(a) - distanceOf(b))
  }
  return list
})

function handleKeywordChange() {
  const normalized = keyword.value.trim()
  deleteMode.value = false
  activeCategoryId.value = null
  activeCategoryName.value = ''
  if (suggestTimer) window.clearTimeout(suggestTimer)
  if (!normalized) {
    clearResults()
    clearSuggestions()
    resultKeyword.value = ''
    historyKeywords.value = loadHistory()
    return
  }
  showSuggestionDropdown.value = true
  suggestTimer = window.setTimeout(() => loadMerchantSuggestions(normalized), 180)
}

function handleSearchFocus() {
  const normalized = keyword.value.trim()
  if (normalized) {
    showSuggestionDropdown.value = true
    loadMerchantSuggestions(normalized)
  }
}

async function loadResults(value) {
  clearSuggestions()
  resultKeyword.value = value
  loading.value = true
  try {
    const res = await request.get('/search/all', {
      params: {
        keyword: value,
        size: 30,
        merchantCategoryId: contextCategoryId.value || undefined,
        sortBy: merchantSort.value,
        lat: location.value?.lat,
        lng: location.value?.lng
      }
    })
    const data = res.data || {}
    merchants.value = data.merchants || []
    users.value = data.users || []
    posts.value = data.posts || []
    merchantCategories.value = data.merchantCategories || []
  } catch {
    clearResults()
  } finally {
    loading.value = false
  }
}

async function loadMerchantSuggestions(value) {
  const normalized = value.trim()
  if (!normalized) {
    clearSuggestions()
    return
  }
  suggestionLoading.value = true
  try {
    const res = await request.get('/search/merchant-suggestions', {
      params: {
        keyword: normalized,
        limit: 8,
        merchantCategoryId: contextCategoryId.value || undefined
      }
    })
    if (keyword.value.trim() === normalized) {
      merchantSuggestions.value = res.data || []
      showSuggestionDropdown.value = true
    }
  } catch {
    merchantSuggestions.value = []
  } finally {
    suggestionLoading.value = false
  }
}

function submitSearch() {
  const normalized = keyword.value.trim()
  if (!normalized) return
  saveHistory(normalized)
  request.post('/search/record', { keyword: normalized }).catch(() => {})
  loadResults(normalized)
}

function useMerchantSuggestion(item) {
  const value = String(item.title || item.name || '').trim()
  if (!value) return
  keyword.value = value
  submitSearch()
}

function useKeyword(value) {
  keyword.value = value
  saveHistory(value)
  request.post('/search/record', { keyword: value }).catch(() => {})
  loadResults(value)
}

async function changeMerchantSort(value) {
  if (value === 'nearby' && !location.value) {
    await initLocation()
  }
  merchantSort.value = value
  if (resultKeyword.value.trim()) {
    await loadResults(resultKeyword.value.trim())
  }
  if (value === 'nearby' && location.value && !merchants.value.some(hasLocation)) {
    toast('当前结果暂无商户位置数据')
  }
}

async function initLocation() {
  if (!navigator.geolocation) {
    toast('当前浏览器不支持定位')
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

function selectCategory(item) {
  if (contextCategoryId.value) return
  activeCategoryId.value = item?.id ?? null
  activeCategoryName.value = item?.name || ''
  showCategoryPicker.value = false
}

function clearContextCategory() {
  contextCategoryId.value = null
  contextCategoryName.value = ''
  activeCategoryId.value = null
  activeCategoryName.value = ''
  if (resultKeyword.value.trim()) loadResults(resultKeyword.value.trim())
}

function clearResults() {
  resultKeyword.value = ''
  merchants.value = []
  users.value = []
  posts.value = []
  merchantCategories.value = []
}

function clearSuggestions() {
  merchantSuggestions.value = []
  showSuggestionDropdown.value = false
  suggestionLoading.value = false
}

function toggleDeleteMode() {
  deleteMode.value = !deleteMode.value
}

function loadHistory() {
  try {
    const raw = localStorage.getItem(HISTORY_KEY)
    const list = raw ? JSON.parse(raw) : []
    return Array.isArray(list) ? list.filter(Boolean).slice(0, 8) : []
  } catch {
    return []
  }
}

function saveHistory(value) {
  if (!value) return
  const next = [value, ...loadHistory().filter(item => item !== value)].slice(0, 8)
  localStorage.setItem(HISTORY_KEY, JSON.stringify(next))
  historyKeywords.value = next
}

function removeHistory(value) {
  const next = loadHistory().filter(item => item !== value)
  if (next.length) localStorage.setItem(HISTORY_KEY, JSON.stringify(next))
  else localStorage.removeItem(HISTORY_KEY)
  historyKeywords.value = next
  if (!next.length) deleteMode.value = false
}

async function loadHotKeywords() {
  hotLoading.value = true
  try {
    const res = await request.get('/search/hot-keywords', { params: { limit: 10 } })
    hotKeywords.value = (res.data || []).map(item => item.keyword).filter(Boolean)
  } catch {
    hotKeywords.value = []
  } finally {
    hotLoading.value = false
  }
}

function brief(value) {
  if (!value) return ''
  return value.length > 68 ? `${value.substring(0, 68)}...` : value
}

function hasLocation(item) {
  return item.latitude != null && item.longitude != null
}

function distanceOf(item) {
  if (!location.value || !hasLocation(item)) return 999999
  const lat1 = Number(location.value.lat)
  const lng1 = Number(location.value.lng)
  const lat2 = Number(item.latitude)
  const lng2 = Number(item.longitude)
  const earthRadiusKm = 6371.0088
  const dLat = toRadians(lat2 - lat1)
  const dLng = toRadians(lng2 - lng1)
  const a = Math.sin(dLat / 2) ** 2
    + Math.cos(toRadians(lat1)) * Math.cos(toRadians(lat2)) * Math.sin(dLng / 2) ** 2
  return earthRadiusKm * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

function distanceText(item) {
  if (item.distanceKm != null) {
    return formatDistance(item.distanceKm)
  }
  if (merchantSort.value !== 'nearby' || !location.value || !hasLocation(item)) {
    return ''
  }
  return formatDistance(distanceOf(item))
}

function formatDistance(value) {
  const distance = Number(value || 0)
  if (distance <= 0) return ''
  if (distance < 1) return `${Math.round(distance * 1000)}m`
  return `${distance.toFixed(1)}km`
}

function formatRating(value) {
  return Number(value || 0).toFixed(1)
}

function toRadians(value) {
  return value * Math.PI / 180
}

function merchantTitleHtml(item) {
  const raw = item.highlightTitle || item.title || ''
  const tokenized = String(raw)
    .replaceAll('<mark>', '[[MARK_START]]')
    .replaceAll('</mark>', '[[MARK_END]]')
  return escapeHtml(tokenized)
    .replaceAll('[[MARK_START]]', '<mark>')
    .replaceAll('[[MARK_END]]', '</mark>')
}

function escapeHtml(value) {
  return String(value)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;')
}

loadHotKeywords()
if (hasResultKeyword.value) loadResults(resultKeyword.value.trim())
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.search-box { position:relative; z-index:2; background:#fff; }
.suggestion-panel { position:absolute; left:12px; right:12px; top:56px; max-height:360px; overflow:auto; padding:6px; background:#fff; border-radius:8px; box-shadow:0 8px 24px rgba(0,0,0,.12); }
.suggestion-item { width:100%; border:0; background:#fff; display:flex; align-items:center; gap:10px; padding:8px; border-radius:8px; text-align:left; }
.suggestion-item:active { background:#f7f8fa; }
.suggestion-fallback-img { width:42px; height:42px; object-fit:cover; display:block; }
.suggestion-main { flex:1; min-width:0; display:flex; flex-direction:column; gap:4px; }
.suggestion-main strong { color:#323233; font-size:14px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.suggestion-main small { color:#969799; font-size:12px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.suggestion-main :deep(mark) { padding:0 1px; background:#fff1a6; color:#d46b08; border-radius:2px; }
.suggestion-empty,
.suggestion-loading { text-align:center; padding:16px 0; color:#969799; font-size:13px; }
.search-home,
.result-page { padding:12px 16px 24px; }
.type-tabs { display:flex; gap:22px; padding:2px 2px 10px; margin-bottom:8px; border-bottom:1px solid #ebedf0; background:#f7f8fa; }
.type-tabs button { position:relative; flex:0 0 auto; border:0; padding:7px 0; background:transparent; color:#646566; font-size:15px; font-weight:600; }
.type-tabs button.active { color:#1989fa; }
.type-tabs button.active::after { content:''; position:absolute; left:50%; bottom:-10px; width:24px; height:3px; border-radius:999px; background:#1989fa; transform:translateX(-50%); }
.merchant-filter-panel { margin:0 -16px 10px; padding:8px 16px 10px; background:#fff; border-bottom:1px solid #f0f0f0; box-shadow:0 2px 8px rgba(0,0,0,.03); }
.merchant-filter-bar { display:flex; gap:8px; overflow-x:auto; }
.merchant-filter-bar button { flex:0 0 auto; border:0; border-radius:999px; padding:6px 12px; background:#f7f8fa; color:#646566; font-size:13px; }
.merchant-filter-bar button.active { background:#1989fa; color:#fff; font-weight:600; }
.merchant-filter-bar button:disabled { color:#c8c9cc; background:#f2f3f5; }
.context-tip { display:flex; align-items:center; justify-content:space-between; gap:10px; margin-bottom:8px; color:#646566; font-size:12px; }
.context-tip span { min-width:0; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.context-tip button { flex:0 0 auto; border:0; background:transparent; color:#1989fa; font-size:12px; }
.keyword-section { margin-bottom:20px; }
.section-title { display:flex; align-items:center; justify-content:space-between; margin-bottom:10px; color:#323233; font-size:15px; font-weight:600; }
.section-title button { width:30px; height:30px; border:0; border-radius:50%; background:#f2f3f5; color:#646566; display:inline-flex; align-items:center; justify-content:center; }
.keyword-chips { display:flex; flex-wrap:wrap; gap:10px; }
.keyword-chip { max-width:100%; border:0; border-radius:999px; padding:7px 12px; background:#fff; color:#323233; font-size:13px; display:inline-flex; align-items:center; gap:4px; box-shadow:0 2px 8px rgba(0,0,0,.04); }
.history-chip { padding:0; overflow:hidden; background:#fff; }
.keyword-use { min-width:0; border:0; background:transparent; color:inherit; padding:7px 10px 7px 12px; font-size:13px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.keyword-remove { flex:0 0 auto; width:28px; align-self:stretch; border:0; background:#fff2f0; color:#ee0a24; display:inline-flex; align-items:center; justify-content:center; }
.result-list { padding-top:2px; }
.merchant-card,
.simple-card { display:flex; align-items:center; gap:12px; padding:12px; margin-bottom:10px; background:#fff; border-radius:8px; }
.image-fallback-img { width:96px; height:96px; object-fit:cover; display:block; }
.post-fallback-img { width:76px; height:76px; object-fit:cover; display:block; }
.merchant-info { flex:1; min-width:0; display:flex; flex-direction:column; align-self:stretch; }
.title-row { display:flex; align-items:flex-start; justify-content:space-between; gap:8px; margin-bottom:6px; }
.title-row h3 { flex:1; min-width:0; font-size:16px; line-height:1.3; color:#323233; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.title-row :deep(mark) { padding:0 1px; background:#fff1a6; color:#d46b08; border-radius:2px; }
.rating { flex-shrink:0; font-size:13px; color:#f5a623; font-weight:600; }
.meta-row { display:flex; gap:8px; color:#969799; font-size:12px; margin-bottom:7px; }
.address { color:#646566; font-size:13px; line-height:1.45; margin-bottom:auto; overflow:hidden; display:-webkit-box; -webkit-line-clamp:2; -webkit-box-orient:vertical; }
.bottom-row { display:flex; justify-content:space-between; align-items:center; gap:8px; margin-top:8px; font-size:12px; }
.distance { color:#1989fa; font-weight:600; }
.hours { color:#969799; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.merchant-main { flex:1; min-width:0; }
.merchant-title { display:flex; align-items:center; justify-content:space-between; gap:8px; margin-bottom:6px; }
.merchant-title h3,
.simple-card h3 { flex:1; min-width:0; color:#323233; font-size:15px; font-weight:600; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.merchant-title span { flex-shrink:0; color:#1989fa; font-size:12px; }
.merchant-title :deep(mark) { padding:0 1px; background:#fff1a6; color:#d46b08; border-radius:2px; }
.merchant-main p,
.simple-card p { color:#969799; font-size:13px; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.merchant-meta { display:flex; gap:10px; margin-top:8px; color:#969799; font-size:12px; }
.merchant-meta span { display:inline-flex; align-items:center; gap:3px; }
.simple-card > div { flex:1; min-width:0; }
.loading,
.inline-loading { text-align:center; padding:28px 0; }
.category-sheet { display:grid; gap:10px; padding:12px 16px 22px; }
.category-sheet button { border:0; border-radius:8px; padding:12px 14px; background:#f7f8fa; color:#323233; text-align:left; font-size:14px; display:flex; justify-content:space-between; }
.category-sheet button.active { background:#e8f3ff; color:#1989fa; font-weight:600; }
.category-sheet span { color:#969799; font-size:12px; }
</style>
