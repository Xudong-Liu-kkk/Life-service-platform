<template>
  <div class="page">
    <van-nav-bar title="我的收藏" left-text="返回" left-arrow @click-left="$router.back()" />

    <div v-if="loading" style="text-align:center;padding:40px"><van-loading size="24" /></div>
    <div v-else-if="favorites.length===0"><van-empty description="还没有收藏" /></div>

    <van-cell v-for="item in favorites" :key="item.id" is-link
      @click="$router.push(`/merchant/${item.id}`)">
      <template #title>{{ item.name }}</template>
      <template #label>{{ item.categoryName }} · {{ item.address }}</template>
      <template #icon>
        <van-image :src="item.coverImage || 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'"
          width="48" height="48" fit="cover" radius="4" style="margin-right:12px" />
      </template>
    </van-cell>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { showToast } from 'vant'
import { getMyFavoritesApi } from '../api/favorite'

const favorites = ref([])
const loading = ref(false)

onMounted(async () => {
  loading.value = true
  try {
    const res = await getMyFavoritesApi()
    favorites.value = res.data
  } catch { showToast('加载失败') }
  finally { loading.value = false }
})
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
</style>
