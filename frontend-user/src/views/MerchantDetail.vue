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
          :rules="[{ required: true }]" />
        <van-field v-model="bookingForm.contactPhone" label="手机号" placeholder="请输入手机号"
          type="tel" :rules="[{ required: true }]" />
        <van-field v-model="bookingForm.guestCount" label="人数" type="digit"
          :rules="[{ required: true }]" />
        <van-field v-model="bookingForm.bookingTime" label="预约时间" type="datetime-local"
          :rules="[{ required: true }]" />
        <van-field v-model="bookingForm.remark" label="备注" placeholder="如有特殊需求请注明" />
        <van-button type="primary" block round native-type="submit" :loading="bookingSubmitting"
          style="margin-top:12px">提交预约</van-button>
      </van-form>
    </van-popup>

    <!-- ===== 优惠券 ===== -->
    <div class="coupon-section" v-if="coupons.length > 0">
      <h3>优惠券</h3>
      <div class="coupon-list">
        <div v-for="c in coupons" :key="c.id" class="coupon-item">
          <div>
            <span class="coupon-v">&yen;{{ c.discountValue }}</span>
            <span style="font-size:14px;font-weight:500;margin-left:8px">{{ c.title }}</span>
            <span v-if="c.type === 2" style="color:#ee0a24;font-size:11px;margin-left:4px">秒杀</span>
            <span v-if="c.threshold > 0" style="color:#999;font-size:12px;margin-left:4px">满{{ c.threshold }}减{{ c.discountValue }}</span>
          </div>
          <van-button size="small" :type="c.claimed ? 'default' : 'danger'"
            :disabled="c.claimed" @click="handleClaim(c.id)">
            {{ c.claimed ? '已领取' : '立即领取' }}
          </van-button>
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
import { useRoute } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import { getMerchantDetailApi } from '../api/merchant'
import { getReviewListApi, createReviewApi, deleteReviewApi } from '../api/review'
import { getCouponListApi, claimCouponApi } from '../api/coupon'
import { createBookingApi } from '../api/booking'

const route = useRoute()
const merchant = ref({})
const reviews = ref([])
const coupons = ref([])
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
    showToast('加载失败')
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
    showToast('领取成功')
    loadCoupons()
  } catch (err) { showToast(err.message || '领取失败') }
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
    showToast('预约成功，等待商家确认')
    showBookingPopup.value = false
  } catch (err) { showToast(err.message || '预约失败') }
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
    showToast('加载评价失败')
  } finally {
    loading.value = false
  }
}

async function handleSubmit() {
  if (form.rating < 1) { showToast('请打分'); return }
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
    showToast('评价成功')
  } catch (err) {
    showToast(err.message || '评价失败')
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
    showToast('已删除')
  } catch (err) {
    showToast(err.message || '删除失败')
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
.coupon-v { color:#ee0a24; font-size:18px; font-weight:700; }
</style>
