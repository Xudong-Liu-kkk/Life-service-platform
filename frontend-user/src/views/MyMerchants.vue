<template>
  <div class="page">
    <van-nav-bar title="我的商家" left-text="返回" left-arrow @click-left="$router.back()" />

    <div class="content">
      <van-button type="primary" block round icon="plus" to="/merchant/create" style="margin-bottom:16px">
        入驻新商家
      </van-button>

      <div v-if="loading" style="text-align:center;padding:40px">
        <van-loading size="24" />
      </div>

      <div v-else-if="merchants.length === 0">
        <van-empty description="还没有商家，快去入驻吧" />
      </div>

      <van-cell v-for="item in merchants" :key="item.id" @click="goDetail(item.id)">
        <template #title>
          <span>{{ item.name }}</span>
          <van-tag
            :type="item.status === 1 ? 'success' : item.status === 2 ? 'danger' : 'warning'"
            size="mini" style="margin-left:6px"
          >{{ item.status === 1 ? '已通过' : item.status === 2 ? '已拒绝' : '审核中' }}</van-tag>
        </template>
        <template #label>
          <div>{{ item.categoryName }} · {{ item.address }}</div>
          <div class="actions" @click.stop>
            <van-button size="mini" type="success" plain @click="$router.push(`/merchant/dashboard?merchantId=${item.id}&name=${encodeURIComponent(item.name)}`)">工作台</van-button>
            <van-button size="mini" type="primary" plain @click="goDetail(item.id)">详情</van-button>
            <van-button size="mini" type="primary" plain @click="$router.push(`/merchant/orders?merchantId=${item.id}&name=${encodeURIComponent(item.name)}`)">订单</van-button>
            <van-button size="mini" type="warning" plain @click="$router.push(`/coupon/manage?merchantId=${item.id}`)">优惠券</van-button>
            <van-button size="mini" type="success" plain @click="$router.push(`/package/manage?merchantId=${item.id}`)">团购套餐</van-button>
            <van-button size="mini" plain @click="$router.push(`/merchant/${item.id}/edit`)">编辑</van-button>
          </div>
        </template>
      </van-cell>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getMyMerchantListApi } from '../api/merchant'

const router = useRouter()
const merchants = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMyMerchantListApi()
    merchants.value = res.data || []
  } catch {
    showToast('加载失败')
  } finally {
    loading.value = false
  }
})

function goDetail(id) {
  router.push(`/merchant/${id}`)
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.content { padding: 16px; }
.actions { display:flex; gap:6px; margin-top:8px; }
</style>
