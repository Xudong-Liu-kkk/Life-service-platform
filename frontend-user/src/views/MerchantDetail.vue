<template>
  <div class="page">
    <van-nav-bar title="商家详情" left-text="返回" left-arrow @click-left="$router.back()" />

    <!-- 封面 -->
    <van-image :src="merchant.coverImage || defaultCover" width="100%" height="200" fit="cover" />

    <!-- 基本信息 -->
    <div class="section">
      <h2>{{ merchant.name }}</h2>
      <van-tag type="primary">{{ merchant.categoryName }}</van-tag>
    </div>

    <van-cell-group inset>
      <van-cell icon="location-o" :title="merchant.address" label="地址" />
      <van-cell icon="phone-o" :title="merchant.phone" label="电话" />
      <van-cell v-if="merchant.businessHours" icon="clock-o" :title="merchant.businessHours" label="营业时间" />
    </van-cell-group>

    <!-- 简介 -->
    <div class="desc-section" v-if="merchant.description">
      <h3>商家简介</h3>
      <p>{{ merchant.description }}</p>
    </div>

    <!-- ===== 预约按钮 ===== -->
    <div class="booking-bar">
      <van-button type="primary" block round @click="showBookingPopup = true">立即预约</van-button>
    </div>
    <van-popup v-model:show="showBookingPopup" position="bottom" round :style="{ padding: '20px' }">
      <h3 style="margin-bottom:16px">预约 {{ merchant.name }}</h3>
      <van-form @submit="handleBooking">
        <van-field v-model="bookingForm.contactName" label="联系人" placeholder="请输入姓名"
          :rules="[{ required: true, message: '请输入联系人姓名' }]" />
        <van-field v-model="bookingForm.contactPhone" label="手机号" placeholder="请输入手机号"
          type="tel" :rules="[{ required: true, message: '请输入手机号' }]" />
        <van-field v-model="bookingForm.guestCount" label="人数" type="digit"
          :rules="[{ required: true, message: '请输入预约人数' }]" />
        <van-field v-model="bookingForm.bookingTime" label="预约时间" type="datetime-local"
          :rules="[{ required: true, message: '请选择预约时间' }]" />
        <van-field v-model="bookingForm.remark" label="备注" placeholder="如有特殊需求请注明" />
        <van-button type="primary" block round native-type="submit" :loading="bookingSubmitting"
          style="margin-top:12px">提交预约</van-button>
      </van-form>
    </van-popup>

    <!-- ===== 优惠券 ===== -->
    <div class="coupon-section" v-if="coupons.length > 0">
      <h3>优惠券</h3>
      <div class="coupon-list">
        <div v-for="c in coupons" :key="c.id" class="coupon-item" :class="{ seckill: c.couponType === 1 }">
          <div class="coupon-info">
            <div class="coupon-left">
              <span class="coupon-v">
                &yen;{{ c.couponType === 1 && c.seckillInfo ? c.seckillInfo.seckillPrice : c.discountValue }}
              </span>
              <span class="coupon-label" v-if="c.couponType === 1">秒杀</span>
              <span class="coupon-label" v-else>领取</span>
            </div>
            <div class="coupon-right">
              <span class="coupon-title">{{ c.title }}</span>
              <span class="coupon-desc" v-if="c.threshold > 0">满¥{{ c.threshold }}可用</span>
              <span class="coupon-desc" v-if="c.couponType === 1 && c.seckillInfo">
                原价 ¥{{ c.discountValue }} · 已抢 {{ c.seckillInfo.soldQty }}/{{ c.seckillInfo.totalQty }}
              </span>
            </div>
          </div>
          <!-- 普通券：领取按钮 -->
          <template v-if="c.couponType === 0">
            <van-button size="small" :type="c.claimed ? 'default' : 'primary'"
              :disabled="c.claimed" @click="handleClaim(c.id)">
              {{ c.claimed ? '已领取' : '立即领取' }}
            </van-button>
          </template>
          <!-- 秒杀券：抢购按钮（多状态） -->
          <template v-else>
            <van-button size="small"
              :type="seckillBtnType(c)"
              :disabled="seckillBtnDisabled(c)"
              :loading="grabbingId === c.id"
              @click="handleSeckill(c)">
              {{ seckillBtnText(c) }}
            </van-button>
          </template>
        </div>
      </div>
    </div>

    <!-- ===== 发表评价 ===== -->
    <div class="review-form">
      <h3>写评价</h3>
      <div class="rating-row">
        <span>评分：</span>
        <van-rate v-model="form.rating" :size="20" />
        <span class="rating-text">{{ form.rating }} 星</span>
      </div>
      <van-field
        v-model="form.content"
        type="textarea"
        rows="3"
        placeholder="分享你的体验..."
        maxlength="500"
        show-word-limit
      />
      <van-button type="primary" block round :loading="submitting" @click="handleSubmit" style="margin-top:12px">
        发表评价
      </van-button>
    </div>

    <!-- ===== 评价列表 ===== -->
    <div class="review-list">
      <h3>用户评价（{{ total }}）</h3>

      <div v-if="reviews.length === 0 && !loading" class="empty">
        <p>暂无评价，快来第一个评价吧</p>
      </div>

      <div v-for="item in reviews" :key="item.id" class="review-item">
        <div class="review-header">
          <div>
            <span class="review-user">{{ item.userName }}</span>
            <van-rate v-model="item.rating" :size="12" readonly />
          </div>
          <van-icon
            v-if="item.userId == currentUserId"
            name="delete-o"
            color="#999"
            @click="handleDelete(item.id)"
          />
        </div>
        <p class="review-content" v-if="item.content">{{ item.content }}</p>
        <span class="review-time">{{ item.createdAt?.substring(0, 10) }}</span>
      </div>

      <van-button
        v-if="hasMore"
        type="default"
        block
        :loading="loading"
        @click="loadReviews"
        style="margin-top:8px"
      >加载更多</van-button>
    </div>

    <!-- 加载中 -->
    <van-skeleton v-if="!merchant.id" title avatar :row="4" style="margin-top:30px" />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showConfirmDialog } from 'vant'
import { getMerchantDetailApi } from '../api/merchant'
import { getReviewListApi, createReviewApi, deleteReviewApi } from '../api/review'
import { getCouponListApi, claimCouponApi } from '../api/coupon'
import { grabSeckillApi } from '../api/seckill'
import { createBookingApi } from '../api/booking'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const router = useRouter()
const merchant = ref({})
const reviews = ref([])
const coupons = ref([])
const grabbingId = ref(null)  // 正在抢购中的 couponId
const showBookingPopup = ref(false)
const bookingSubmitting = ref(false)

const bookingForm = reactive({
  contactName: '',
  contactPhone: '',
  guestCount: 2,
  bookingTime: '',
  remark: ''
})
const loading = ref(false)
const submitting = ref(false)
const total = ref(0)
const page = ref(1)
const hasMore = ref(false)
const currentUserId = ref(0)
const defaultCover = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

const form = reactive({
  rating: 5,
  content: ''
})

onMounted(async () => {
  try {
    const res = await getMerchantDetailApi(route.params.id)
    merchant.value = res.data
    // 从 localStorage 简单获取 userId（access_token 的 payload 里的 userId）
    try {
      const token = localStorage.getItem('accessToken')
      if (token) {
        const payload = JSON.parse(atob(token.split('.')[1]))
        currentUserId.value = payload.userId
      }
    } catch { /* ignore */ }
    loadCoupons()
    loadReviews()
  } catch {
    toast('加载失败')
  }
})

async function loadCoupons() {
  try {
    const res = await getCouponListApi(route.params.id)
    coupons.value = res.data
  } catch { /* ignore */ }
}

async function handleClaim(couponId) {
  try {
    await claimCouponApi(couponId)
    toast('领取成功')
    const c = coupons.value.find(item => item.id === couponId)
    if (c) c.claimed = true
    loadCoupons()
  } catch (err) { errorToast(err, '领取失败') }
}

// ========== 秒杀按钮逻辑 ==========

/** 秒杀按钮文字 */
function seckillBtnText(c) {
  if (c.claimed) return '已抢到'
  const info = c.seckillInfo
  if (!info) return '立即抢购'
  if (info.status === 2) return '未开始'
  if (info.status === 0) return '已结束'
  if (info.soldQty >= info.totalQty) return '已抢光'
  return '立即抢购'
}

/** 秒杀按钮类型 */
function seckillBtnType(c) {
  if (c.claimed || (c.seckillInfo && (c.seckillInfo.status !== 1 || c.seckillInfo.soldQty >= c.seckillInfo.totalQty))) return 'default'
  return 'danger'
}

/** 秒杀按钮是否禁用 */
function seckillBtnDisabled(c) {
  if (c.claimed) return true
  const info = c.seckillInfo
  if (!info) return true
  if (info.status !== 1) return true      // 未开始 或 已结束
  if (info.soldQty >= info.totalQty) return true  // 已抢光
  return false
}

/** 秒杀抢购 */
async function handleSeckill(c) {
  grabbingId.value = c.id
  try {
    const res = await grabSeckillApi(c.id)
    const data = res.data
    if (data.code === 0) {
      toast('抢购成功！')
      c.claimed = true
      if (c.seckillInfo) c.seckillInfo.soldQty++
      // 跳转到订单页
      setTimeout(() => router.push('/my/orders'), 800)
    } else {
      toast(data.message, '抢购失败')
    }
  } catch (err) {
    errorToast(err, '抢购失败')
  } finally {
    grabbingId.value = null
  }
}

async function handleBooking() {
  bookingSubmitting.value = true
  try {
    await createBookingApi({
      merchantId: parseInt(route.params.id),
      contactName: bookingForm.contactName,
      contactPhone: bookingForm.contactPhone,
      guestCount: parseInt(bookingForm.guestCount),
      bookingTime: bookingForm.bookingTime,
      remark: bookingForm.remark
    })
    toast('预约成功，等待商家确认')
    showBookingPopup.value = false
  } catch (err) { errorToast(err, '预约失败') }
  finally { bookingSubmitting.value = false }
}

async function loadReviews() {
  if (loading.value) return
  loading.value = true
  try {
    const res = await getReviewListApi({
      merchantId: route.params.id,
      page: page.value,
      size: 10
    })
    reviews.value.push(...res.data.records)
    total.value = res.data.total
    hasMore.value = res.data.records.length >= 10
    page.value++
  } catch {
    toast('加载评价失败')
  } finally {
    loading.value = false
  }
}

async function handleSubmit() {
  if (form.rating < 1) { toast('请打分'); return }
  submitting.value = true
  try {
    const res = await createReviewApi({
      merchantId: parseInt(route.params.id),
      rating: form.rating,
      content: form.content
    })
    reviews.value.unshift(res.data)
    total.value++
    form.content = ''
    form.rating = 5
    toast('评价成功')
  } catch (err) {
    errorToast(err, '评价失败')
  } finally {
    submitting.value = false
  }
}

async function handleDelete(reviewId) {
  try {
    await showConfirmDialog({ title: '提示', message: '确定删除此评价？' })
  } catch { return }

  try {
    await deleteReviewApi(reviewId)
    reviews.value = reviews.value.filter(r => r.id !== reviewId)
    total.value--
    toast('已删除')
  } catch (err) {
    errorToast(err, '删除失败')
  }
}
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
  padding-bottom: 40px;
}

.section {
  padding: 16px;
  background: #fff;
}
.section h2 {
  font-size: 20px;
  margin-bottom: 8px;
}

.desc-section {
  padding: 16px;
  margin-top: 12px;
  background: #fff;
}
.desc-section h3 {
  font-size: 15px;
  margin-bottom: 8px;
}
.desc-section p {
  font-size: 14px;
  color: #666;
  line-height: 1.7;
}

/* 评价表单 */
.review-form {
  margin-top: 12px;
  padding: 16px;
  background: #fff;
}
.review-form h3 {
  font-size: 16px;
  margin-bottom: 12px;
}
.rating-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.rating-text {
  font-size: 13px;
  color: #999;
}

/* 评价列表 */
.review-list {
  margin-top: 12px;
  padding: 16px;
  background: #fff;
}
.review-list h3 {
  font-size: 16px;
  margin-bottom: 12px;
}
.empty {
  text-align: center;
  padding: 30px;
  color: #999;
}
.review-item {
  padding: 12px 0;
  border-bottom: 1px solid #f0f0f0;
}
.review-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 6px;
}
.review-user {
  font-size: 14px;
  font-weight: 500;
  color: #1989fa;
  margin-right: 8px;
}
.review-content {
  font-size: 14px;
  color: #333;
  line-height: 1.6;
  margin-bottom: 4px;
}
.review-time {
  font-size: 12px;
  color: #999;
}

.booking-bar {
  margin: 12px 16px;
}

.coupon-section {
  margin-top: 12px;
  padding: 16px;
  background: #fff;
}
.coupon-section h3 { font-size:16px; margin-bottom:12px; }
.coupon-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 0;
  border-bottom: 1px solid #f0f0f0;
}
.coupon-item.seckill { background: #fff5f5; margin: 0 -16px; padding: 10px 16px; border-radius: 8px; }
.coupon-info { display: flex; align-items: center; gap: 12px; }
.coupon-left {
  width: 64px; height: 48px;
  background: linear-gradient(135deg, #ff6034, #ee0a24);
  border-radius: 6px; display: flex;
  flex-direction: column; align-items: center; justify-content: center;
}
.coupon-item.seckill .coupon-left { background: linear-gradient(135deg, #f5a623, #ee0a24); }
.coupon-v { color:#fff; font-size:16px; font-weight:700; }
.coupon-label { color:rgba(255,255,255,0.9); font-size:10px; }
.coupon-right { display: flex; flex-direction: column; }
.coupon-title { font-size:14px; font-weight:500; }
.coupon-desc { font-size:11px; color:#999; margin-top:2px; }
</style>
