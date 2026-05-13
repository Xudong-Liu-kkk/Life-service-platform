<template>
  <div class="page">
    <van-nav-bar title="商家信息" left-text="返回" left-arrow @click-left="$router.back()">
      <template #right>
        <van-icon name="edit" size="20" @click="$router.push(`/merchant/${$route.params.id}/edit`)" />
      </template>
    </van-nav-bar>

    <!-- 封面 -->
    <van-image :src="merchant.coverImage || defaultCover" width="100%" height="200" fit="cover" />

    <div class="section">
      <h2>
        {{ merchant.name }}
        <van-tag
          :type="merchant.status === 1 ? 'success' : merchant.status === 2 ? 'danger' : 'warning'"
        >
          {{ merchant.status === 1 ? '已通过' : merchant.status === 2 ? '已拒绝' : '审核中' }}
        </van-tag>
      </h2>
      <van-tag type="primary">{{ merchant.categoryName }}</van-tag>
    </div>

    <van-cell-group inset>
      <van-cell icon="location-o" :title="merchant.address" label="地址" />
      <van-cell icon="phone-o" :title="merchant.phone" label="电话" />
      <van-cell v-if="merchant.businessHours" icon="clock-o" :title="merchant.businessHours" label="营业时间" />
    </van-cell-group>

    <div class="desc-section" v-if="merchant.description">
      <h3>商家简介</h3>
      <p>{{ merchant.description }}</p>
    </div>

    <!-- 评价列表（只读查看） -->
    <div class="review-list">
      <h3>收到的评价（{{ total }}）</h3>

      <div v-if="reviews.length === 0 && !reviewLoading" class="empty">
        <p>暂无评价</p>
      </div>

      <div v-for="item in reviews" :key="item.id" class="review-item">
        <div class="review-header">
          <span class="review-user">{{ item.userName }}</span>
          <van-rate v-model="item.rating" :size="12" readonly />
          <span class="review-date">{{ item.createdAt?.substring(0, 10) }}</span>
        </div>
        <p class="review-content" v-if="item.content">{{ item.content }}</p>
      </div>
    </div>

    <van-skeleton v-if="!merchant.id" title avatar :row="4" style="margin-top:30px" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { showToast } from 'vant'
import { getMerchantDetailApi } from '../api/merchant'
import { getReviewListApi } from '../api/review'

const route = useRoute()
const merchant = ref({})
const reviews = ref([])
const total = ref(0)
const reviewLoading = ref(false)
const defaultCover = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try {
    const res = await getMerchantDetailApi(route.params.id)
    merchant.value = res.data
    loadReviews()
  } catch {
    showToast('加载失败')
  }
})

async function loadReviews() {
  reviewLoading.value = true
  try {
    const res = await getReviewListApi({
      merchantId: route.params.id,
      page: 1,
      size: 50
    })
    reviews.value = res.data.records
    total.value = res.data.total
  } catch { /* ignore */ }
  finally { reviewLoading.value = false }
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
.desc-section h3 { font-size: 15px; margin-bottom: 8px; }
.desc-section p { font-size: 14px; color: #666; line-height: 1.7; }

.review-list {
  margin-top: 12px;
  padding: 16px;
  background: #fff;
}
.review-list h3 { font-size: 16px; margin-bottom: 12px; }
.review-item {
  padding: 12px 0;
  border-bottom: 1px solid #f0f0f0;
}
.review-header {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 6px;
}
.review-user { font-size: 14px; color: #1989fa; }
.review-date { font-size: 12px; color: #ccc; margin-left: auto; }
.review-content { font-size: 14px; color: #333; line-height: 1.6; }
.empty { text-align: center; padding: 30px; color: #999; }
</style>
