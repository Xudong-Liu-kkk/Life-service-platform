<template>
  <div class="page">
    <van-nav-bar title="确认订单" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />

    <template v-else>
      <div class="order-card">
        <h3>{{ order.packageTitle }}</h3>
        <p>{{ order.merchantName }}</p>
        <div class="amount-row">
          <span>套餐金额</span>
          <strong>&yen;{{ money(order.packageAmount) }}</strong>
        </div>
      </div>

      <van-cell-group inset>
        <van-cell title="优惠券" :value="couponText" />
        <van-cell title="钱包余额" :value="'¥' + money(wallet.balance)" />
      </van-cell-group>

      <div class="summary">
        <div><span>套餐金额</span><span>&yen;{{ money(order.packageAmount) }}</span></div>
        <div><span>优惠抵扣</span><span class="discount">-&yen;{{ money(discountAmount) }}</span></div>
        <div class="pay"><span>实付</span><strong>&yen;{{ money(payAmount) }}</strong></div>
      </div>

      <div class="bottom-bar">
        <div>
          <span>钱包支付</span>
          <strong>&yen;{{ money(payAmount) }}</strong>
        </div>
        <van-button round type="primary" :loading="paying" :disabled="order.status !== 0" @click="handlePay">
          {{ order.status === 1 ? '已支付' : '确认支付' }}
        </van-button>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getWalletApi } from '../api/wallet'
import {
  getGroupPackageOrderApi,
  payGroupPackageOrderApi
} from '../api/groupPackage'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const orderId = route.params.id
const loading = ref(false)
const paying = ref(false)
const order = ref({})
const wallet = ref({ balance: 0 })

const discountAmount = computed(() => Number(order.value.discountAmount || 0))
const payAmount = computed(() => Number(order.value.payAmount ?? order.value.packageAmount ?? 0))
const couponText = computed(() => order.value.couponTitle || '未使用')

onMounted(loadData)

async function loadData() {
  loading.value = true
  try {
    const [orderRes, walletRes] = await Promise.all([
      getGroupPackageOrderApi(orderId),
      getWalletApi()
    ])
    order.value = orderRes.data || {}
    wallet.value = walletRes.data || { balance: 0 }
  } catch (err) {
    errorToast(err, '订单加载失败')
  } finally {
    loading.value = false
  }
}

async function handlePay() {
  if (Number(wallet.value.balance || 0) < payAmount.value) {
    toast('钱包余额不足，请先充值')
    router.push('/my/wallet')
    return
  }
  paying.value = true
  try {
    const res = await payGroupPackageOrderApi(orderId, {})
    order.value = res.data
    const walletRes = await getWalletApi()
    wallet.value = walletRes.data || wallet.value
    toast('支付成功')
    router.push('/my/orders?tab=package')
  } catch (err) {
    errorToast(err, '支付失败')
  } finally {
    paying.value = false
  }
}

function money(value) {
  return Number(value || 0).toFixed(2)
}
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; padding-bottom: 140px; }
.loading { text-align:center; padding:60px 0; }
.order-card { margin:16px; padding:16px; background:#fff; border-radius:10px; }
.order-card h3 { font-size:17px; margin-bottom:6px; }
.order-card p { font-size:13px; color:#969799; margin-bottom:16px; }
.amount-row { display:flex; justify-content:space-between; align-items:center; border-top:1px solid #f2f3f5; padding-top:12px; }
.amount-row span { font-size:14px; color:#646566; }
.amount-row strong { color:#ee0a24; font-size:20px; }
.summary { margin:12px 16px; padding:16px; background:#fff; border-radius:10px; display:grid; gap:12px; }
.summary div { display:flex; justify-content:space-between; font-size:14px; color:#646566; }
.summary .discount { color:#ee0a24; }
.summary .pay { align-items:center; color:#323233; border-top:1px solid #f2f3f5; padding-top:12px; }
.summary .pay strong { font-size:24px; color:#ee0a24; }
.bottom-bar { position:fixed; left:0; right:0; bottom:50px; background:#fff; display:flex; justify-content:space-between; align-items:center; padding:10px 16px; box-shadow:0 -2px 12px rgba(0,0,0,.06); z-index:10; }
.bottom-bar span { display:block; font-size:12px; color:#969799; }
.bottom-bar strong { color:#ee0a24; font-size:20px; }
</style>
