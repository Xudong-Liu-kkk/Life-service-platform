<template>
  <div class="page">
    <van-nav-bar title="我的关注" left-text="返回" left-arrow @click-left="$router.back()" />

    <van-tabs v-model:active="tab" sticky>
      <van-tab title="关注">
        <van-loading v-if="loadingFollowing" size="24" style="text-align:center;padding:40px" />
        <van-empty v-else-if="following.length === 0" description="还没有关注的人" />
        <van-cell v-for="u in following" :key="u.id" @click="goUser(u.id)">
          <template #title>
            <span>{{ u.username }}</span>
          </template>
          <template #icon>
            <van-image round width="40" height="40" :src="u.avatar || defaultAvatar" fit="cover" style="margin-right:12px" />
          </template>
          <template #right-icon>
            <van-icon name="arrow" />
          </template>
        </van-cell>
      </van-tab>

      <van-tab title="粉丝">
        <van-loading v-if="loadingFollowers" size="24" style="text-align:center;padding:40px" />
        <van-empty v-else-if="followers.length === 0" description="还没有粉丝" />
        <van-cell v-for="u in followers" :key="u.id" @click="goUser(u.id)">
          <template #title>
            <span>{{ u.username }}</span>
          </template>
          <template #icon>
            <van-image round width="40" height="40" :src="u.avatar || defaultAvatar" fit="cover" style="margin-right:12px" />
          </template>
          <template #right-icon>
            <van-icon name="arrow" />
          </template>
        </van-cell>
      </van-tab>
    </van-tabs>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import { getFollowingApi, getFollowersApi } from '../api/follow'

const route = useRoute()
const router = useRouter()

const tab = ref(0)
const following = ref([])
const followers = ref([])
const loadingFollowing = ref(false)
const loadingFollowers = ref(false)
const defaultAvatar = 'https://fastly.jsdelivr.net/npm/@vant/assets/cat.jpeg'

// userId 从路由参数获取，未传则用自己的
let currentUserId = 0
try {
  const token = localStorage.getItem('accessToken')
  if (token) {
    const p = JSON.parse(atob(token.split('.')[1]))
    currentUserId = p.userId
  }
} catch { /* ignore */ }
const profileId = parseInt(route.params.id) || currentUserId

onMounted(async () => {
  // 从哪个 tab 进来就默认显示哪个
  tab.value = route.query.tab === 'followers' ? 1 : 0
  loadFollowing()
  loadFollowers()
})

async function loadFollowing() {
  if (!profileId) return
  loadingFollowing.value = true
  try {
    const res = await getFollowingApi(profileId)
    following.value = res.data || []
  } catch { showToast('加载失败') } finally { loadingFollowing.value = false }
}

async function loadFollowers() {
  if (!profileId) return
  loadingFollowers.value = true
  try {
    const res = await getFollowersApi(profileId)
    followers.value = res.data || []
  } catch { showToast('加载失败') } finally { loadingFollowers.value = false }
}

function goUser(id) {
  router.push(`/user/${id}`)
}
</script>

<style scoped>
.page { min-height:100vh; background:#f7f8fa; }
</style>
