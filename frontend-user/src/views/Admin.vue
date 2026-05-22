<template>
  <div class="page">
    <van-nav-bar title="管理后台" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-tabs v-model:active="activeTab">
      <van-tab title="待审核">
        <van-pull-refresh v-model="refreshing" @refresh="loadPending">
          <div v-if="merchants.length === 0 && !loading">
            <van-empty description="没有待审核商家" />
          </div>
          <van-cell v-for="m in merchants" :key="m.id">
            <template #title>
              <span>{{ m.name }}</span>
              <van-tag type="warning" size="mini" style="margin-left:6px">{{ m.categoryName }}</van-tag>
            </template>
            <template #label>
              <div>{{ m.address }}</div>
              <div style="margin-top:4px">{{ m.phone }} | {{ m.getBusinessHours ? m.getBusinessHours() : '未设置' }}</div>
              <div v-if="m.description" style="color:#999;margin-top:4px">{{ m.description }}</div>
            </template>
            <template #value>
              <van-button type="success" size="small" @click.stop="review(m.id, 1)">通过</van-button>
              <van-button type="danger" size="small" @click.stop="review(m.id, 2)" style="margin-left:6px">拒绝</van-button>
            </template>
          </van-cell>
        </van-pull-refresh>
      </van-tab>

      <van-tab title="已通过">
        <van-pull-refresh v-model="refreshing2" @refresh="loadApproved">
          <van-cell v-for="m in approved" :key="m.id" :title="m.name"
            :label="m.categoryName + ' · ' + m.address">
            <template #value>
              <van-tag type="success">已通过</van-tag>
            </template>
          </van-cell>
          <van-empty v-if="approved.length === 0" description="无数据" />
        </van-pull-refresh>
      </van-tab>
    </van-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import request from '../api/request'
import { errorToast, toast } from '../utils/toast'

const activeTab = ref(0)
const merchants = ref([])
const approved = ref([])
const loading = ref(false)
const refreshing = ref(false)
const refreshing2 = ref(false)

onMounted(() => { loadPending() })

async function loadPending() {
  loading.value = true
  try {
    const res = await request.get('/admin/merchants', { params: { status: 0, size: 50 } })
    merchants.value = res.data.records
  } catch (err) { errorToast(err, '加载失败') }
  finally { loading.value = refreshing.value = false }
}

async function loadApproved() {
  try {
    const res = await request.get('/admin/merchants', { params: { status: 1, size: 50 } })
    approved.value = res.data.records
  } catch (err) { errorToast(err, '加载失败') }
  finally { refreshing2.value = false }
}

async function review(id, status) {
  try {
    const res = await request.put(`/admin/merchants/${id}`, { status })
    toast(res.message, status === 1 ? '已通过' : '已拒绝')
    loadPending()
  } catch (err) {
    errorToast(err, '操作失败')
  }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
</style>
