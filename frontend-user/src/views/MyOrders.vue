<template>
  <div class="page">
    <van-nav-bar title="我的秒杀订单" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" style="text-align:center;padding:40px" />
    <van-empty v-else-if="orders.length === 0" description="还没有秒杀订单" />

    <div v-else class="order-list">
      <div v-for="o in orders" :key="o.id" class="order-card">
        <div class="order-header">
          <h4>{{ o.couponTitle }}</h4>
          <span class="order-status" :class="statusClass(o.status)">{{ statusMap[o.status] }}</span>
        </div>
        <p class="order-merchant">{{ o.merchantName }}</p>
        <div class="order-bottom">
          <span class="order-price">&yen;{{ o.seckillPrice }}</span>
          <span class="order-time">{{ o.createdAt?.substring(0, 16).replace('T', ' ') }}</span>
        </div>
        <van-button
          v-if="o.status === 0"
          size="small"
          type="primary"
          plain
          class="pay-btn"
          @click="openPay(o)"
        >
          去支付
        </van-button>
      </div>
    </div>

    <van-popup v-model:show="showPaySheet" round position="bottom">
      <div class="pay-sheet">
        <div class="pay-handle"></div>
        <h3>确认支付</h3>
        <p class="pay-title">{{ pendingOrder?.couponTitle }}</p>
        <p class="pay-merchant">{{ pendingOrder?.merchantName }}</p>
        <div class="pay-amount">
          <span>应付金额</span>
          <strong>&yen;{{ pendingOrder?.seckillPrice }}</strong>
        </div>
        <div class="pay-tip">订单需在 15 分钟内完成支付，超时会自动取消。</div>
        <div class="pay-actions">
          <van-button block plain @click="closePay">取消</van-button>
          <van-button block type="primary" :loading="paying" @click="confirmPay">确认支付</van-button>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { getSeckillOrdersApi, paySeckillOrderApi } from '../api/seckill'
import { toast, errorToast } from '../utils/toast'

const orders = ref([])
const loading = ref(false)
const showPaySheet = ref(false)
const paying = ref(false)
const pendingOrder = ref(null)

const statusMap = { 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款' }
function statusClass(s) { return s === 0 ? 'pending' : s === 1 ? 'paid' : s === 3 ? 'refunded' : 'cancelled' }

async function loadOrders() {
  loading.value = true
  try {
    const res = await getSeckillOrdersApi()
    orders.value = res.data || []
  } catch { errorToast('加载失败') } finally { loading.value = false }
}

function openPay(order) {
  pendingOrder.value = order
  showPaySheet.value = true
}

function closePay() {
  if (paying.value) return
  showPaySheet.value = false
  pendingOrder.value = null
}

async function confirmPay() {
  if (!pendingOrder.value) return
  paying.value = true
  try {
    const res = await paySeckillOrderApi(pendingOrder.value.id)
    toast(res.data || res.message || '支付成功')
    showPaySheet.value = false
    pendingOrder.value = null
    await loadOrders()
  } catch (e) {
    errorToast(e.message || '支付失败')
    await loadOrders()
  } finally {
    paying.value = false
  }
}

onMounted(loadOrders)
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; }
.order-list { padding: 12px 16px; }
.order-card { background: #fff; border-radius: 10px; padding: 16px; margin-bottom: 12px; position: relative; }
.order-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.order-header h4 { font-size: 15px; }
.order-status { font-size: 12px; padding: 2px 8px; border-radius: 10px; }
.order-status.pending { background: #fff7e6; color: #fa8c16; }
.order-status.paid { background: #f6ffed; color: #52c41a; }
.order-status.cancelled { background: #fff1f0; color: #f5222d; }
.order-status.refunded { background: #f0f5ff; color: #2f54eb; }
.order-merchant { font-size: 13px; color: #999; margin-bottom: 8px; }
.order-bottom { display: flex; justify-content: space-between; align-items: center; }
.order-price { font-size: 18px; color: #ee0a24; font-weight: 700; }
.order-time { font-size: 12px; color: #ccc; }
.pay-btn { margin-top: 10px; }
.pay-sheet { padding: 10px 18px 22px; background: #fff; }
.pay-handle { width: 36px; height: 4px; margin: 0 auto 18px; background: #dcdee0; border-radius: 999px; }
.pay-sheet h3 { font-size: 18px; margin-bottom: 12px; }
.pay-title { font-size: 15px; font-weight: 600; color: #323233; margin-bottom: 4px; }
.pay-merchant { font-size: 13px; color: #969799; margin-bottom: 18px; }
.pay-amount { display: flex; justify-content: space-between; align-items: center; padding: 14px 0; border-top: 1px solid #f2f3f5; border-bottom: 1px solid #f2f3f5; }
.pay-amount span { font-size: 14px; color: #646566; }
.pay-amount strong { font-size: 24px; color: #ee0a24; }
.pay-tip { margin-top: 12px; font-size: 12px; color: #969799; line-height: 1.5; }
.pay-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-top: 18px; }
</style>
