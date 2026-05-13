<template>
  <div class="page">
    <van-nav-bar title="我的预约" left-text="返回" left-arrow @click-left="$router.back()" />

    <div v-if="loading" style="text-align:center;padding:40px"><van-loading size="24" /></div>
    <div v-else-if="bookings.length === 0"><van-empty description="暂无预约" /></div>

    <div v-for="b in bookings" :key="b.id" class="booking-item">
      <div class="booking-header">
        <h4>{{ b.merchantName }}</h4>
        <van-tag :type="statusMap[b.status].type" size="small">{{ statusMap[b.status].text }}</van-tag>
      </div>
      <p>{{ b.bookingTime?.replace('T',' ').substring(0,16) }}</p>
      <p>{{ b.guestCount }}人 · {{ b.contactName }} · {{ b.contactPhone }}</p>
      <p v-if="b.remark" class="remark">{{ b.remark }}</p>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { showToast } from 'vant'
import { getMyBookingsApi } from '../api/booking'

const bookings = ref([])
const loading = ref(false)
const statusMap = {
  0: { text: '待确认', type: 'warning' },
  1: { text: '已确认', type: 'success' },
  2: { text: '已取消', type: 'default' },
  3: { text: '已完成', type: 'primary' }
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMyBookingsApi()
    bookings.value = res.data
  } catch { showToast('加载失败') }
  finally { loading.value = false }
})
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.booking-item {
  margin: 12px 16px;
  background: #fff;
  border-radius: 8px;
  padding: 16px;
}
.booking-header { display:flex; justify-content:space-between; align-items:center; margin-bottom:8px }
.booking-header h4 { font-size:16px }
.booking-item p { font-size:13px; color:#666; margin-top:4px }
.remark { color:#999 !important }
</style>
