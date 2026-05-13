<template>
  <div class="page">
    <van-nav-bar title="编辑商家" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" class="form" v-if="form.name !== ''">
      <van-cell-group inset>
        <van-field
          v-model="form.name"
          name="name"
          label="商家名称"
          :rules="[{ required: true, message: '请输入商家名称' }]"
        />
        <van-field
          v-model="form.categoryId"
          is-link
          readonly
          name="categoryId"
          label="所属分类"
          :placeholder="selectedCategoryName || '请选择分类'"
          @click="showCategoryPicker = true"
        />
        <van-popup v-model:show="showCategoryPicker" position="bottom" round>
          <van-picker
            :columns="categories"
            value-key="name"
            title="选择分类"
            @confirm="onCategoryConfirm"
            @cancel="showCategoryPicker = false"
          />
        </van-popup>
        <van-field
          v-model="form.address"
          name="address"
          label="地址"
          :rules="[{ required: true, message: '请输入地址' }]"
        />
        <van-field
          v-model="form.phone"
          name="phone"
          label="联系电话"
          :rules="[{ required: true, message: '请输入联系电话' }]"
        />
        <van-field v-model="form.businessHours" name="businessHours" label="营业时间" />
        <van-field
          v-model="form.description"
          name="description"
          label="商家简介"
          type="textarea"
          rows="3"
          maxlength="500"
          show-word-limit
        />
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
  name: '',
  categoryId: null,
  address: '',
  phone: '',
  businessHours: '',
  description: ''
})

onMounted(async () => {
  try {
    const [merchantRes, catRes] = await Promise.all([
      getMerchantDetailApi(route.params.id),
      getCategoriesApi()
    ])
    const m = merchantRes.data
    form.name = m.name
    form.categoryId = m.categoryId
    form.address = m.address
    form.phone = m.phone
    form.businessHours = m.businessHours || ''
    form.description = m.description || ''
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
.page {
  min-height: 100vh;
  background: #f7f8fa;
}
.form {
  margin-top: 16px;
}
</style>
