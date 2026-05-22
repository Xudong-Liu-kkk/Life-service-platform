<template>
  <div class="page">
    <van-nav-bar title="商家入驻" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" class="form">
      <van-cell-group inset>
        <van-field v-model="form.name" label="商家名称" placeholder="请输入商家名称"
          :rules="[{ required: true, message: '请输入商家名称' }]" />

        <van-cell title="所属分类" is-link :value="selectedCategoryName || '请选择分类'"
          :value-style="selectedCategoryName ? '' : 'color:#999'" @click="showPicker = true" />

        <van-field v-model="form.address" label="地址" placeholder="请输入商家地址"
          :rules="[{ required: true, message: '请输入地址' }]" />
        <van-field v-model="form.phone" label="联系电话" placeholder="请输入联系电话" type="tel"
          :rules="[{ required: true, message: '请输入联系电话' }]" />
        <van-field v-model="form.openingTime" label="营业开始" type="time" />
        <van-field v-model="form.closingTime" label="营业结束" type="time" />
        <van-cell title="商家位置" is-link
          :value="form.latitude && form.longitude ? form.latitude.substring(0,7) + ', ' + form.longitude.substring(0,7) : '在地图上选择'"
          :value-style="form.latitude && form.longitude ? '' : 'color:#999'"
          @click="openMapPicker" />
        <van-field v-model="form.description" label="商家简介" type="textarea" rows="3"
          placeholder="介绍一下你的商家..." maxlength="500" show-word-limit />

        <!-- 封面上传（必填） -->
        <div class="upload-row">
          <span class="upload-label"><span class="required">*</span>封面图片</span>
          <van-uploader :after-read="handleCoverUpload" :max-count="1"
            v-model="coverList" @delete="form.coverImage = ''" />
        </div>
        <div class="upload-preview" v-if="form.coverImage">
          <van-image :src="form.coverImage" width="80" height="80" fit="cover" radius="6" />
        </div>
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          提交入驻申请
        </van-button>
      </div>
    </van-form>

    <!-- 分类选择面板 -->
    <van-action-sheet v-model:show="showPicker" title="选择分类">
      <div class="picker-content">
        <div
          v-for="cat in categories" :key="cat.id"
          class="picker-item"
          :class="{ active: form.categoryId === cat.id }"
          @click="selectCategory(cat)"
        >{{ cat.name }}</div>
      </div>
    </van-action-sheet>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { createMerchantApi, getCategoriesApi } from '../api/merchant'
import request from '../api/request'

const router = useRouter()
const loading = ref(false)
const showPicker = ref(false)
const categories = ref([])
const selectedCategoryName = ref('')
const coverList = ref([])

const form = reactive({
  name: '', categoryId: null, address: '', phone: '',
  openingTime: '', closingTime: '', latitude: '', longitude: '',
  description: '', coverImage: ''
})

onMounted(async () => {
  try {
    const res = await getCategoriesApi()
    categories.value = res.data || []
  } catch { /* ignore */ }

  restoreDraft()

  // 读取地图选点结果
  const saved = sessionStorage.getItem('mapPickerResult')
  if (saved) {
    const { lat, lng } = JSON.parse(saved)
    form.latitude = lat; form.longitude = lng
    sessionStorage.removeItem('mapPickerResult')
  }
})

function openMapPicker() {
  saveDraft()
  const query = {}
  if (form.latitude && form.longitude) {
    query.lat = form.latitude
    query.lng = form.longitude
  }
  router.push({ path: '/map-picker', query })
}

function saveDraft() {
  sessionStorage.setItem('merchantCreateDraft', JSON.stringify({
    form: { ...form },
    selectedCategoryName: selectedCategoryName.value,
    coverList: coverList.value
  }))
}

function restoreDraft() {
  const saved = sessionStorage.getItem('merchantCreateDraft')
  if (!saved) return
  try {
    const draft = JSON.parse(saved)
    Object.assign(form, draft.form || {})
    selectedCategoryName.value = draft.selectedCategoryName || ''
    coverList.value = draft.coverList || []
  } catch {
    sessionStorage.removeItem('merchantCreateDraft')
  }
}

function selectCategory(cat) {
  form.categoryId = cat.id
  selectedCategoryName.value = cat.name
  showPicker.value = false
}

async function handleCoverUpload(file) {
  try {
    const fd = new FormData()
    fd.append('file', file.file)
    const res = await request.post('/upload', fd)
    form.coverImage = res.data.url
    showToast('上传成功')
  } catch { showToast('上传失败') }
}

async function handleSubmit() {
  // 封面图片必填校验
  if (!form.coverImage) {
    showToast('请上传封面图片')
    return
  }
  if (!form.latitude || !form.longitude) {
    showToast('请选择商家位置')
    return
  }
  loading.value = true
  try {
    await createMerchantApi(form)
    sessionStorage.removeItem('merchantCreateDraft')
    showToast('入驻申请已提交')
    router.push('/my/merchants')
  } catch (err) {
    showToast(err.message || '提交失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.form { margin-top: 16px; }
.upload-row {
  display: flex;
  align-items: center;
  padding: 10px 16px;
  background: #fff;
  border-top: 1px solid #ebedf0;
}
.upload-label { font-size: 14px; color: #646566; margin-right: 12px; }
.required { color: #ee0a24; margin-right: 2px; }
.upload-preview {
  padding: 0 16px 12px;
  background: #fff;
}
.picker-content {
  padding: 12px 16px;
  max-height: 60vh;
  overflow-y: auto;
}
.picker-item {
  padding: 14px 0;
  border-bottom: 1px solid #f0f0f0;
  font-size: 15px;
  text-align: center;
  cursor: pointer;
}
.picker-item.active {
  color: #1989fa;
  font-weight: 600;
}
</style>
