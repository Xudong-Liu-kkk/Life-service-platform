<template>
  <div class="page">
    <van-nav-bar title="搜索" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-search v-model="keyword" placeholder="搜索商户 / 笔记 / 用户" shape="round"
      @search="doSearch" />

    <van-tabs v-model:active="tab" v-if="!loading">
      <van-tab title="全部">
        <div v-if="all.length===0" style="padding:40px;text-align:center;color:#999">
          {{ searched ? '未找到结果' : '输入关键词搜索' }}
        </div>
        <van-cell v-for="item in all" :key="item.type+item.id" is-link
          @click="open(item)">
          <template #title>{{ item.title }}</template>
          <template #label>
            <van-tag :type="tagType(item.type)" size="mini">{{ typeLabel(item.type) }}</van-tag>
            <span style="margin-left:6px;color:#999;font-size:12px">{{ item.desc?.substring(0,50) }}</span>
          </template>
        </van-cell>
      </van-tab>

      <van-tab title="商户">
        <van-cell v-for="m in merchants" :key="m.id" is-link :title="m.title" :label="m.desc"
          @click="$router.push(`/merchant/${m.id}`)" />
        <van-empty v-if="merchants.length===0&&searched" description="无结果" />
      </van-tab>

      <van-tab title="笔记">
        <van-cell v-for="p in posts" :key="p.id" is-link :title="p.title"
          :label="p.desc?.substring(0,60)" @click="$router.push(`/post/${p.id}`)" />
        <van-empty v-if="posts.length===0&&searched" description="无结果" />
      </van-tab>

      <van-tab title="用户">
        <van-cell v-for="u in users" :key="u.id" is-link :title="u.title" :label="u.desc"
          @click="$router.push(`/user/${u.id}`)" />
        <van-empty v-if="users.length===0&&searched" description="无结果" />
      </van-tab>
    </van-tabs>

    <van-loading v-else size="24" style="padding:60px;text-align:center" />
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute } from 'vue-router'
import request from '../api/request'

const route = useRoute()
const keyword = ref(route.query.q || '')
const all = ref([])
const merchants = ref([])
const posts = ref([])
const users = ref([])
const loading = ref(false)
const searched = ref(false)
const tab = ref(0)

function tagType(t) { return t==='merchant'?'primary':t==='post'?'warning':'success' }
function typeLabel(t) { return t==='merchant'?'商户':t==='post'?'笔记':'用户' }

function open(item) {
  const path = item.type==='merchant'?`/merchant/${item.id}`:
               item.type==='post'?`/post/${item.id}`:`/user/${item.id}`
  window.location.href = path
}

async function doSearch() {
  if (!keyword.value) return
  loading.value = searched.value = true
  try {
    const res = await request.get('/search/all', { params: { keyword: keyword.value } })
    const d = res.data
    all.value = d.all || []
    merchants.value = d.merchants || []
    posts.value = d.posts || []
    users.value = d.users || []
    request.post('/search/record', { keyword: keyword.value }).catch(()=>{})
  } catch { /* ignore */ } finally { loading.value = false }
}

// 如果带参数进入，自动搜索
if (keyword.value) doSearch()
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
</style>
