<template>
  <div class="page">
    <van-nav-bar title="团购套餐管理" left-text="返回" left-arrow @click-left="$router.back()">
      <template #right>
        <van-icon name="add-o" size="20" @click="showCreate = true" />
      </template>
    </van-nav-bar>

    <van-loading v-if="loading" size="24" class="loading" />
    <van-empty v-else-if="packages.length === 0" description="还没有团购套餐" />

    <div v-else class="package-list">
      <div v-for="item in packages" :key="item.id" class="package-card">
        <div class="package-main">
          <div>
            <h4>{{ item.title }}</h4>
            <p>{{ item.content }}</p>
          </div>
          <div class="price">
            <strong>&yen;{{ money(item.salePrice) }}</strong>
            <span>&yen;{{ money(item.originalPrice) }}</span>
          </div>
        </div>
        <div class="meta">
          <span>库存 {{ item.stock }}</span>
          <span>已售 {{ item.soldCount }}</span>
          <span :class="{ off: item.status === 0 }">{{ item.status === 1 ? '上架中' : '已下架' }}</span>
        </div>
        <van-button v-if="item.status === 1" size="small" plain type="danger" @click="handleOffline(item)">下架</van-button>
      </div>
    </div>

    <van-popup v-model:show="showCreate" position="bottom" round :style="{ height: '82%' }">
      <div class="create-form">
        <h3>创建团购套餐</h3>
        <van-form @submit="handleCreate">
          <van-field v-model="form.title" label="名称" placeholder="如：双人火锅套餐" :rules="[{ required: true, message: '请输入套餐名称' }]" />
          <van-field v-model="form.content" label="内容" type="textarea" rows="3" placeholder="套餐包含哪些内容" :rules="[{ required: true, message: '请输入套餐内容' }]" />
          <van-field v-model="form.originalPrice" label="原价" type="number" placeholder="原价" :rules="[{ required: true, message: '请输入原价' }]" />
          <van-field v-model="form.salePrice" label="团购价" type="number" placeholder="团购价" :rules="[{ required: true, message: '请输入团购价' }]" />
          <van-field v-model="form.stock" label="库存" type="digit" placeholder="库存" :rules="[{ required: true, message: '请输入库存' }]" />
          <van-field v-model="form.startTime" label="开始时间" type="datetime-local" :rules="[{ required: true, message: '请选择开始时间' }]" />
          <van-field v-model="form.endTime" label="结束时间" type="datetime-local" :rules="[{ required: true, message: '请选择结束时间' }]" />
          <van-button block round type="primary" native-type="submit" :loading="creating" style="margin-top:16px">创建</van-button>
        </van-form>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { createGroupPackageApi, getManageGroupPackagesApi, offlineGroupPackageApi } from '../api/groupPackage'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const merchantId = Number(route.query.merchantId)
const packages = ref([])
const loading = ref(false)
const creating = ref(false)
const showCreate = ref(false)
const form = reactive({
  title: '',
  content: '',
  originalPrice: '',
  salePrice: '',
  stock: '',
  startTime: '',
  endTime: ''
})

onMounted(loadPackages)

async function loadPackages() {
  loading.value = true
  try {
    const res = await getManageGroupPackagesApi(merchantId)
    packages.value = res.data || []
  } catch (err) {
    errorToast(err, '加载失败')
  } finally {
    loading.value = false
  }
}

async function handleCreate() {
  creating.value = true
  try {
    await createGroupPackageApi({
      merchantId,
      title: form.title,
      content: form.content,
      originalPrice: Number(form.originalPrice),
      salePrice: Number(form.salePrice),
      stock: Number(form.stock),
      startTime: form.startTime,
      endTime: form.endTime
    })
    toast('创建成功')
    showCreate.value = false
    Object.assign(form, { title: '', content: '', originalPrice: '', salePrice: '', stock: '', startTime: '', endTime: '' })
    loadPackages()
  } catch (err) {
    errorToast(err, '创建失败')
  } finally {
    creating.value = false
  }
}

async function handleOffline(item) {
  try {
    await offlineGroupPackageApi(item.id)
    toast('已下架')
    loadPackages()
  } catch (err) {
    errorToast(err, '下架失败')
  }
}

function money(value) {
  return Number(value || 0).toFixed(2)
}
</script>

<style scoped>
.page { min-height: 100vh; background: #f7f8fa; }
.loading { text-align:center; padding:60px 0; }
.package-list { padding: 12px 16px; }
.package-card { background:#fff; border-radius:10px; padding:16px; margin-bottom:12px; }
.package-main { display:flex; justify-content:space-between; gap:12px; }
.package-main h4 { font-size:16px; margin-bottom:5px; }
.package-main p { font-size:13px; color:#646566; line-height:1.5; }
.price { text-align:right; white-space:nowrap; }
.price strong { display:block; color:#ee0a24; font-size:20px; }
.price span { font-size:12px; color:#c8c9cc; text-decoration:line-through; }
.meta { display:flex; gap:8px; flex-wrap:wrap; margin:12px 0; }
.meta span { font-size:12px; color:#646566; background:#f2f3f5; padding:3px 7px; border-radius:4px; }
.meta span.off { color:#ee0a24; background:#fff1f0; }
.create-form { padding:20px; height:100%; overflow-y:auto; }
.create-form h3 { text-align:center; font-size:18px; margin-bottom:16px; }
</style>
