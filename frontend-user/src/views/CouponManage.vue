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
        <div class="c-type">{{ c.couponType === 1 ? '秒杀' : '普通' }}</div>
        <h4>{{ c.title }}</h4>
        <p>类别：{{ typeMap[c.type] }}</p>
        <p>面值: ¥{{ c.discountValue }}</p>
        <p v-if="c.threshold > 0">满¥{{ c.threshold }}可用</p>
        <!-- 秒杀券显示库存和秒杀价 -->
        <template v-if="c.couponType === 1 && c.seckillInfo">
          <p>秒杀价: ¥{{ c.seckillInfo.seckillPrice }}</p>
          <p>已抢: {{ c.seckillInfo.soldQty }} / {{ c.seckillInfo.totalQty }}</p>
        </template>
        <p class="c-date">{{ c.startTime?.substring(0,10) }} ~ {{ c.endTime?.substring(0,10) }}</p>
        <van-button size="small" type="danger" plain @click="openDeleteConfirm(c)">删除</van-button>
      </div>
    </div>

    <!-- 创建弹窗 -->
    <van-popup v-model:show="showCreate" position="bottom" round :style="{ height: '80%' }">
      <div class="create-form">
        <h3>创建优惠券</h3>
        <van-form @submit="handleCreate">
          <van-field v-model="form.title" label="标题" placeholder="如：满100减20"
            :rules="[{ required: true, message: '请输入优惠券标题' }]" />

          <!-- 券类型（普通/秒杀） -->
          <van-cell title="券类型" :value="couponTypeMap[form.couponType]" is-link @click="showCouponTypePicker = true" />

          <!-- 券类别（代金券/折扣券） -->
          <van-cell title="券类别" :value="typeMap[form.type]" is-link @click="showTypePicker = true" />

          <van-field v-model="form.discountValue" label="面值" type="number"
            placeholder="优惠金额" :rules="[{ required: true, message: '请输入优惠金额' }]" />
          <van-field v-model="form.threshold" label="门槛" type="number" placeholder="满多少可用（0=无门槛）" />

          <!-- 秒杀券专属字段 -->
          <template v-if="form.couponType === 1">
            <van-field v-model="form.seckillPrice" label="秒杀价" type="number"
              placeholder="秒杀价格" :rules="[{ required: true, message: '秒杀券必须设置秒杀价格' }]" />
            <van-field v-model="form.seckillTotalQty" label="库存" type="digit"
              placeholder="秒杀总量" :rules="[{ required: true, message: '秒杀券必须设置库存' }]" />
            <van-field v-model="form.seckillStartTime" label="秒杀开始时间" type="datetime-local" />
            <van-field v-model="form.seckillEndTime" label="秒杀结束时间" type="datetime-local" />
          </template>

          <van-field v-model="form.startTime" label="优惠券开始" type="datetime-local" />
          <van-field v-model="form.endTime" label="优惠券结束" type="datetime-local" />
          <van-field v-model="form.description" label="说明" placeholder="使用须知" />

          <van-button type="primary" block round native-type="submit" :loading="creating" style="margin:16px 0">
            创建
          </van-button>
        </van-form>
      </div>
    </van-popup>

    <!-- 券类型选择（普通/秒杀） -->
    <van-action-sheet v-model:show="showCouponTypePicker" title="选择券类型" :actions="couponTypeActions"
      @select="onCouponTypeSelect" />

    <!-- 券类别选择（代金券/折扣券） -->
    <van-action-sheet v-model:show="showTypePicker" title="选择券类别" :actions="typeActions"
      @select="onTypeSelect" />

    <!-- 删除确认 -->
    <van-popup v-model:show="showDeleteConfirm" position="bottom" round>
      <div class="delete-sheet">
        <div class="delete-handle"></div>
        <div class="delete-icon">!</div>
        <h3>删除优惠券</h3>
        <p class="delete-title">{{ pendingDeleteCoupon?.title || '该优惠券' }}</p>
        <p class="delete-desc">删除后用户将无法继续领取，已领取记录不会在这里展示。</p>
        <div class="delete-actions">
          <van-button block plain round :disabled="deleting" @click="closeDeleteConfirm">取消</van-button>
          <van-button block round type="danger" :loading="deleting" @click="confirmDelete">确认删除</van-button>
        </div>
      </div>
    </van-popup>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { getCouponListApi, createCouponApi, deleteCouponApi } from '../api/coupon'
import { toast, errorToast } from '../utils/toast'

const route = useRoute()
const merchantId = parseInt(route.query.merchantId)

const coupons = ref([])
const loading = ref(false)
const creating = ref(false)
const showCreate = ref(false)
const showTypePicker = ref(false)
const showCouponTypePicker = ref(false)
const showDeleteConfirm = ref(false)
const deleting = ref(false)
const pendingDeleteCoupon = ref(null)

const typeMap = { 1: '代金券', 2: '折扣券' }
const typeActions = [
  { name: '代金券（直接抵扣）', value: 1 },
  { name: '折扣券（按折扣计算）', value: 2 }
]

const couponTypeMap = { 0: '普通券', 1: '秒杀券' }
const couponTypeActions = [
  { name: '普通优惠券（不限量，用户免费领取）', value: 0 },
  { name: '秒杀优惠券（限量抢购，需设置库存和秒杀价）', value: 1 }
]

const form = reactive({
  couponType: 0,
  type: 1,
  title: '',
  discountValue: '',
  threshold: '',
  startTime: '',
  endTime: '',
  description: '',
  // 秒杀券专属
  seckillPrice: '',
  seckillTotalQty: '',
  seckillStartTime: '',
  seckillEndTime: ''
})

onMounted(() => { loadCoupons() })

async function loadCoupons() {
  loading.value = true
  try {
    const res = await getCouponListApi(merchantId)
    coupons.value = res.data || []
  } catch { toast('加载失败') } finally { loading.value = false }
}

function onTypeSelect(action) {
  form.type = action.value
  showTypePicker.value = false
}

function onCouponTypeSelect(action) {
  form.couponType = action.value
  showCouponTypePicker.value = false
}

async function handleCreate() {
  creating.value = true
  try {
    const data = {
      merchantId,
      title: form.title,
      type: form.type,
      couponType: form.couponType,
      discountValue: parseFloat(form.discountValue),
      threshold: parseFloat(form.threshold) || 0,
      startTime: form.startTime,
      endTime: form.endTime,
      description: form.description
    }
    // 秒杀券附带专属字段
    if (form.couponType === 1) {
      data.seckillPrice = parseFloat(form.seckillPrice)
      data.seckillTotalQty = parseInt(form.seckillTotalQty)
      data.seckillStartTime = form.seckillStartTime || form.startTime
      data.seckillEndTime = form.seckillEndTime || form.endTime
    }
    await createCouponApi(data)
    toast('创建成功')
    showCreate.value = false
    // 重置表单
    Object.assign(form, {
      couponType: 0, type: 1, title: '', discountValue: '', threshold: '',
      startTime: '', endTime: '', description: '',
      seckillPrice: '', seckillTotalQty: '', seckillStartTime: '', seckillEndTime: ''
    })
    loadCoupons()
  } catch (err) { errorToast(err, '创建失败') } finally { creating.value = false }
}

function openDeleteConfirm(coupon) {
  pendingDeleteCoupon.value = coupon
  showDeleteConfirm.value = true
}

function closeDeleteConfirm() {
  if (deleting.value) return
  showDeleteConfirm.value = false
  pendingDeleteCoupon.value = null
}

async function confirmDelete() {
  if (!pendingDeleteCoupon.value) return
  deleting.value = true
  try {
    await deleteCouponApi(pendingDeleteCoupon.value.id)
    toast('已删除')
    showDeleteConfirm.value = false
    pendingDeleteCoupon.value = null
    loadCoupons()
  } catch (err) { errorToast(err, '删除失败') }
  finally { deleting.value = false }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.loading { text-align:center; padding:60px 0; }
.coupon-list { padding:12px 16px; }
.coupon-card { background:#fff; border-radius:10px; padding:16px; margin-bottom:12px; position:relative; }
.c-type { position:absolute; top:12px; right:12px; color:#fff; font-size:11px; padding:2px 8px; border-radius:10px; }
.coupon-card .c-type { background:#ee0a24; }
.coupon-card h4 { font-size:16px; margin-bottom:6px; }
.coupon-card p { font-size:13px; color:#666; margin-top:2px; }
.c-date { color:#999 !important; font-size:12px !important; }
.create-form { padding:20px; height:100%; overflow-y:auto; }
.create-form h3 { font-size:18px; margin-bottom:16px; text-align:center; }
.delete-sheet { padding: 10px 20px 20px; text-align: center; background: #fff; }
.delete-handle { width: 36px; height: 4px; margin: 0 auto 18px; background: #dcdee0; border-radius: 999px; }
.delete-icon {
  width: 42px; height: 42px; margin: 0 auto 12px;
  display: flex; align-items: center; justify-content: center;
  color: #ee0a24; font-size: 24px; font-weight: 700;
  background: #fff1f2; border-radius: 50%;
}
.delete-sheet h3 { font-size: 18px; margin-bottom: 8px; color: #323233; }
.delete-title { font-size: 15px; font-weight: 600; color: #323233; margin-bottom: 6px; }
.delete-desc { font-size: 13px; line-height: 19px; color: #969799; margin-bottom: 18px; }
.delete-actions { display: grid; grid-template-columns: 1fr 1fr; gap: 10px; }
</style>
