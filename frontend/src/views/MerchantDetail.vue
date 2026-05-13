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

    <!-- 加载中 -->
    <van-skeleton v-if="!merchant.id" title avatar :row="4" style="margin-top:30px" />
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { showToast } from 'vant'
import { getMerchantDetailApi } from '../api/merchant'

const route = useRoute()
const merchant = ref({})
const defaultCover = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

onMounted(async () => {
  try {
    const res = await getMerchantDetailApi(route.params.id)
    merchant.value = res.data
  } catch {
    showToast('加载失败')
  }
})
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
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
</style>
