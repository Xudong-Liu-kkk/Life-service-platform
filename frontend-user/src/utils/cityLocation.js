export const defaultCityName = '北京'

export async function resolveCityName(lat, lng) {
  const latitude = Number(lat)
  const longitude = Number(lng)
  if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) {
    return defaultCityName
  }
  const params = new URLSearchParams({
    latitude: String(latitude),
    longitude: String(longitude),
    localityLanguage: 'zh'
  })
  const response = await fetch(`https://api.bigdatacloud.net/data/reverse-geocode-client?${params.toString()}`)
  if (!response.ok) {
    throw new Error('定位城市解析失败')
  }
  const data = await response.json()
  return normalizeCityName(data.city || data.locality || data.principalSubdivision || data.countryName)
}

export function normalizeCityName(value) {
  const city = String(value || '').trim()
  if (!city) return defaultCityName
  return city
    .replace(/市$/, '')
    .replace(/特别行政区$/, '')
    .replace(/地区$/, '')
    .replace(/盟$/, '')
}
