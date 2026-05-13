import { createRouter, createWebHistory } from 'vue-router'

// 路由懒加载
const Login = () => import('../views/Login.vue')
const Register = () => import('../views/Register.vue')
const Home = () => import('../views/Home.vue')
const Profile = () => import('../views/Profile.vue')
const MerchantDetail = () => import('../views/MerchantDetail.vue')

const routes = [
  { path: '/login',          name: 'Login',          component: Login,          meta: { noAuth: true } },
  { path: '/register',       name: 'Register',       component: Register,       meta: { noAuth: true } },
  { path: '/',               name: 'Home',           component: Home },
  { path: '/profile',        name: 'Profile',        component: Profile },
  { path: '/merchant/:id',   name: 'MerchantDetail', component: MerchantDetail },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 导航守卫
router.beforeEach((to, from, next) => {
  const accessToken = localStorage.getItem('accessToken')
  // 白名单路径直接放行
  if (to.meta.noAuth) {
    next()
  } else if (!accessToken) {
    // 未登录，跳转登录页
    next('/login')
  } else {
    next()
  }
})

export default router
