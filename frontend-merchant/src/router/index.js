import { createRouter, createWebHistory } from 'vue-router'

const Login = () => import('../views/Login.vue')
const Register = () => import('../views/Register.vue')
const Home = () => import('../views/Home.vue')
const Profile = () => import('../views/Profile.vue')
const MerchantCreate = () => import('../views/MerchantCreate.vue')
const MerchantDetail = () => import('../views/MerchantDetail.vue')
const MerchantEdit = () => import('../views/MerchantEdit.vue')

const routes = [
  { path: '/login',              name: 'Login',           component: Login,           meta: { noAuth: true } },
  { path: '/register',           name: 'Register',        component: Register,        meta: { noAuth: true } },
  { path: '/',                   name: 'Home',            component: Home },
  { path: '/profile',            name: 'Profile',         component: Profile },
  { path: '/merchant/create',    name: 'MerchantCreate',  component: MerchantCreate },
  { path: '/merchant/:id',       name: 'MerchantDetail',  component: MerchantDetail },
  { path: '/merchant/:id/edit',  name: 'MerchantEdit',    component: MerchantEdit },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

router.beforeEach((to, from, next) => {
  const accessToken = localStorage.getItem('accessToken')
  if (to.meta.noAuth) {
    next()
  } else if (!accessToken) {
    next('/login')
  } else {
    next()
  }
})

export default router
