<template>
  <div class="page">
    <van-nav-bar title="优惠券管理" left-text="返回" left-arrow @click-left="$router.back()">
      <template #right>
        <van-icon name="add-o" size="20" @click="showCreate = true" />
      </template>
    </van-nav-bar>

    <!-- 优惠券列表 -->
    <van-loading v-if="loading" size="24" class="loading" />
    <van-empty v-else-if="coupons.length === 0" description="还没有优惠券" />

    <div v-else class="coupon-list">
      <div v-for="c in coupons" :key="c.id" class="coupon-card">
        <div class="c-type">{{ typeMap[c.type] }}</div>
        <h4>{{ c.title }}</h4>
        <p>面值: ¥{{ c.discountValue }}{{ c.type === 2 ? '折' : '' }}</p>
        <p v-if="c.threshold > 0">满¥{{ c.threshold }}可用</p>
        <p>{{ c.soldQty }}/{{ c.totalQty === -1 ? '∞' : c.totalQty }} 已领</p>
        <p class="c-date">{{ c.startTime?.substring(0,10) }} ~ {{ c.endTime?.substring(0,10) }}</p>
        <van-button size="small" type="danger" plain @click="handleDelete(c.id)">删除</van-button>
      </div>
    </div>

    <!-- 创建弹窗 -->
    <van-popup v-model:show="showCreate" position="bottom" round :style="{ height: '80%' }">
      <div class="create-form">
        <h3>创建优惠券</h3>
        <van-form @submit="handleCreate">
          <van-field v-model="form.title" label="标题" placeholder="如：满100减20"
            :rules="[{ required: true }]" />
          <van-cell title="类型" :value="typeMap[form.type]" is-link @click="showTypePicker = true" />
          <van-field v-model="form.discountValue" label="面值" type="number" placeholder="20"
            :rules="[{ required: true }]" />
          <van-field v-model="form.threshold" label="门槛" type="number" placeholder="满多少可用（0=无门槛）" />
          <van-field v-if="form.type === 2" v-model="form.originalPrice" label="原价" type="number" placeholder="原价" />
          <van-field v-model="form.totalQty" label="总量" type="number" placeholder="-1=不限量" />
          <van-cell title="开始时间" :value="form.startTime || '选择'" is-link @click="showStartPicker = true" />
          <van-cell title="结束时间" :value="form.endTime || '选择'" is-link @click="showEndPicker = true" />
          <van-field v-model="form.description" label="说明" placeholder="使用须知" />

          <van-button type="primary" block round native-type="submit" :loading="creating" style="margin:16px 0">
            创建
          </van-button>
        </van-form>
      </div>
    </van-popup>

    <!-- 类型选择 -->
    <van-popup v-model:show="showTypePicker" position="bottom" round>
      <van-picker :columns="typeOptions" value-key="label" @confirm="onTypeConfirm" @cancel="showTypePicker = false" />
    </van-popup>

    <!-- 时间选择 -->
    <van-popup v-model:show="showStartPicker" position="bottom" round>
      <van-datetime-picker type="datetime" @confirm="onStartConfirm" @cancel="showStartPicker = false" />
    </van-popup>
    <van-popup v-model:show="showEndPicker" position="bottom" round>
      <van-datetime-picker type="datetime" @confirm="onEndConfirm" @cancel="showEndPicker = false" />
    </van-popup>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { showToast, showConfirmDialog } from 'vant'
import request from '../api/request'
import { getCouponListApi } from '../api/coupon'

const route = useRoute()
const merchantId = parseInt(route.query.merchantId)

const coupons = ref([])
const loading = ref(false)
const creating = ref(false)
const showCreate = ref(false)
const showTypePicker = ref(false)
const showStartPicker = ref(false)
const showEndPicker = ref(false)

const typeMap = { 1: '代金券', 2: '折扣券', 3: '团购套餐', 4: '秒杀券' }
const typeOptions = [
  { label: '代金券', value: 1 }, { label: '折扣券', value: 2 },
  { label: '团购套餐', value: 3 }, { label: '秒杀券', value: 4 }
]

const form = reactive({
  type: 1, discountValue: '', threshold: '', originalPrice: '',
  totalQty: '', startTime: '', endTime: '', description: '', title: ''
})

onMounted(() => { loadCoupons() })

async function loadCoupons() {
  loading.value = true
  try {
    const res = await getCouponListApi(merchantId)
    coupons.value = res.data || []
  } catch { showToast('加载失败') } finally { loading.value = false }
}

function onTypeConfirm({ selectedOptions }) {
  form.type = selectedOptions[0].value
  showTypePicker.value = false
}

function onStartConfirm({ selectedValues }) {
  form.startTime = selectedValues.join('-').replace(' ', 'T')
  showStartPicker.value = false
}

function onEndConfirm({ selectedValues }) {
  form.endTime = selectedValues.join('-').replace(' ', 'T')
  showEndPicker.value = false
}

async function handleCreate() {
  creating.value = true
  try {
    await request.post('/coupon', {
      merchantId,
      title: form.title,
      type: form.type,
      discountValue: parseFloat(form.discountValue),
      threshold: parseFloat(form.threshold) || 0,
      originalPrice: form.originalPrice ? parseFloat(form.originalPrice) : null,
      totalQty: form.totalQty ? parseInt(form.totalQty) : -1,
      startTime: form.startTime,
      endTime: form.endTime,
      description: form.description
    })
    showToast('创建成功')
    showCreate.value = false
    Object.assign(form, { title: '', discountValue: '', threshold: '', originalPrice: '', totalQty: '', startTime: '', endTime: '', description: '' })
    loadCoupons()
  } catch (err) { showToast(err.message || '创建失败') } finally { creating.value = false }
}

async function handleDelete(id) {
  try { await showConfirmDialog({ title: '确定删除？' }) } catch { return }
  try {
    await request.delete(`/coupon/${id}`)
    showToast('已删除')
    loadCoupons()
  } catch (err) { showToast(err.message || '删除失败') }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.loading { text-align:center; padding:60px 0; }
.coupon-list { padding:12px 16px; }
.coupon-card { background:#fff; border-radius:10px; padding:16px; margin-bottom:12px; position:relative; }
.c-type { position:absolute; top:12px; right:12px; background:#ee0a24; color:#fff; font-size:11px; padding:2px 8px; border-radius:10px; }
.coupon-card h4 { font-size:16px; margin-bottom:6px; }
.coupon-card p { font-size:13px; color:#666; margin-top:2px; }
.c-date { color:#999 !important; font-size:12px !important; }
.create-form { padding:20px; height:100%; overflow-y:auto; }
.create-form h3 { font-size:18px; margin-bottom:16px; text-align:center; }
</style>
