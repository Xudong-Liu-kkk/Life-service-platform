<template>
  <div class="map-container">
    <van-nav-bar title="选择位置" left-text="返回" left-arrow @click-left="$router.back()">
      <template #right>
        <van-button type="primary" size="small" @click="confirmLocation">确定</van-button>
      </template>
    </van-nav-bar>

    <div ref="mapRoot" class="map-root"></div>

    <div class="marker-info">
      <span v-if="selectedLat">纬度：{{ selectedLat }}</span>
      <span v-if="selectedLng">经度：{{ selectedLng }}</span>
      <span v-if="!selectedLat" class="hint">点击地图选择商家位置</span>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted, onUnmounted } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import 'leaflet/dist/leaflet.css'

const router = useRouter()
const route = useRoute()
const mapRoot = ref(null)
const selectedLat = ref('')
const selectedLng = ref('')
let map = null
let marker = null

onMounted(async () => {
  // 动态 import leaflet
  const L = await import('leaflet')

  // 默认中心：北京
  const initLat = parseFloat(route.query.lat) || 39.9042
  const initLng = parseFloat(route.query.lng) || 116.4074

  map = L.map(mapRoot.value).setView([initLat, initLng], 13)

  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    attribution: '&copy; OpenStreetMap',
    maxZoom: 19
  }).addTo(map)

  // 如果有初始坐标，先显示标记
  if (route.query.lat && route.query.lng) {
    selectedLat.value = route.query.lat
    selectedLng.value = route.query.lng
    marker = L.marker([initLat, initLng]).addTo(map)
  }

  // 点击地图选点
  map.on('click', (e) => {
    selectedLat.value = e.latlng.lat.toFixed(6)
    selectedLng.value = e.latlng.lng.toFixed(6)
    if (marker) map.removeLayer(marker)
    marker = L.marker(e.latlng).addTo(map)
  })
})

onUnmounted(() => {
  if (map) map.remove()
})

function confirmLocation() {
  if (!selectedLat.value || !selectedLng.value) return
  // 将经纬度通过路由参数传回上一个页面
  router.back()
  // 用 sessionStorage 传值
  sessionStorage.setItem('mapPickerResult', JSON.stringify({
    lat: selectedLat.value, lng: selectedLng.value
  }))
}
</script>

<style scoped>
.map-container {
  height: 100vh;
  display: flex;
  flex-direction: column;
}
.map-root {
  flex: 1;
  z-index: 0;
}
.marker-info {
  padding: 12px 16px;
  background: #fff;
  font-size: 13px;
  color: #666;
  display: flex;
  gap: 16px;
  border-top: 1px solid #ebedf0;
}
.hint {
  color: #ccc;
}
</style>
