import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'
import Components from 'unplugin-vue-components/vite'
import { VantResolver } from 'unplugin-vue-components/resolvers'

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [
    vue(),
    // Vant 按需引入
    Components({
      resolvers: [VantResolver()]
    })
  ],
  server: {
    port: 5173,
    // 开发代理：将 /api 请求转发给 Spring Boot
    proxy: {
      '/api': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/uploads': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/demo-covers': {
        target: 'http://localhost:8080',
        changeOrigin: true
      },
      '/assets': {
        target: 'http://localhost:8080',
        changeOrigin: true
      }
    }
  }
})
