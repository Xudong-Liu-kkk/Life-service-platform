<template>
  <div class="page">
    <van-nav-bar title="编辑商家" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" class="form" v-if="form.name !== ''">
      <van-cell-group inset>
        <van-field v-model="form.name" label="商家名称"
          :rules="[{ required: true, message: '请输入商家名称' }]" />
        <van-cell title="所属分类" is-link :value="selectedCategoryName || '请选择分类'"
          :value-style="selectedCategoryName ? '' : 'color: #999'"
          @click="showCategoryPicker = true" />
        <van-popup v-model:show="showCategoryPicker" position="bottom" round>
          <van-picker :columns="categories" value-key="name" title="选择分类"
            @confirm="onCategoryConfirm" @cancel="showCategoryPicker = false" />
        </van-popup>
        <van-field v-model="form.address" label="地址"
          :rules="[{ required: true, message: '请输入地址' }]" />
        <van-field v-model="form.phone" label="联系电话"
          :rules="[{ required: true, message: '请输入联系电话' }]" />
        <van-field v-model="form.openingTime" label="营业开始" type="time" />
        <van-field v-model="form.closingTime" label="营业结束" type="time" />
        <van-field v-model="form.description" label="商家简介" type="textarea" rows="3"
          maxlength="500" show-word-limit />

        <van-cell title="封面图片" center>
          <template #right-icon>
            <van-uploader :after-read="handleCoverUpload" :max-count="1" preview-size="60"
              :deletable="!!form.coverImage">
              <template v-if="form.coverImage">
                <van-image :src="form.coverImage" width="60" height="60" fit="cover" radius="4" />
              </template>
            </van-uploader>
          </template>
        </van-cell>
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          保存修改
        </van-button>
      </div>
    </van-form>

    <van-skeleton v-else title :row="6" style="margin-top:30px" />
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getMerchantDetailApi, getCategoriesApi } from '../api/merchant'
import request from '../api/request'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const showCategoryPicker = ref(false)
const categories = ref([])
const selectedCategoryName = ref('')

const form = reactive({
  name: '', categoryId: null, address: '', phone: '',
  openingTime: '', closingTime: '', description: '', coverImage: ''
})

onMounted(async () => {
  try {
    const [mRes, catRes] = await Promise.all([
      getMerchantDetailApi(route.params.id),
      getCategoriesApi()
    ])
    const m = mRes.data
    form.name = m.name; form.categoryId = m.categoryId
    form.address = m.address; form.phone = m.phone
    form.openingTime = m.openingTime || ''; form.closingTime = m.closingTime || ''
    form.description = m.description || ''; form.coverImage = m.coverImage || ''
    categories.value = catRes.data
    const cat = catRes.data.find(c => c.id === m.categoryId)
    if (cat) selectedCategoryName.value = cat.name
  } catch { showToast('加载失败') }
})

function onCategoryConfirm({ selectedOptions }) {
  const cat = selectedOptions[0]
  form.categoryId = cat.id
  selectedCategoryName.value = cat.name
  showCategoryPicker.value = false
}

async function handleCoverUpload(file) {
  try {
    const fd = new FormData()
    fd.append('file', file.file)
    const res = await request.post('/upload', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    form.coverImage = res.data.url
    showToast('上传成功')
  } catch { showToast('上传失败') }
}

async function handleSubmit() {
  loading.value = true
  try {
    await request.put(`/merchant/${route.params.id}`, form)
    showToast('修改成功')
    router.back()
  } catch (err) {
    showToast(err.message || '修改失败')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
.form { margin-top: 16px; }
.upload-cell {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 16px;
  background: #fff;
  border-top: 1px solid #ebedf0;
}
.upload-label { font-size: 14px; color: #646566; }
</style>
