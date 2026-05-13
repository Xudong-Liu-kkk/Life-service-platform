<template>
  <div class="page">
    <van-nav-bar title="商家入驻" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-form @submit="handleSubmit" class="form">
      <van-cell-group inset>
        <van-field
          v-model="form.name"
          name="name"
          label="商家名称"
          placeholder="请输入商家名称"
          :rules="[{ required: true, message: '请输入商家名称' }]"
        />
        <van-field
          v-model="form.categoryId"
          is-link
          readonly
          name="categoryId"
          label="所属分类"
          :placeholder="selectedCategoryName || '请选择分类'"
          :rules="[{ required: true, message: '请选择分类' }]"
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
          placeholder="请输入商家地址"
          :rules="[{ required: true, message: '请输入地址' }]"
        />
        <van-field
          v-model="form.phone"
          name="phone"
          label="联系电话"
          placeholder="请输入联系电话"
          type="tel"
          :rules="[{ required: true, message: '请输入联系电话' }]"
        />
        <van-field
          v-model="form.businessHours"
          name="businessHours"
          label="营业时间"
          placeholder="如：09:00-22:00"
        />
        <van-field
          v-model="form.description"
          name="description"
          label="商家简介"
          type="textarea"
          rows="3"
          placeholder="介绍一下你的商家..."
          maxlength="500"
          show-word-limit
        />
      </van-cell-group>

      <div style="margin: 16px">
        <van-button round block type="primary" native-type="submit" :loading="loading">
          提交入驻申请
        </van-button>
      </div>
    </van-form>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import { createMerchantApi, getCategoriesApi } from '../api/merchant'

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
    const res = await getCategoriesApi()
    categories.value = res.data
  } catch { /* ignore */ }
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
    await createMerchantApi(form)
    showToast('入驻申请已提交，请等待审核')
    router.push('/')
  } catch (err) {
    showToast(err.message || '提交失败')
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
