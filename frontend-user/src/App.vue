<template>
  <router-view v-if="$route.meta.noAuth" />
  <div v-else class="app-layout">
    <div class="app-content">
      <router-view />
    </div>
    <van-tabbar v-model="activeTab">
      <van-tabbar-item icon="home-o" @click="$router.push('/')">首页</van-tabbar-item>
      <van-tabbar-item icon="add-o" @click="$router.push('/post/create')">发布</van-tabbar-item>
      <van-tabbar-item icon="user-o" @click="$router.push('/profile')">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup>
import { ref, watch } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const activeTab = ref(0)

// 根据当前路由同步高亮
watch(() => route.path, (path) => {
  if (path === '/' || path.startsWith('/post/') && path !== '/post/create') activeTab.value = 0
  else if (path === '/post/create') activeTab.value = 1
  else if (path.startsWith('/profile') || path.startsWith('/my/')) activeTab.value = 2
  else if (path.startsWith('/merchant')) activeTab.value = 0
  else activeTab.value = 0
}, { immediate: true })
</script>

<style>
* { margin:0; padding:0; box-sizing:border-box; }
body { font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif; background:#f7f8fa; color:#323233; }
.app-layout { display:flex; flex-direction:column; min-height:100vh; }
.app-content { flex:1; padding-bottom:50px; }
.app-toast {
  position: fixed;
  left: 50%;
  top: 50%;
  z-index: 99999;
  max-width: 70vw;
  min-width: 96px;
  padding: 8px 12px;
  color: #fff;
  font-size: 14px;
  line-height: 20px;
  text-align: center;
  white-space: pre-wrap;
  word-break: break-word;
  background: rgba(0, 0, 0, .78);
  border-radius: 8px;
  opacity: 0;
  pointer-events: none;
  transform: translate(-50%, -50%) scale(.96);
  transition: opacity .18s ease, transform .18s ease;
}
.app-toast.show {
  opacity: 1;
  transform: translate(-50%, -50%) scale(1);
}
</style>
