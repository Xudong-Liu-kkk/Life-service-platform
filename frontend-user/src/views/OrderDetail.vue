<template>
  <div class="page">
    <van-nav-bar title="订单详情" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />
    <van-empty v-else-if="!order.id" description="订单不存在" />

    <template v-else>
      <section class="status-band" :class="statusClass(order.status)">
        <div>
          <span>当前状态</span>
          <strong>{{ statusText(order) }}</strong>
        </div>
        <p v-if="order.status === 0">请在 15 分钟内完成支付，超时会自动取消。</p>
        <p v-else-if="order.status === 1">到店消费时向商家出示核销码。</p>
        <p v-else-if="order.status === 4">订单已核销，可以分享你的体验。</p>
        <p v-else>订单已关闭，金额和优惠券状态已处理。</p>
      </section>

      <section class="panel">
        <h3>{{ order.packageTitle }}</h3>
        <button class="merchant-link" type="button" @click="router.push(`/merchant/${order.merchantId}`)">
          {{ order.merchantName || '查看商家' }}
          <van-icon name="arrow" />
        </button>
      </section>

      <section class="panel detail-panel">
        <div class="row">
          <span>套餐金额</span>
          <strong>&yen;{{ money(order.packageAmount) }}</strong>
        </div>
        <div class="row" v-if="Number(order.discountAmount || 0) > 0">
          <span>优惠券</span>
          <strong class="discount">- &yen;{{ money(order.discountAmount) }}</strong>
        </div>
        <div class="row" v-if="order.couponTitle">
          <span>使用优惠</span>
          <strong>{{ order.couponTitle }}</strong>
        </div>
        <div class="row total">
          <span>实付金额</span>
          <strong>&yen;{{ money(order.payAmount) }}</strong>
        </div>
      </section>

      <section class="panel" v-if="order.status === 1 || order.status === 4">
        <div class="verify-box">
          <span>核销码</span>
          <strong>{{ order.verifyCode || order.id }}</strong>
        </div>
      </section>

      <section class="panel meta-panel">
        <div class="row">
          <span>订单编号</span>
          <strong>{{ order.id }}</strong>
        </div>
        <div class="row">
          <span>下单时间</span>
          <strong>{{ formatTime(order.createdAt) }}</strong>
        </div>
      </section>

      <div class="bottom-actions" v-if="showActions">
        <van-button
          v-if="order.status === 0"
          plain
          round
          :loading="operating"
          @click="cancelOrder"
        >
          取消订单
        </van-button>
        <van-button
          v-if="order.status === 0"
          round
          type="primary"
          @click="router.push(`/package/orders/${order.id}/pay`)"
        >
          去支付
        </van-button>
        <van-button
          v-if="order.status === 1"
          round
          plain
          type="danger"
          :loading="operating"
          @click="cancelOrder"
        >
          申请退款
        </van-button>
        <van-button
          v-if="order.status === 4"
          round
          type="primary"
          @click="router.push(`/merchant/${order.merchantId}?review=1`)"
        >
          去评价
        </van-button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showConfirmDialog } from 'vant'
import { cancelGroupPackageOrderApi, getGroupPackageOrderApi } from '../api/groupPackage'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const orderId = route.params.id
const loading = ref(false)
const operating = ref(false)
const order = ref({})

const statusMap = { 0: '待支付', 1: '已支付', 2: '已取消', 3: '已退款', 4: '已使用' }
const showActions = computed(() => [0, 1, 4].includes(Number(order.value.status)))

onMounted(loadOrder)

async function loadOrder() {
  loading.value = true
  try {
    const res = await getGroupPackageOrderApi(orderId)
    order.value = res.data || {}
  } catch (err) {
    errorToast(err, '订单加载失败')
  } finally {
    loading.value = false
  }
}

async function cancelOrder() {
  const isRefund = order.value.status === 1
  try {
    await showConfirmDialog({
      title: isRefund ? '申请退款' : '取消订单',
      message: isRefund ? '退款会退回钱包，确定继续吗？' : '取消后会释放套餐库存，确定继续吗？',
      confirmButtonText: isRefund ? '确认退款' : '确认取消',
      cancelButtonText: '再想想',
      confirmButtonColor: isRefund ? '#ee0a24' : '#1989fa'
    })
  } catch {
    return
  }

  operating.value = true
  try {
    const res = await cancelGroupPackageOrderApi(order.value.id)
    order.value = res.data || order.value
    toast(res.message || (isRefund ? '退款成功' : '订单已取消'))
  } catch (err) {
    errorToast(err, isRefund ? '退款失败' : '取消失败')
    await loadOrder()
  } finally {
    operating.value = false
  }
}

function statusText(item) {
  return item.statusText || statusMap[item.status] || '未知状态'
}

function statusClass(status) {
  return status === 0 ? 'pending' : status === 1 ? 'paid' : status === 4 ? 'used' : 'closed'
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}

function money(value) {
  return Number(value || 0).toFixed(2)
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; padding-bottom:92px; }
.loading { text-align:center; padding:60px 0; }
.status-band { margin:12px 16px; padding:16px; border-radius:8px; color:#fff; }
.status-band.pending { background:#ff9f43; }
.status-band.paid { background:#1989fa; }
.status-band.used { background:#07c160; }
.status-band.closed { background:#969799; }
.status-band div { display:flex; justify-content:space-between; align-items:center; }
.status-band span { font-size:13px; opacity:.9; }
.status-band strong { font-size:22px; }
.status-band p { margin-top:8px; font-size:13px; line-height:1.5; opacity:.92; }
.panel { margin:12px 16px; padding:16px; background:#fff; border-radius:8px; }
.panel h3 { font-size:17px; line-height:1.4; margin-bottom:8px; color:#323233; }
.merchant-link { border:0; background:transparent; padding:0; display:inline-flex; align-items:center; gap:2px; color:#1989fa; font-size:13px; }
.detail-panel, .meta-panel { display:grid; gap:12px; }
.row { display:flex; justify-content:space-between; align-items:flex-start; gap:18px; font-size:14px; color:#646566; }
.row strong { max-width:62%; text-align:right; color:#323233; font-weight:600; word-break:break-all; }
.row .discount { color:#ee0a24; }
.row.total { padding-top:12px; border-top:1px solid #f2f3f5; align-items:center; }
.row.total strong { font-size:24px; color:#ee0a24; }
.verify-box { display:grid; gap:8px; padding:14px; border-radius:8px; background:#f7fbff; text-align:center; }
.verify-box span { font-size:13px; color:#969799; }
.verify-box strong { font-size:22px; color:#323233; word-break:break-all; }
.bottom-actions { position:fixed; left:0; right:0; bottom:0; z-index:10; display:flex; justify-content:flex-end; gap:10px; padding:12px 16px calc(12px + env(safe-area-inset-bottom)); background:#fff; box-shadow:0 -2px 12px rgba(0,0,0,.06); }
.bottom-actions .van-button { min-width:104px; }
</style>
