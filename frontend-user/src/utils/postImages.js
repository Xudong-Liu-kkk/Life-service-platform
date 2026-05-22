const fallbackPostImages = [
  '/demo-covers/post-food.svg',
  '/demo-covers/post-scene.svg',
  '/demo-covers/post-life.svg',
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
  '/demo-covers/escape-room.svg'
]

const legacyCategoryCovers = new Set([
  '/demo-covers/food.svg',
  '/demo-covers/hotel.svg',
  '/demo-covers/entertainment.svg',
  '/demo-covers/shopping.svg',
  '/demo-covers/life-service.svg',
  '/demo-covers/fitness.svg',
  '/demo-covers/education.svg',
  '/demo-covers/health.svg'
])

export const defaultPostCover = '/demo-covers/post-food.svg'

export function postFallbackImage(post = {}, index = 0) {
  const key = `${post.id || ''}-${post.merchantId || ''}-${post.title || ''}-${post.content || ''}-${index}`
  return stablePostImage(key)
}

export function displayPostCover(post = {}) {
  const cover = post.coverImage || post.cover || ''
  if (cover && !legacyCategoryCovers.has(cover)) {
    return cover
  }
  return postFallbackImage(post)
}

export function parsePostImages(post = {}) {
  const parsed = parseImageArray(post.images).filter(image => !legacyCategoryCovers.has(image))
  if (parsed.length) return parsed
  const cover = post.coverImage || post.cover || ''
  if (cover && !legacyCategoryCovers.has(cover)) {
    return [cover]
  }
  return [postFallbackImage(post)]
}

function parseImageArray(value) {
  if (!value) return []
  if (Array.isArray(value)) return value.filter(Boolean)
  try {
    const parsed = JSON.parse(value)
    return Array.isArray(parsed) ? parsed.filter(Boolean) : []
  } catch {
    return String(value)
      .split(',')
      .map(item => item.trim())
      .filter(Boolean)
  }
}

function stablePostImage(key) {
  const value = String(key || 'post')
  let hash = 0
  for (let i = 0; i < value.length; i++) {
    hash = (hash * 31 + value.charCodeAt(i)) >>> 0
  }
  return fallbackPostImages[hash % fallbackPostImages.length] || defaultPostCover
}
