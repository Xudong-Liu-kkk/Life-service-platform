const categoryCoverMap = {
  美食: '/demo-covers/food.svg',
  酒店: '/demo-covers/hotel.svg',
  休闲娱乐: '/demo-covers/entertainment.svg',
  购物: '/demo-covers/shopping.svg',
  生活服务: '/demo-covers/life-service.svg',
  运动健身: '/demo-covers/fitness.svg',
  教育培训: '/demo-covers/education.svg',
  医疗健康: '/demo-covers/health.svg'
}

const categoryCoverList = Object.values(categoryCoverMap)

const fallbackCoverPool = [
  '/demo-covers/food-seafood.svg',
  '/demo-covers/food-bistro.svg',
  '/demo-covers/food-noodles.svg',
  '/demo-covers/food-grill.svg',
  '/demo-covers/food-hotpot.svg',
  '/demo-covers/food-bakery.svg',
  '/demo-covers/food-western.svg',
  '/demo-covers/food-canteen.svg',
  '/demo-covers/fun-ktv.svg',
  '/demo-covers/fun-cinema.svg',
  '/demo-covers/fun-boardgame.svg',
  '/demo-covers/fun-bowling.svg',
  '/demo-covers/fun-theater.svg',
  '/demo-covers/shop-mall.svg',
  '/demo-covers/shop-boutique.svg',
  '/demo-covers/shop-beauty.svg',
  '/demo-covers/shop-home.svg',
  '/demo-covers/hotel-room.svg',
  '/demo-covers/hotel-lobby.svg',
  '/demo-covers/hotel-suite.svg',
  '/demo-covers/hotel-tea.svg',
  '/demo-covers/service-clean.svg',
  '/demo-covers/service-laundry.svg',
  '/demo-covers/service-pet.svg',
  '/demo-covers/service-repair.svg',
  '/demo-covers/fitness-yoga.svg',
  '/demo-covers/fitness-cycle.svg',
  '/demo-covers/fitness-boxing.svg',
  '/demo-covers/fitness-pool.svg',
  '/demo-covers/education-reading.svg',
  '/demo-covers/education-coding.svg',
  '/demo-covers/education-art.svg',
  '/demo-covers/education-science.svg',
  '/demo-covers/health-clinic.svg',
  '/demo-covers/health-dental.svg',
  '/demo-covers/health-pharmacy.svg',
  '/demo-covers/health-care.svg',
  '/demo-covers/bakery.svg',
  '/demo-covers/department-store.svg',
  '/demo-covers/escape-room.svg',
  '/demo-covers/post-food.svg',
  '/demo-covers/post-scene.svg',
  '/demo-covers/post-life.svg'
]

const namedCoverMap = [
  { keyword: '谷香', cover: '/demo-covers/bakery.svg' },
  { keyword: '幻境密室', cover: '/demo-covers/escape-room.svg' },
  { keyword: '王府井百货', cover: '/demo-covers/department-store.svg' }
]

export const defaultMerchantCover = '/demo-covers/food.svg'

export function merchantCoverOf(merchant = {}) {
  const name = merchant.name || merchant.title || ''
  const named = namedCoverMap.find(item => name.includes(item.keyword))
  if (named) return named.cover
  return stableCover(fallbackCoverPool, `${merchant.id || ''}-${merchant.categoryId || ''}-${merchant.categoryName || ''}-${name}`)
}

export function displayMerchantCover(merchant = {}) {
  const cover = merchant.coverImage || merchant.cover || ''
  if (cover && !categoryCoverList.includes(cover)) {
    return cover
  }
  return merchantCoverOf(merchant)
}

function stableCover(pool, key) {
  const value = String(key || 'merchant')
  let hash = 0
  for (let i = 0; i < value.length; i++) {
    hash = (hash * 31 + value.charCodeAt(i)) >>> 0
  }
  return pool[hash % pool.length] || defaultMerchantCover
}
