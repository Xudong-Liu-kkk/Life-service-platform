<template>
  <router-view v-if="$route.meta.noAuth" />
  <div v-else class="app-layout">
    <div class="app-content">
      <router-view />
    </div>
    <van-tabbar v-model="activeTab" route>
      <van-tabbar-item icon="home-o" to="/">首页</van-tabbar-item>
      <van-tabbar-item icon="add-o" to="/post/create">发布</van-tabbar-item>
      <van-tabbar-item icon="user-o" to="/profile">我的</van-tabbar-item>
    </van-tabbar>
  </div>
</template>

<script setup>
import { ref } from 'vue'
const activeTab = ref(0)
</script>

<style>
* { margin:0; padding:0; box-sizing:border-box; }
body { font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif; background:#f7f8fa; color:#323233; }
.app-layout { display:flex; flex-direction:column; min-height:100vh; }
.app-content { flex:1; padding-bottom:50px; }
</style>
