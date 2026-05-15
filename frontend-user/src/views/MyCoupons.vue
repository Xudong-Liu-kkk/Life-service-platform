<template>
  <div class="page">
    <van-nav-bar title="我的优惠券" left-text="返回" left-arrow @click-left="$router.back()" />

    <div v-if="loading" style="text-align:center;padding:40px">
      <van-loading size="24" />
    </div>

    <div v-else-if="coupons.length === 0">
      <van-empty description="还没有优惠券" />
    </div>

    <div v-for="c in coupons" :key="c.id" class="coupon-card" :class="{ seckill: c.couponType === 1 }">
      <div class="coupon-left">
        <span class="coupon-value">
          &yen;{{ c.couponType === 1 && c.seckillInfo ? c.seckillInfo.seckillPrice : c.discountValue }}
        </span>
        <span class="coupon-label">{{ c.couponType === 1 ? '秒杀' : '领取' }}</span>
      </div>
      <div class="coupon-right">
        <h4>{{ c.title }}</h4>
        <div class="coupon-tags">
          <span class="tag">{{ c.type === 1 ? '代金券' : '折扣券' }}</span>
          <span class="tag seckill-tag" v-if="c.couponType === 1">秒杀</span>
        </div>
        <p v-if="c.threshold > 0">满{{ c.threshold }}元可用</p>
        <!-- 秒杀券显示原价 -->
        <p class="coupon-original" v-if="c.couponType === 1">原价 ¥{{ c.discountValue }}</p>
        <p class="coupon-desc" v-if="c.description">{{ c.description }}</p>
        <span class="coupon-date">有效期至 {{ c.endTime?.substring(0, 10) }}</span>
      </div>
      <div class="coupon-status">已领</div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { showToast } from 'vant'
import { getMyCouponsApi } from '../api/coupon'

const coupons = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMyCouponsApi()
    coupons.value = res.data
  } catch { showToast('加载失败') }
  finally { loading.value = false }
})
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.coupon-card {
  margin: 12px 16px;
  background: #fff;
  border-radius: 8px;
  display: flex;
  overflow: hidden;
  position: relative;
}
.coupon-card.seckill { border: 1px solid #ff6034; }
.coupon-left {
  width: 90px;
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
  padding: 16px;
}
.coupon-right h4 { font-size: 15px; margin-bottom: 4px; }
.coupon-right p { font-size: 12px; color: #999; margin-bottom: 4px; }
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
</style>
