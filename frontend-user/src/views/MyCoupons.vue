<template>
  <div class="page">
    <van-nav-bar title="我的优惠券" left-text="返回" left-arrow @click-left="$router.back()" />

    <div v-if="loading" style="text-align:center;padding:40px">
      <van-loading size="24" />
    </div>

    <template v-else>
      <van-tabs v-model:active="activeTab" sticky>
        <van-tab :title="`待使用 ${unusedCoupons.length}`" name="unused" />
        <van-tab :title="`已使用 ${usedCoupons.length}`" name="used" />
      </van-tabs>

      <div v-if="filteredCoupons.length === 0">
        <van-empty :description="activeTab === 'unused' ? '暂无待使用优惠券' : '暂无已使用优惠券'" />
      </div>

      <div v-for="c in filteredCoupons" :key="c.userCouponId || c.id" class="coupon-card"
        :class="{ seckill: c.couponType === 1, used: isUsed(c) }">
        <div class="coupon-left">
          <span class="coupon-value">
            &yen;{{ c.discountValue }}
          </span>
          <span class="coupon-label">抵扣</span>
        </div>
        <div class="coupon-right">
          <h4>{{ c.title }}</h4>
          <p class="merchant-name" v-if="c.merchantName">适用商家：{{ c.merchantName }}</p>
          <div class="coupon-tags">
            <span class="tag">{{ c.type === 1 ? '代金券' : '折扣券' }}</span>
            <span class="tag seckill-tag" v-if="c.couponType === 1">秒杀</span>
          </div>
          <p v-if="c.threshold > 0">满{{ c.threshold }}元可用</p>
          <p class="coupon-original" v-if="c.couponType === 1 && c.seckillInfo">
            秒杀购入价 ¥{{ c.seckillInfo.seckillPrice }}
          </p>
          <p class="coupon-desc" v-if="c.description">{{ c.description }}</p>
          <span class="coupon-date">{{ isUsed(c) ? `使用时间 ${formatTime(c.usedAt)}` : formatRange(c.startTime, c.endTime) }}</span>
          <div class="coupon-actions" v-if="c.merchantId && !isUsed(c)">
            <van-button size="small" type="primary" plain round @click="useCoupon(c)">去使用</van-button>
          </div>
        </div>
        <div class="coupon-status">{{ isUsed(c) ? '已使用' : '待使用' }}</div>
      </div>
    </template>
  </div>
</template>

<script setup>
import { computed, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getMyCouponsApi } from '../api/coupon'

const router = useRouter()
const coupons = ref([])
const loading = ref(false)
const activeTab = ref('unused')

const unusedCoupons = computed(() => coupons.value.filter(c => !isUsed(c)))
const usedCoupons = computed(() => coupons.value.filter(c => isUsed(c)))
const filteredCoupons = computed(() => activeTab.value === 'used' ? usedCoupons.value : unusedCoupons.value)

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMyCouponsApi()
    coupons.value = res.data
  } catch { showToast('加载失败') }
  finally { loading.value = false }
})

function useCoupon(coupon) {
  router.push(`/merchant/${coupon.merchantId}`)
}

function isUsed(coupon) {
  return Number(coupon.userCouponStatus) === 1
}

function formatTime(value) {
  if (!value) return ''
  return value.substring(0, 16).replace('T', ' ')
}

function formatRange(start, end) {
  if (!start && !end) return '暂无有效期'
  if (!start) return `有效期至 ${formatTime(end)}`
  if (!end) return `${formatTime(start)} 起可用`
  return `${formatTime(start)} 至 ${formatTime(end)}`
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.coupon-card {
  width: calc(100% - 44px);
  max-width: 420px;
  margin: 12px auto;
  background: #fff;
  border-radius: 8px;
  display: flex;
  overflow: hidden;
  position: relative;
}
.coupon-card.seckill { border: 1px solid #ff6034; }
.coupon-card.used {
  filter: grayscale(1);
  opacity: 0.72;
}
.coupon-left {
  width: 82px;
  background: linear-gradient(135deg, #ff6034, #ee0a24);
  color: #fff;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  padding: 16px 8px;
}
.coupon-card.seckill .coupon-left { background: linear-gradient(135deg, #f5a623, #ee0a24); }
.coupon-value { font-size: 22px; font-weight: 700; }
.coupon-label { font-size: 11px; opacity: 0.8; margin-top: 4px; }
.coupon-right {
  flex: 1;
  min-width: 0;
  padding: 14px 14px 14px 12px;
}
.coupon-right h4 { font-size: 15px; margin-bottom: 4px; }
.coupon-right p { font-size: 12px; color: #999; margin-bottom: 4px; }
.merchant-name { color: #646566 !important; }
.coupon-actions { margin-top: 10px; }
.coupon-tags { margin-bottom: 4px; }
.tag { background: #f0f0f0; color: #666; font-size: 11px; padding: 1px 6px; border-radius: 3px; margin-right: 4px; }
.seckill-tag { background: #fff0f0; color: #ee0a24; }
.coupon-original { text-decoration: line-through; color: #ccc !important; }
.coupon-desc { color: #666 !important; }
.coupon-date { font-size: 12px; color: #ee0a24; }
.coupon-status {
  position: absolute;
  top: 8px; right: 8px;
  font-size: 11px;
  color: #07c160;
  border: 1px solid #07c160;
  padding: 2px 6px;
  border-radius: 4px;
}
.coupon-card.used .coupon-status {
  color: #969799;
  border-color: #c8c9cc;
}
</style>
