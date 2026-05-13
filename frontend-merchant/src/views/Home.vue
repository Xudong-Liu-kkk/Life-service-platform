<template>
  <div class="page">
    <van-nav-bar title="我的商家" fixed>
      <template #right>
        <van-icon name="user-o" size="20" @click="$router.push('/profile')" />
      </template>
    </van-nav-bar>

    <div class="content">
      <!-- 入驻按钮 -->
      <van-button type="primary" block round icon="plus" to="/merchant/create" style="margin-bottom:16px">
        入驻新商家
      </van-button>

      <!-- 商家列表 -->
      <div v-if="merchants.length === 0 && !loading" class="empty">
        <van-empty description="还没有商家，快去入驻吧" />
      </div>

      <van-cell
        v-for="item in merchants"
        :key="item.id"
        is-link
        @click="$router.push(`/merchant/${item.id}`)"
      >
        <template #title>
          <span>{{ item.name }}</span>
          <van-tag
            :type="item.status === 1 ? 'success' : item.status === 2 ? 'danger' : 'warning'"
            size="mini"
            style="margin-left:6px"
          >
            {{ item.status === 1 ? '已通过' : item.status === 2 ? '已拒绝' : '审核中' }}
          </van-tag>
        </template>
        <template #label>
          <span>{{ item.categoryName }} · {{ item.address }}</span>
        </template>
      </van-cell>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { showToast } from 'vant'
import { getMerchantListApi } from '../api/merchant'

const merchants = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMerchantListApi({ page: 1, size: 100 })
    merchants.value = res.data.records
  } catch {
    showToast('加载失败')
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.page {
  min-height: 100vh;
  background: #f7f8fa;
}
.content {
  padding: 60px 16px 20px;
}
.empty {
  margin-top: 40px;
}
</style>
