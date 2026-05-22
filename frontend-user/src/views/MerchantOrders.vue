<template>
  <div class="page">
    <van-nav-bar :title="title" left-text="返回" left-arrow @click-left="$router.back()" />

    <section class="verify-panel">
      <div class="verify-title">
        <div>
          <h3>订单核销</h3>
          <p>输入用户出示的核销码，确认后订单会变为已使用</p>
        </div>
        <van-icon name="scan" />
      </div>
      <div class="verify-form">
        <van-field
          v-model="verifyCode"
          clearable
          type="digit"
          placeholder="请输入核销码"
          :border="false"
        />
        <van-button type="primary" :loading="verifyingByCode" @click="verifyByCode">核销</van-button>
      </div>
    </section>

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
        <van-empty v-else-if="filteredPackageOrders.length === 0" description="暂无团购订单" />

        <div v-else class="order-list">
          <div v-for="order in filteredPackageOrders" :key="order.id" class="order-card">
            <div class="order-header">
              <h4>{{ order.packageTitle }}</h4>
              <span class="order-status" :class="statusClass(order.status)">{{ statusMap[order.status] }}</span>
            </div>
            <div class="detail-lines">
              <div><span>订单号</span><strong>{{ order.id }}</strong></div>
              <div><span>套餐金额</span><strong>&yen;{{ money(order.packageAmount) }}</strong></div>
              <div v-if="Number(order.discountAmount || 0) > 0">
                <span>优惠抵扣</span><strong class="discount">-&yen;{{ money(order.discountAmount) }}</strong>
              </div>
              <div><span>实付金额</span><strong class="order-price">&yen;{{ money(order.payAmount) }}</strong></div>
            </div>
            <div v-if="order.status === 1" class="verify-box">
              <div>
                <span>核销码</span>
              <strong>{{ order.verifyCode || order.id }}</strong>
              </div>
              <van-button size="small" type="primary" plain :loading="verifyingOrderId === order.id" @click="verifyOrder(order)">
                确认使用
              </van-button>
            </div>
            <p class="order-time">{{ formatTime(order.createdAt) }}</p>
          </div>
        </div>
      </van-tab>
    </van-tabs>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { getMerchantGroupPackageOrdersApi, verifyGroupPackageOrderApi, verifyGroupPackageOrderByCodeApi } from '../api/groupPackage'
import { showConfirmDialog } from 'vant'
import { errorToast, toast } from '../utils/toast'

const route = useRoute()
const merchantId = Number(route.query.merchantId)
const merchantName = computed(() => route.query.name ? String(route.query.name) : '')
const title = computed(() => merchantName.value ? `${merchantName.value}订单` : '商家订单')
const activeTab = ref('package')
const packageOrders = ref([])
const packageLoading = ref(false)
const packageStatusFilter = ref('all')
const verifyingOrderId = ref(null)
const verifyCode = ref('')
const verifyingByCode = ref(false)

const statusMap = { 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款', 4: '已使用' }
const filteredPackageOrders = computed(() => filterOrders(packageOrders.value, packageStatusFilter.value))

function statusClass(status) {
  return status === 0 ? 'pending' : status === 1 ? 'paid' : status === 3 ? 'refunded' : status === 4 ? 'used' : 'cancelled'
}

function filterOrders(orders, filter) {
  if (filter === 'all') return orders
  if (filter === 'closed') return orders.filter(order => order.status === 2 || order.status === 3)
  return orders.filter(order => String(order.status) === filter)
}

async function loadPackageOrders(silent = false) {
  if (!merchantId) return
  if (!silent) packageLoading.value = true
  try {
    const res = await getMerchantGroupPackageOrdersApi(merchantId)
    packageOrders.value = res.data || []
  } catch (err) {
    errorToast(err, '团购订单加载失败')
  } finally {
    if (!silent) packageLoading.value = false
  }
}

async function verifyOrder(order) {
  try {
    await showConfirmDialog({
      title: '确认核销',
      message: `确认核销「${order.packageTitle}」吗？核销后订单会变为已使用。`,
      confirmButtonText: '确认使用',
      cancelButtonText: '再看看',
      confirmButtonColor: '#1989fa'
    })
  } catch {
    return
  }

  verifyingOrderId.value = order.id
  try {
    const res = await verifyGroupPackageOrderApi(order.id)
    toast(res.message || '核销成功')
    await loadPackageOrders(true)
  } catch (err) {
    errorToast(err, '核销失败')
  } finally {
    verifyingOrderId.value = null
  }
}

async function verifyByCode() {
  const code = verifyCode.value.trim()
  if (!code) {
    toast('请输入核销码')
    return
  }

  verifyingByCode.value = true
  try {
    const res = await verifyGroupPackageOrderByCodeApi(code)
    toast(res.message || '核销成功')
    verifyCode.value = ''
    activeTab.value = 'package'
    await loadPackageOrders(true)
  } catch (err) {
    errorToast(err, '核销失败')
  } finally {
    verifyingByCode.value = false
  }
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}

function money(value) {
  return Number(value || 0).toFixed(2)
}

watch(activeTab, (tab) => {
  if (tab === 'package' && packageOrders.value.length === 0) loadPackageOrders()
})

onMounted(() => {
  loadPackageOrders()
})
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; padding-bottom: 12px; }
.verify-panel { margin: 12px 16px; padding: 14px; background:#fff; border-radius:10px; }
.verify-title { display:flex; justify-content:space-between; align-items:center; gap:12px; margin-bottom:12px; }
.verify-title h3 { font-size:16px; margin-bottom:4px; color:#323233; }
.verify-title p { font-size:12px; color:#969799; line-height:1.4; }
.verify-title .van-icon { flex-shrink:0; font-size:22px; color:#1989fa; }
.verify-form { display:grid; grid-template-columns: minmax(0, 1fr) 82px; gap:10px; align-items:center; }
.verify-form :deep(.van-cell) { background:#f7f8fa; border-radius:8px; padding:8px 10px; }
.status-tabs { padding: 10px 12px 0; background:#fff; }
.loading { text-align:center; padding:40px; }
.order-list { padding: 12px 16px; }
.order-card { background:#fff; border-radius:10px; padding:16px; margin-bottom:12px; }
.order-header { display:flex; justify-content:space-between; align-items:center; gap:12px; margin-bottom:10px; }
.order-header h4 { flex:1; min-width:0; font-size:15px; line-height:1.4; }
.order-status { flex-shrink:0; font-size:12px; padding:2px 8px; border-radius:10px; }
.order-status.pending { background:#fff7e6; color:#fa8c16; }
.order-status.paid { background:#f6ffed; color:#52c41a; }
.order-status.cancelled { background:#fff1f0; color:#f5222d; }
.order-status.refunded { background:#f0f5ff; color:#2f54eb; }
.order-status.used { background:#e6fffb; color:#08979c; }
.detail-lines { display:grid; gap:8px; padding-top:10px; border-top:1px solid #f2f3f5; }
.detail-lines div { display:flex; justify-content:space-between; align-items:center; gap:12px; font-size:13px; color:#646566; }
.detail-lines strong { min-width:0; text-align:right; color:#323233; font-size:13px; word-break:break-all; }
.detail-lines .discount { color:#ee0a24; }
.order-price { color:#ee0a24 !important; font-size:18px !important; font-weight:700; }
.order-time { margin-top:10px; text-align:right; font-size:12px; color:#c8c9cc; }
.verify-box { margin-top:12px; padding:10px; border-radius:8px; background:#f7fbff; display:flex; justify-content:space-between; align-items:center; gap:10px; }
.verify-box div { min-width:0; display:grid; gap:3px; }
.verify-box span { font-size:12px; color:#969799; }
.verify-box strong { font-size:13px; color:#323233; word-break:break-all; }
</style>
