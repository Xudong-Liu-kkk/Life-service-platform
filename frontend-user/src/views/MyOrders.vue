<template>
  <div class="page">
    <van-nav-bar title="我的订单" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-tabs v-model:active="activeTab" sticky>
      <van-tab title="团购套餐" name="package">
        <van-tabs v-model:active="packageStatusFilter" type="card" class="status-tabs">
          <van-tab title="全部" name="all" />
          <van-tab title="待支付" name="0" />
          <van-tab title="已支付" name="1" />
          <van-tab title="已使用" name="4" />
          <van-tab title="退款/取消" name="closed" />
        </van-tabs>
        <van-loading v-if="packageLoading" size="24" class="loading" />
        <van-empty v-else-if="filteredPackageOrders.length === 0" description="还没有团购订单" />

        <div v-else class="order-list">
          <div v-for="o in filteredPackageOrders" :key="o.id" class="order-card" @click="goOrderDetail(o)">
            <div class="order-header">
              <h4>{{ o.packageTitle }}</h4>
              <span class="order-status" :class="statusClass(o.status)">{{ packageStatusMap[o.status] }}</span>
            </div>
            <p class="order-merchant">{{ o.merchantName }}</p>
            <div class="detail-lines">
              <div><span>套餐金额</span><strong>&yen;{{ money(o.packageAmount) }}</strong></div>
              <div v-if="Number(o.discountAmount || 0) > 0"><span>优惠抵扣</span><strong class="discount">-&yen;{{ money(o.discountAmount) }}</strong></div>
              <div><span>实付金额</span><strong class="order-price">&yen;{{ money(o.payAmount) }}</strong></div>
            </div>
            <div class="order-bottom">
              <span></span>
              <span class="order-time">{{ formatTime(o.createdAt) }}</span>
            </div>
            <div v-if="o.status === 1" class="verify-code">
              <span>到店出示核销码</span>
              <strong>{{ o.verifyCode || o.id }}</strong>
            </div>
            <div v-if="o.status === 0 || o.status === 1 || o.status === 4" class="order-actions">
              <van-button
                v-if="o.status === 0"
                size="small"
                plain
                :loading="operatingOrderId === o.id"
                @click.stop="cancelPackageOrder(o)"
              >
                取消订单
              </van-button>
              <van-button
                v-if="o.status === 0"
                size="small"
                type="primary"
                plain
                @click.stop="router.push(`/package/orders/${o.id}/pay`)"
              >
                去支付
              </van-button>
              <van-button
                v-if="o.status === 1"
                size="small"
                type="danger"
                plain
                :loading="operatingOrderId === o.id"
                @click.stop="cancelPackageOrder(o)"
              >
                申请退款
              </van-button>
              <van-button
                v-if="o.status === 4"
                size="small"
                type="primary"
                plain
                @click.stop="goReview(o)"
              >
                去评价
              </van-button>
            </div>
          </div>
        </div>
      </van-tab>

      <van-tab title="秒杀券" name="seckill">
        <van-tabs v-model:active="seckillStatusFilter" type="card" class="status-tabs">
          <van-tab title="全部" name="all" />
          <van-tab title="待支付" name="0" />
          <van-tab title="已支付" name="1" />
          <van-tab title="退款/取消" name="closed" />
        </van-tabs>
        <van-loading v-if="seckillLoading" size="24" class="loading" />
        <van-empty v-else-if="filteredSeckillOrders.length === 0" description="还没有秒杀订单" />

        <div v-else class="order-list">
          <div v-for="o in filteredSeckillOrders" :key="o.id" class="order-card">
            <div class="order-header">
              <h4>{{ o.couponTitle }}</h4>
              <span class="order-status" :class="statusClass(o.status)">{{ seckillStatusMap[o.status] }}</span>
            </div>
            <p class="order-merchant">{{ o.merchantName }}</p>
            <div class="order-bottom">
              <span class="order-price">&yen;{{ money(o.seckillPrice) }}</span>
              <span class="order-time">{{ formatTime(o.createdAt) }}</span>
            </div>
            <div v-if="o.status === 0" class="countdown">
              <van-icon name="clock-o" />
              <span>剩余 {{ countdownText(o) }}</span>
            </div>
            <div v-if="o.status === 1" class="coupon-ready">
              <span>已发放到我的优惠券</span>
              <van-button size="small" type="primary" plain @click="router.push('/my/coupons')">
                去使用
              </van-button>
            </div>
            <van-button
              v-if="o.status === 0"
              size="small"
              type="primary"
              plain
              class="pay-btn"
              @click="openSeckillPay(o)"
            >
              去支付
            </van-button>
          </div>
        </div>
      </van-tab>
    </van-tabs>

    <van-popup v-model:show="showPaySheet" round position="bottom">
      <div class="pay-sheet">
        <div class="pay-handle"></div>
        <h3>确认支付</h3>
        <p class="pay-title">{{ pendingOrder?.couponTitle }}</p>
        <p class="pay-merchant">{{ pendingOrder?.merchantName }}</p>
        <div class="pay-amount">
          <span>应付金额</span>
          <strong>&yen;{{ money(pendingOrder?.seckillPrice) }}</strong>
        </div>
        <div class="wallet-row">
          <span>钱包余额</span>
          <strong>&yen;{{ money(wallet.balance) }}</strong>
        </div>
        <div class="pay-tip">订单需在 15 分钟内完成支付，超时会自动取消。</div>
        <div class="pay-actions">
          <van-button block plain @click="closePay">取消</van-button>
          <van-button block type="primary" :loading="paying" @click="confirmSeckillPay">确认支付</van-button>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted, watch } from 'vue'
import { onBeforeRouteUpdate, useRoute, useRouter } from 'vue-router'
import { showConfirmDialog } from 'vant'
import { cancelGroupPackageOrderApi, getGroupPackageOrdersApi } from '../api/groupPackage'
import { getSeckillOrdersApi, paySeckillOrderApi } from '../api/seckill'
import { getWalletApi } from '../api/wallet'
import { toast, errorToast } from '../utils/toast'

const router = useRouter()
const route = useRoute()
const activeTab = ref(route.query.tab === 'seckill' ? 'seckill' : 'package')
const packageOrders = ref([])
const seckillOrders = ref([])
const packageLoading = ref(false)
const seckillLoading = ref(false)
const packageStatusFilter = ref('all')
const seckillStatusFilter = ref('all')
const showPaySheet = ref(false)
const paying = ref(false)
const pendingOrder = ref(null)
const wallet = ref({ balance: 0 })
const now = ref(Date.now())
const operatingOrderId = ref(null)
let timer = null

const packageStatusMap = { 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款', 4: '已使用' }
const seckillStatusMap = { 0: '待支付', 1: '已获得', 2: '已取消', 3: '已退款', 4: '已使用' }
const hasPendingSeckillOrder = computed(() => seckillOrders.value.some(o => o.status === 0))
const filteredPackageOrders = computed(() => filterOrders(packageOrders.value, packageStatusFilter.value))
const filteredSeckillOrders = computed(() => filterOrders(seckillOrders.value, seckillStatusFilter.value))

function statusClass(status) {
  return status === 0 ? 'pending' : status === 1 ? 'paid' : status === 3 ? 'refunded' : status === 4 ? 'used' : 'cancelled'
}

function filterOrders(orders, filter) {
  if (filter === 'all') return orders
  if (filter === 'closed') return orders.filter(order => order.status === 2 || order.status === 3)
  return orders.filter(order => String(order.status) === filter)
}

async function loadPackageOrders(silent = false) {
  if (!silent) packageLoading.value = true
  try {
    const res = await getGroupPackageOrdersApi()
    packageOrders.value = res.data || []
  } catch (err) {
    errorToast(err, '团购订单加载失败')
  } finally {
    if (!silent) packageLoading.value = false
  }
}

async function loadSeckillOrders(silent = false) {
  if (!silent) seckillLoading.value = true
  try {
    const res = await getSeckillOrdersApi()
    seckillOrders.value = res.data || []
  } catch (err) {
    errorToast(err, '秒杀订单加载失败')
  } finally {
    if (!silent) seckillLoading.value = false
  }
}

async function loadWallet() {
  try {
    const res = await getWalletApi()
    wallet.value = res.data || { balance: 0 }
  } catch { /* ignore */ }
}

async function cancelPackageOrder(order) {
  const isRefund = order.status === 1
  try {
    await showConfirmDialog({
      title: isRefund ? '申请退款' : '取消订单',
      message: isRefund
        ? `确定要申请退款「${order.packageTitle}」吗？款项会退回钱包。`
        : `确定要取消「${order.packageTitle}」吗？取消后会释放套餐库存。`,
      confirmButtonText: isRefund ? '确认退款' : '确认取消',
      cancelButtonText: '再想想',
      confirmButtonColor: isRefund ? '#ee0a24' : '#1989fa'
    })
  } catch {
    return
  }

  operatingOrderId.value = order.id
  try {
    const res = await cancelGroupPackageOrderApi(order.id)
    toast(res.message || (isRefund ? '退款成功' : '订单已取消'))
    await loadPackageOrders(true)
    await loadWallet()
  } catch (err) {
    errorToast(err, isRefund ? '退款失败' : '取消失败')
    await loadPackageOrders(true)
  } finally {
    operatingOrderId.value = null
  }
}

function openSeckillPay(order) {
  if (remainingMs(order) <= 0) {
    errorToast('订单已超时，正在刷新')
    loadSeckillOrders()
    return
  }
  pendingOrder.value = order
  loadWallet()
  showPaySheet.value = true
}

function closePay() {
  if (paying.value) return
  showPaySheet.value = false
  pendingOrder.value = null
}

function goReview(order) {
  router.push(`/merchant/${order.merchantId}?review=1`)
}

function goOrderDetail(order) {
  router.push(`/my/orders/${order.id}`)
}

async function confirmSeckillPay() {
  if (!pendingOrder.value) return
  if (Number(wallet.value.balance || 0) < Number(pendingOrder.value.seckillPrice || 0)) {
    toast('钱包余额不足，请先充值')
    router.push('/my/wallet')
    return
  }
  paying.value = true
  try {
    const res = await paySeckillOrderApi(pendingOrder.value.id)
    toast(res.data || res.message || '支付成功')
    showPaySheet.value = false
    pendingOrder.value = null
    await loadWallet()
    await loadSeckillOrders()
  } catch (err) {
    errorToast(err, '支付失败')
    await loadSeckillOrders()
  } finally {
    paying.value = false
  }
}

function remainingMs(order) {
  if (!order?.createdAt) return 0
  const createdAt = new Date(order.createdAt).getTime()
  if (Number.isNaN(createdAt)) return 0
  return Math.max(0, createdAt + 15 * 60 * 1000 - now.value)
}

function countdownText(order) {
  const totalSeconds = Math.ceil(remainingMs(order) / 1000)
  const minutes = String(Math.floor(totalSeconds / 60)).padStart(2, '0')
  const seconds = String(totalSeconds % 60).padStart(2, '0')
  return `${minutes}:${seconds}`
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}

function money(value) {
  return Number(value || 0).toFixed(2)
}

watch(activeTab, (tab) => {
  if (tab === 'package') loadPackageOrders(true)
  if (tab === 'seckill') loadSeckillOrders(true)
})

onMounted(() => {
  if (activeTab.value === 'package') {
    loadPackageOrders()
    loadSeckillOrders(true)
  } else {
    loadSeckillOrders()
    loadPackageOrders(true)
  }
  loadWallet()
  timer = window.setInterval(() => {
    now.value = Date.now()
    if (hasPendingSeckillOrder.value && seckillOrders.value.some(o => o.status === 0 && remainingMs(o) <= 0)) {
      loadSeckillOrders(true)
    }
  }, 1000)
})

onBeforeRouteUpdate((to) => {
  activeTab.value = to.query.tab === 'seckill' ? 'seckill' : 'package'
  if (activeTab.value === 'package') loadPackageOrders(true)
  if (activeTab.value === 'seckill') loadSeckillOrders(true)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; padding-bottom: 12px; }
.status-tabs { padding: 10px 12px 0; background:#fff; }
.loading { text-align:center; padding:40px; }
.order-list { padding: 12px 16px; }
.order-card { background: #fff; border-radius: 10px; padding: 16px; margin-bottom: 12px; position: relative; cursor: pointer; }
.order-header { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 6px; }
.order-header h4 { flex: 1; min-width: 0; font-size: 15px; line-height: 1.4; }
.order-status { flex-shrink: 0; font-size: 12px; padding: 2px 8px; border-radius: 10px; }
.order-status.pending { background: #fff7e6; color: #fa8c16; }
.order-status.paid { background: #f6ffed; color: #52c41a; }
.order-status.cancelled { background: #fff1f0; color: #f5222d; }
.order-status.refunded { background: #f0f5ff; color: #2f54eb; }
.order-status.used { background: #e6fffb; color: #08979c; }
.order-merchant { font-size: 13px; color: #999; margin-bottom: 10px; }
.detail-lines { display: grid; gap: 6px; padding: 10px 0; border-top: 1px solid #f2f3f5; }
.detail-lines div { display: flex; justify-content: space-between; align-items: center; font-size: 13px; color: #646566; }
.detail-lines strong { color: #323233; font-size: 14px; }
.detail-lines .discount { color: #ee0a24; }
.order-bottom { display: flex; justify-content: space-between; align-items: center; margin-top: 8px; }
.order-price { font-size: 18px; color: #ee0a24; font-weight: 700; }
.order-time { font-size: 12px; color: #c8c9cc; }
.countdown { display: inline-flex; align-items: center; gap: 4px; margin-top: 10px; padding: 4px 8px; border-radius: 6px; background: #fff7e6; color: #d46b08; font-size: 12px; }
.verify-code { margin-top:10px; padding:10px; border-radius:8px; background:#f7fbff; display:grid; gap:4px; }
.verify-code span { font-size:12px; color:#969799; }
.verify-code strong { font-size:14px; color:#323233; word-break:break-all; }
.coupon-ready { margin-top:10px; padding:10px; border-radius:8px; background:#f7fbff; display:flex; justify-content:space-between; align-items:center; gap:10px; }
.coupon-ready span { min-width:0; font-size:12px; color:#1989fa; }
.order-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 12px; }
.pay-btn { margin-top: 10px; }
.pay-sheet { padding: 10px 18px 22px; background: #fff; }
.pay-handle { width: 36px; height: 4px; margin: 0 auto 18px; background: #dcdee0; border-radius: 999px; }
.pay-sheet h3 { font-size: 18px; margin-bottom: 12px; }
.pay-title { font-size: 15px; font-weight: 600; color: #323233; margin-bottom: 4px; }
.pay-merchant { font-size: 13px; color: #969799; margin-bottom: 18px; }
.pay-amount { display: flex; justify-content: space-between; align-items: center; padding: 14px 0; border-top: 1px solid #f2f3f5; border-bottom: 1px solid #f2f3f5; }
.pay-amount span { font-size: 14px; color: #646566; }
.pay-amount strong { font-size: 24px; color: #ee0a24; }
.wallet-row { display:flex; justify-content:space-between; align-items:center; padding-top:12px; font-size:13px; color:#646566; }
.wallet-row strong { color:#323233; font-size:14px; }
.pay-tip { margin-top: 12px; font-size: 12px; color: #969799; line-height: 1.5; }
.pay-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 18px; }
</style>
