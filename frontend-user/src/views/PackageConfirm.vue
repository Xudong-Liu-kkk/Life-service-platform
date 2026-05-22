<template>
  <div class="page">
    <van-nav-bar title="提交订单" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-loading v-if="loading" size="24" class="loading" />

    <template v-else>
      <section class="package-card">
        <div class="merchant">{{ groupPackage.merchantName }}</div>
        <h3>{{ groupPackage.title }}</h3>
        <p>{{ groupPackage.content }}</p>
        <div class="meta">
          <span>库存 {{ groupPackage.stock }}</span>
          <span>已售 {{ groupPackage.soldCount }}</span>
        </div>
        <div class="price-row">
          <span>套餐金额</span>
          <strong>&yen;{{ money(groupPackage.salePrice) }}</strong>
        </div>
      </section>

      <van-cell-group inset>
        <van-cell title="优惠券" is-link :value="selectedCouponText" @click="showCouponSheet = true" />
        <van-cell title="钱包余额" :value="'¥' + money(wallet.balance)" />
      </van-cell-group>

      <section class="summary">
        <div><span>套餐金额</span><span>&yen;{{ money(groupPackage.salePrice) }}</span></div>
        <div><span>优惠抵扣</span><span class="discount">-&yen;{{ money(discountAmount) }}</span></div>
        <div class="pay"><span>待支付</span><strong>&yen;{{ money(payAmount) }}</strong></div>
      </section>

      <div class="bottom-bar">
        <div>
          <span>实付</span>
          <strong>&yen;{{ money(payAmount) }}</strong>
        </div>
        <van-button round type="danger" :loading="submitting" @click="handleSubmit">提交订单</van-button>
      </div>
    </template>

    <van-popup v-model:show="showCouponSheet" position="bottom" round>
      <div class="coupon-sheet">
        <h3>选择优惠券</h3>
        <div class="coupon-option" :class="{ active: !selectedCoupon }" @click="selectCoupon(null)">
          <div>
            <strong>不使用优惠券</strong>
            <p>保持原价支付</p>
          </div>
          <van-icon v-if="!selectedCoupon" name="success" color="#1989fa" />
        </div>
        <div v-if="coupons.length === 0" class="coupon-empty">暂无可用优惠券</div>
        <div
          v-for="c in coupons"
          :key="c.userCouponId"
          class="coupon-option"
          :class="{ active: selectedCoupon?.userCouponId === c.userCouponId }"
          @click="selectCoupon(c)"
        >
          <div>
            <strong>{{ c.title }}</strong>
            <p>满 {{ money(c.threshold) }} 减 {{ money(c.discountValue) }}</p>
          </div>
          <van-icon v-if="selectedCoupon?.userCouponId === c.userCouponId" name="success" color="#1989fa" />
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getWalletApi } from '../api/wallet'
import {
  createGroupPackageOrderApi,
  getGroupPackageApi,
  getGroupPackageCouponsApi
} from '../api/groupPackage'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const packageId = route.params.id
const loading = ref(false)
const submitting = ref(false)
const showCouponSheet = ref(false)
const groupPackage = ref({})
const wallet = ref({ balance: 0 })
const coupons = ref([])
const selectedCoupon = ref(null)

const discountAmount = computed(() => {
  if (!selectedCoupon.value) return 0
  return Math.min(Number(selectedCoupon.value.discountValue || 0), Number(groupPackage.value.salePrice || 0))
})
const payAmount = computed(() => Math.max(0, Number(groupPackage.value.salePrice || 0) - discountAmount.value))
const selectedCouponText = computed(() => selectedCoupon.value ? selectedCoupon.value.title : '不使用')

onMounted(loadData)

async function loadData() {
  loading.value = true
  try {
    const [packageRes, walletRes, couponRes] = await Promise.all([
      getGroupPackageApi(packageId),
      getWalletApi(),
      getGroupPackageCouponsApi(packageId)
    ])
    groupPackage.value = packageRes.data || {}
    wallet.value = walletRes.data || { balance: 0 }
    coupons.value = couponRes.data || []
    selectedCoupon.value = coupons.value[0] || null
  } catch (err) {
    errorToast(err, '订单加载失败')
  } finally {
    loading.value = false
  }
}

function selectCoupon(coupon) {
  selectedCoupon.value = coupon
  showCouponSheet.value = false
}

async function handleSubmit() {
  submitting.value = true
  try {
    const res = await createGroupPackageOrderApi(packageId, {
      userCouponId: selectedCoupon.value?.userCouponId || null
    })
    toast('订单已提交')
    router.push(`/package/orders/${res.data.id}/pay`)
  } catch (err) {
    errorToast(err, '下单失败')
  } finally {
    submitting.value = false
  }
}

function money(value) {
  return Number(value || 0).toFixed(2)
}
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; padding-bottom: 128px; }
.loading { text-align:center; padding:60px 0; }
.package-card { margin:16px; padding:16px; background:#fff; border-radius:8px; }
.merchant { font-size:13px; color:#1989fa; margin-bottom:8px; }
.package-card h3 { font-size:18px; line-height:1.35; margin-bottom:8px; color:#323233; }
.package-card p { font-size:14px; color:#646566; line-height:1.6; margin-bottom:10px; }
.meta { display:flex; gap:12px; font-size:12px; color:#969799; margin-bottom:12px; }
.price-row { display:flex; justify-content:space-between; align-items:center; border-top:1px solid #f2f3f5; padding-top:12px; }
.price-row span { font-size:14px; color:#646566; }
.price-row strong { color:#ee0a24; font-size:22px; }
.summary { margin:12px 16px; padding:16px; background:#fff; border-radius:8px; display:grid; gap:12px; }
.summary div { display:flex; justify-content:space-between; font-size:14px; color:#646566; }
.summary .discount { color:#ee0a24; }
.summary .pay { align-items:center; color:#323233; border-top:1px solid #f2f3f5; padding-top:12px; }
.summary .pay strong { font-size:24px; color:#ee0a24; }
.bottom-bar { position:fixed; left:0; right:0; bottom:50px; background:#fff; display:flex; justify-content:space-between; align-items:center; padding:10px 16px; box-shadow:0 -2px 12px rgba(0,0,0,.06); z-index:10; }
.bottom-bar span { display:block; font-size:12px; color:#969799; }
.bottom-bar strong { color:#ee0a24; font-size:20px; }
.coupon-sheet { padding:18px 16px 24px; background:#fff; }
.coupon-sheet h3 { text-align:center; font-size:18px; margin-bottom:14px; }
.coupon-option { display:flex; justify-content:space-between; align-items:center; padding:14px; border:1px solid #ebedf0; border-radius:8px; margin-bottom:10px; }
.coupon-option.active { border-color:#1989fa; background:#ecf6ff; }
.coupon-option strong { font-size:14px; color:#323233; }
.coupon-option p { font-size:12px; color:#969799; margin-top:4px; }
.coupon-empty { text-align:center; color:#969799; font-size:13px; padding:16px 0; }
</style>
