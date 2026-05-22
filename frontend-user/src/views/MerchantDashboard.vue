<template>
  <div class="page">
    <van-nav-bar :title="title" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />
    <template v-else>
      <section class="summary">
        <div class="summary-title">
          <div>
            <h2>{{ dashboard.merchantName || merchantName || '商家工作台' }}</h2>
            <p>今日经营概览</p>
          </div>
          <van-tag type="success" round>经营中</van-tag>
        </div>
        <div class="metric-grid">
          <div class="metric">
            <span>今日订单</span>
            <strong>{{ dashboard.todayOrderCount || 0 }}</strong>
          </div>
          <div class="metric">
            <span>待核销</span>
            <strong>{{ dashboard.pendingVerifyCount || 0 }}</strong>
          </div>
          <div class="metric">
            <span>今日收入</span>
            <strong>&yen;{{ money(dashboard.todayIncome) }}</strong>
          </div>
          <div class="metric">
            <span>平均评分</span>
            <strong>{{ ratingText }}</strong>
          </div>
        </div>
      </section>

      <section class="quick-actions">
        <van-grid :column-num="4" :border="false">
          <van-grid-item icon="orders-o" text="订单" @click="goOrders" />
          <van-grid-item icon="scan" text="核销" @click="goOrders" />
          <van-grid-item icon="shop-o" text="套餐" @click="goPackages" />
          <van-grid-item icon="coupon-o" text="优惠券" @click="goCoupons" />
        </van-grid>
      </section>

      <section class="panel">
        <div class="panel-head">
          <h3>经营指标</h3>
          <span>{{ dashboard.packageCount || 0 }} 个套餐</span>
        </div>
        <div class="indicator-row">
          <div>
            <strong>{{ dashboard.activePackageCount || 0 }}</strong>
            <span>上架套餐</span>
          </div>
          <div>
            <strong>{{ dashboard.totalSoldCount || 0 }}</strong>
            <span>累计销量</span>
          </div>
          <div>
            <strong>{{ dashboard.reviewCount || 0 }}</strong>
            <span>评价数</span>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <h3>套餐销量排行</h3>
          <span>Top {{ topPackages.length }}</span>
        </div>
        <van-empty v-if="topPackages.length === 0" image-size="70" description="暂无套餐销量" />
        <div v-else class="package-rank">
          <div v-for="(item, index) in topPackages" :key="item.id" class="rank-item">
            <span class="rank">{{ index + 1 }}</span>
            <div class="rank-main">
              <strong>{{ item.title }}</strong>
              <p>&yen;{{ money(item.salePrice) }} · 库存 {{ item.stock || 0 }}</p>
            </div>
            <span class="sold">已售 {{ item.soldCount || 0 }}</span>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <h3>最近订单</h3>
          <button type="button" @click="goOrders">全部</button>
        </div>
        <van-empty v-if="recentOrders.length === 0" image-size="70" description="暂无订单" />
        <div v-else class="order-list">
          <div v-for="order in recentOrders" :key="order.id" class="order-item">
            <div>
              <strong>{{ order.packageTitle || '团购订单' }}</strong>
              <p>{{ formatTime(order.createdAt) }}</p>
            </div>
            <div class="order-side">
              <span :class="['status', statusClass(order.status)]">{{ order.statusText || statusText(order.status) }}</span>
              <em>&yen;{{ money(order.payAmount) }}</em>
            </div>
          </div>
        </div>
      </section>

      <section class="panel">
        <div class="panel-head">
          <h3>最近评价</h3>
          <span>{{ dashboard.reviewCount || 0 }} 条评价</span>
        </div>
        <van-empty v-if="latestReviews.length === 0" image-size="70" description="暂无评价" />
        <div v-else class="review-list">
          <div v-for="review in latestReviews" :key="review.id" class="review-item">
            <div class="review-head">
              <strong>{{ review.userName || '用户' }}</strong>
              <van-rate :model-value="review.rating || 0" size="14" color="#ffb000" void-icon="star" readonly />
            </div>
            <p>{{ review.content || '这位用户没有留下文字评价' }}</p>
          </div>
        </div>
      </section>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getMerchantDashboardApi } from '../api/merchant'
import { errorToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const merchantId = Number(route.query.merchantId)
const merchantName = computed(() => route.query.name ? String(route.query.name) : '')
const title = computed(() => merchantName.value ? `${merchantName.value}工作台` : '商家工作台')
const loading = ref(false)
const dashboard = ref({})

const topPackages = computed(() => dashboard.value.topPackages || [])
const recentOrders = computed(() => dashboard.value.recentOrders || [])
const latestReviews = computed(() => dashboard.value.latestReviews || [])
const ratingText = computed(() => Number(dashboard.value.avgRating || 0).toFixed(1))

onMounted(loadDashboard)

async function loadDashboard() {
  if (!merchantId) return
  loading.value = true
  try {
    const res = await getMerchantDashboardApi(merchantId)
    dashboard.value = res.data || {}
  } catch (err) {
    errorToast(err, '经营数据加载失败')
  } finally {
    loading.value = false
  }
}

function goOrders() {
  router.push(`/merchant/orders?merchantId=${merchantId}&name=${encodeURIComponent(dashboard.value.merchantName || merchantName.value)}`)
}

function goPackages() {
  router.push(`/package/manage?merchantId=${merchantId}`)
}

function goCoupons() {
  router.push(`/coupon/manage?merchantId=${merchantId}`)
}

function statusText(status) {
  return ({ 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款', 4: '已使用' })[status] || '未知'
}

function statusClass(status) {
  return status === 1 ? 'paid' : status === 4 ? 'used' : status === 0 ? 'pending' : 'closed'
}

function money(value) {
  return Number(value || 0).toFixed(2)
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}
</script>

<style scoped>
.page { min-height: 100vh; background:#f7f8fa; padding-bottom:18px; }
.loading { display:block; text-align:center; padding:60px 0; }
.summary { margin:12px 16px; padding:16px; background:#fff; border-radius:8px; }
.summary-title { display:flex; justify-content:space-between; align-items:flex-start; gap:12px; margin-bottom:14px; }
.summary-title h2 { font-size:18px; line-height:1.4; color:#323233; }
.summary-title p { margin-top:3px; font-size:12px; color:#969799; }
.metric-grid { display:grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap:10px; }
.metric { min-height:76px; padding:12px; background:#f7f8fa; border-radius:8px; display:flex; flex-direction:column; justify-content:space-between; }
.metric span { font-size:12px; color:#646566; }
.metric strong { font-size:22px; color:#323233; }
.quick-actions { margin:12px 16px; background:#fff; border-radius:8px; overflow:hidden; }
.panel { margin:12px 16px; padding:14px; background:#fff; border-radius:8px; }
.panel-head { display:flex; justify-content:space-between; align-items:center; gap:12px; margin-bottom:12px; }
.panel-head h3 { font-size:16px; color:#323233; }
.panel-head span, .panel-head button { font-size:12px; color:#969799; background:none; border:0; padding:0; }
.indicator-row { display:grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap:10px; }
.indicator-row div { padding:10px; background:#f7f8fa; border-radius:8px; text-align:center; }
.indicator-row strong { display:block; font-size:20px; color:#323233; }
.indicator-row span { display:block; margin-top:3px; font-size:12px; color:#969799; }
.rank-item, .order-item { display:flex; align-items:center; gap:10px; padding:12px 0; border-top:1px solid #f2f3f5; }
.rank-item:first-child, .order-item:first-child { border-top:0; padding-top:0; }
.rank { width:22px; height:22px; border-radius:50%; background:#ee0a24; color:#fff; font-size:12px; display:flex; align-items:center; justify-content:center; flex-shrink:0; }
.rank-main, .order-item > div:first-child { flex:1; min-width:0; }
.rank-main strong, .order-item strong { display:block; font-size:14px; color:#323233; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
.rank-main p, .order-item p { margin-top:4px; font-size:12px; color:#969799; }
.sold { flex-shrink:0; font-size:12px; color:#ee0a24; }
.order-side { display:flex; flex-direction:column; align-items:flex-end; gap:5px; flex-shrink:0; }
.status { font-size:12px; padding:2px 7px; border-radius:10px; }
.status.pending { background:#fff7e6; color:#fa8c16; }
.status.paid { background:#f6ffed; color:#52c41a; }
.status.used { background:#e6fffb; color:#08979c; }
.status.closed { background:#f2f3f5; color:#969799; }
.order-side em { font-style:normal; font-size:13px; color:#ee0a24; font-weight:700; }
.review-item { padding:12px 0; border-top:1px solid #f2f3f5; }
.review-item:first-child { border-top:0; padding-top:0; }
.review-head { display:flex; justify-content:space-between; align-items:center; gap:10px; margin-bottom:6px; }
.review-head strong { font-size:14px; color:#323233; }
.review-item p { font-size:13px; line-height:1.5; color:#646566; }
</style>
