import { createRouter, createWebHistory } from 'vue-router'

// 路由懒加载
const Login = () => import('../views/Login.vue')
const Register = () => import('../views/Register.vue')
const Home = () => import('../views/Home.vue')
const Profile = () => import('../views/Profile.vue')
const MerchantList = () => import('../views/MerchantList.vue')
const MerchantDetail = () => import('../views/MerchantDetail.vue')
const MerchantCreate = () => import('../views/MerchantCreate.vue')
const MerchantEdit = () => import('../views/MerchantEdit.vue')
const MyMerchants = () => import('../views/MyMerchants.vue')
const MyCoupons = () => import('../views/MyCoupons.vue')
const MyBookings = () => import('../views/MyBookings.vue')
const MyFavorites = () => import('../views/MyFavorites.vue')
const Admin = () => import('../views/Admin.vue')
const MapPicker = () => import('../views/MapPicker.vue')
const PostCreate = () => import('../views/PostCreate.vue')
const PostDetail = () => import('../views/PostDetail.vue')
const CouponManage = () => import('../views/CouponManage.vue')
const UserProfile = () => import('../views/UserProfile.vue')
const SearchResult = () => import('../views/SearchResult.vue')
const MyFollow = () => import('../views/MyFollow.vue')
const MyOrders = () => import('../views/MyOrders.vue')
const OrderDetail = () => import('../views/OrderDetail.vue')
const MyWallet = () => import('../views/MyWallet.vue')
const PackageManage = () => import('../views/PackageManage.vue')
const PackageConfirm = () => import('../views/PackageConfirm.vue')
const PackageOrderPay = () => import('../views/PackageOrderPay.vue')
const MerchantOrders = () => import('../views/MerchantOrders.vue')
const MerchantDashboard = () => import('../views/MerchantDashboard.vue')

const routes = [
  { path: '/search',             name: 'SearchResult',    component: SearchResult },
  { path: '/user/:id',           name: 'UserProfile',     component: UserProfile },
  { path: '/login',              name: 'Login',           component: Login,           meta: { noAuth: true } },
  { path: '/register',           name: 'Register',        component: Register,        meta: { noAuth: true } },
  { path: '/',                   name: 'Home',            component: Home },
  { path: '/merchants',          name: 'MerchantList',    component: MerchantList },
  { path: '/post/create',        name: 'PostCreate',      component: PostCreate },
  { path: '/coupon/manage',      name: 'CouponManage',    component: CouponManage },
  { path: '/package/manage',     name: 'PackageManage',   component: PackageManage },
  { path: '/merchant/orders',    name: 'MerchantOrders',  component: MerchantOrders },
  { path: '/merchant/dashboard', name: 'MerchantDashboard', component: MerchantDashboard },
  { path: '/post/:id',           name: 'PostDetail',      component: PostDetail },
  { path: '/profile',            name: 'Profile',         component: Profile },
  { path: '/my/wallet',          name: 'MyWallet',        component: MyWallet },
  { path: '/my/merchants',       name: 'MyMerchants',     component: MyMerchants },
  { path: '/my/coupons',         name: 'MyCoupons',       component: MyCoupons },
  { path: '/my/bookings',        name: 'MyBookings',      component: MyBookings },
  { path: '/my/favorites',       name: 'MyFavorites',     component: MyFavorites },
  { path: '/my/follow',           name: 'MyFollow',        component: MyFollow },
  { path: '/my/orders',           name: 'MyOrders',        component: MyOrders },
  { path: '/my/orders/:id',        name: 'OrderDetail',     component: OrderDetail },
  { path: '/package/:id/confirm', name: 'PackageConfirm',  component: PackageConfirm },
  { path: '/package/orders/:id/pay', name: 'PackageOrderPay', component: PackageOrderPay },
  { path: '/user/:id/follow',     name: 'UserFollow',      component: MyFollow },
  { path: '/merchant/create',    name: 'MerchantCreate',  component: MerchantCreate },
  { path: '/merchant/:id/edit',  name: 'MerchantEdit',    component: MerchantEdit },
  { path: '/map-picker',         name: 'MapPicker',      component: MapPicker },
  { path: '/admin',              name: 'Admin',           component: Admin },
  { path: '/merchant/:id',       name: 'MerchantDetail',  component: MerchantDetail },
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
    return
  }

  if (!accessToken) {
    // 未登录，跳转登录页
    next('/login')
    return
  }

  next()
})

export default router
