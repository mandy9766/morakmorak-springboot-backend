<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import type { ChatLocation } from '@/types/chat'

type KakaoPlace = {
  id?: string
  place_name?: string
  road_address_name?: string
  address_name?: string
  x?: string
  y?: string
}

const emit = defineEmits<{
  close: []
  select: [location: ChatLocation]
}>()

const DEFAULT_LATITUDE = 37.566826
const DEFAULT_LONGITUDE = 126.9786567

const mapEl = ref<HTMLElement | null>(null)
const keyword = ref('')
const name = ref('')
const address = ref('')
const latitude = ref(DEFAULT_LATITUDE)
const longitude = ref(DEFAULT_LONGITUDE)
const accuracyMeters = ref<number | null>(null)
const placeId = ref<string | null>(null)
const places = ref<KakaoPlace[]>([])
const loading = ref(false)
const locating = ref(false)
const mapReady = ref(false)
const notice = ref('카카오 지도를 불러오는 중입니다.')

let map: any = null
let marker: any = null
let accuracyCircle: any = null
let placeSearchTimer: number | null = null
let locationWatchId: number | null = null
let locationTimeoutId: number | null = null

const accuracyLabel = computed(() => (
  accuracyMeters.value === null ? '' : formatAccuracy(accuracyMeters.value)
))

function updateSelected(
  nextName: string,
  nextAddress: string | null,
  nextLatitude: number,
  nextLongitude: number,
  nextPlaceId?: string | null,
  nextAccuracy?: number | null,
) {
  name.value = nextName
  address.value = nextAddress || ''
  latitude.value = Number(nextLatitude.toFixed(7))
  longitude.value = Number(nextLongitude.toFixed(7))
  placeId.value = nextPlaceId || null
  accuracyMeters.value = nextAccuracy ?? null
  moveKakaoMarker(latitude.value, longitude.value)
}

function moveKakaoMarker(nextLatitude: number, nextLongitude: number) {
  const kakao = window.kakao
  if (!kakao?.maps || !map) return
  const position = new kakao.maps.LatLng(nextLatitude, nextLongitude)
  if (!marker) {
    marker = new kakao.maps.Marker({ position })
    marker.setMap(map)
  } else {
    marker.setPosition(position)
  }
  updateAccuracyCircle(position)
  map.setCenter(position)
  if (accuracyMeters.value !== null && typeof map.setLevel === 'function') {
    map.setLevel(mapLevelForAccuracy(accuracyMeters.value))
  }
}

function updateAccuracyCircle(position: unknown) {
  const kakao = window.kakao
  if (!kakao?.maps || !map) return
  if (accuracyMeters.value === null) {
    accuracyCircle?.setMap(null)
    accuracyCircle = null
    return
  }
  const radius = Math.max(accuracyMeters.value, 10)
  if (!accuracyCircle) {
    accuracyCircle = new kakao.maps.Circle({
      center: position,
      radius,
      strokeWeight: 1,
      strokeColor: '#2f80ed',
      strokeOpacity: 0.8,
      fillColor: '#2f80ed',
      fillOpacity: 0.12,
    })
    accuracyCircle.setMap(map)
  } else {
    accuracyCircle.setPosition(position)
    accuracyCircle.setRadius(radius)
  }
}

function mapLevelForAccuracy(accuracy: number) {
  if (accuracy <= 50) return 3
  if (accuracy <= 150) return 4
  if (accuracy <= 500) return 5
  if (accuracy <= 1500) return 6
  return 7
}

function formatAccuracy(accuracy: number) {
  if (accuracy >= 1000) {
    return `${(accuracy / 1000).toFixed(1)}km`
  }
  return `${Math.round(accuracy)}m`
}

function choosePlace(place: KakaoPlace) {
  if (!place.x || !place.y) return
  updateSelected(
    place.place_name || 'Selected place',
    place.road_address_name || place.address_name || '',
    Number(place.y),
    Number(place.x),
    place.id,
  )
}

function searchPlaces() {
  const kakao = window.kakao
  const value = keyword.value.trim()
  if (!value || !kakao?.maps?.services) {
    places.value = []
    if (value && !mapReady.value) {
      notice.value = '카카오 지도가 준비된 뒤 장소 검색을 사용할 수 있습니다.'
    }
    return
  }
  loading.value = true
  const searcher = new kakao.maps.services.Places()
  searcher.keywordSearch(value, (data: KakaoPlace[], status: string) => {
    loading.value = false
    if (status !== kakao.maps.services.Status.OK) {
      places.value = []
      notice.value = '검색 결과가 없습니다. 다른 장소명이나 주소로 검색해 주세요.'
      return
    }
    places.value = data.slice(0, 5)
    notice.value = '검색 결과에서 장소를 선택하거나 지도를 눌러 위치를 지정하세요.'
  })
}

function scheduleSearch() {
  if (placeSearchTimer) window.clearTimeout(placeSearchTimer)
  placeSearchTimer = window.setTimeout(searchPlaces, 350)
}

function useCurrentLocation() {
  if (!navigator.geolocation) {
    notice.value = '현재 위치를 사용할 수 없습니다. 장소명이나 주소로 검색해 주세요.'
    return
  }
  stopLocationWatch()
  loading.value = true
  locating.value = true
  places.value = []
  accuracyMeters.value = null
  notice.value = '현재 위치를 확인하는 중입니다. 정확한 위치를 찾으면 자동으로 갱신됩니다.'

  let bestAccuracy = Number.POSITIVE_INFINITY

  locationWatchId = navigator.geolocation.watchPosition(
    (position) => {
      const nextAccuracy = position.coords.accuracy
      if (Number.isFinite(nextAccuracy) && nextAccuracy > bestAccuracy) {
        return
      }
      bestAccuracy = Number.isFinite(nextAccuracy) ? nextAccuracy : bestAccuracy
      updateSelected(
        '현재 위치',
        address.value,
        position.coords.latitude,
        position.coords.longitude,
        null,
        Number.isFinite(nextAccuracy) ? nextAccuracy : null,
      )
      resolveAddressFromCoords(position.coords.latitude, position.coords.longitude)

      const accuracyText = Number.isFinite(nextAccuracy) ? formatAccuracy(nextAccuracy) : '알 수 없음'
      if (Number.isFinite(nextAccuracy) && nextAccuracy <= 80) {
        notice.value = `현재 위치를 선택했습니다. 정확도는 약 ${accuracyText}입니다.`
        stopLocationWatch()
        return
      }
      notice.value = `현재 위치를 갱신 중입니다. 현재 정확도는 약 ${accuracyText}입니다. 위치가 다르면 지도를 눌러 조정해 주세요.`
    },
    (error) => {
      stopLocationWatch()
      if (error.code === error.PERMISSION_DENIED) {
        notice.value = '위치 권한이 거부되었습니다. 브라우저 주소창의 위치 권한을 허용하거나 장소명으로 검색해 주세요.'
        return
      }
      if (error.code === error.TIMEOUT) {
        notice.value = '현재 위치 확인 시간이 초과되었습니다. 장소명으로 검색하거나 지도에서 직접 선택해 주세요.'
        return
      }
      notice.value = '현재 위치를 확인하지 못했습니다. 장소명이나 주소로 검색해 주세요.'
    },
    { enableHighAccuracy: true, timeout: 12000, maximumAge: 0 },
  )

  locationTimeoutId = window.setTimeout(() => {
    if (!locating.value) return
    stopLocationWatch()
    if (accuracyMeters.value === null) {
      notice.value = '현재 위치를 확인하지 못했습니다. 장소명이나 주소로 검색해 주세요.'
      return
    }
    notice.value = `가장 가까운 현재 위치를 선택했습니다. 정확도는 약 ${accuracyLabel.value}입니다.`
  }, 10000)
}

function stopLocationWatch(resetLoading = true) {
  if (locationWatchId !== null) {
    navigator.geolocation.clearWatch(locationWatchId)
    locationWatchId = null
  }
  if (locationTimeoutId !== null) {
    window.clearTimeout(locationTimeoutId)
    locationTimeoutId = null
  }
  locating.value = false
  if (resetLoading) loading.value = false
}

function resolveAddressFromCoords(nextLatitude: number, nextLongitude: number) {
  const kakao = window.kakao
  if (!kakao?.maps?.services?.Geocoder) return
  const geocoder = new kakao.maps.services.Geocoder()
  geocoder.coord2Address(nextLongitude, nextLatitude, (results: any[], status: string) => {
    if (status !== kakao.maps.services.Status.OK || !results?.length) return
    const result = results[0]
    address.value = result.road_address?.address_name || result.address?.address_name || address.value
  })
}

function confirm() {
  const trimmedName = name.value.trim()
  if (!trimmedName) {
    notice.value = '공유할 장소명을 입력해 주세요.'
    return
  }
  if (!Number.isFinite(latitude.value) || !Number.isFinite(longitude.value)) {
    notice.value = '위도와 경도 값을 확인해 주세요.'
    return
  }
  emit('select', {
    name: trimmedName,
    address: address.value.trim() || null,
    latitude: latitude.value,
    longitude: longitude.value,
    provider: 'KAKAO',
    placeId: placeId.value,
  })
}

function loadKakaoSdk() {
  const appKey = import.meta.env.VITE_KAKAO_MAP_APP_KEY as string | undefined
  if (!appKey) {
    notice.value = '카카오 JavaScript 키가 설정되지 않았습니다.'
    return
  }
  if (window.kakao?.maps) {
    initializeKakaoMap()
    return
  }
  const script = document.createElement('script')
  script.src = `https://dapi.kakao.com/v2/maps/sdk.js?appkey=${appKey}&autoload=false&libraries=services`
  script.async = true
  script.onload = initializeKakaoMap
  script.onerror = () => {
    notice.value = '카카오 지도 로드가 거부되었습니다. 카카오 Developers에서 JavaScript 키, Web 플랫폼 도메인, 지도/로컬 서비스 활성화를 확인해 주세요.'
  }
  document.head.appendChild(script)
  window.setTimeout(() => {
    if (!mapReady.value) {
      notice.value = '카카오 지도가 아직 준비되지 않았습니다. 등록 도메인은 http://localhost:5173 이어야 하고, 현재 페이지도 localhost로 접속해야 합니다.'
    }
  }, 5000)
}

function initializeKakaoMap() {
  const kakao = window.kakao
  if (!kakao?.maps) {
    notice.value = '카카오 SDK는 로드됐지만 지도 객체를 찾을 수 없습니다.'
    return
  }
  kakao.maps.load(async () => {
    await nextTick()
    if (!mapEl.value) return
    const center = new kakao.maps.LatLng(latitude.value, longitude.value)
    map = new kakao.maps.Map(mapEl.value, { center, level: 4 })
    marker = new kakao.maps.Marker({ position: center })
    marker.setMap(map)
    kakao.maps.event.addListener(map, 'click', (event: { latLng: { getLat: () => number, getLng: () => number } }) => {
      stopLocationWatch()
      updateSelected('선택한 위치', '', event.latLng.getLat(), event.latLng.getLng(), null)
      resolveAddressFromCoords(event.latLng.getLat(), event.latLng.getLng())
      notice.value = '지도에서 위치를 선택했습니다.'
    })
    mapReady.value = true
    notice.value = '카카오 지도가 준비되었습니다.'
  })
}

onMounted(loadKakaoSdk)
onBeforeUnmount(() => stopLocationWatch())
</script>

<template>
  <div class="location-modal" role="dialog" aria-modal="true">
    <div class="location-modal__panel">
      <header class="location-modal__head">
        <strong>약속 장소 공유</strong>
        <button type="button" class="location-modal__icon" aria-label="닫기" @click="emit('close')">
          <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor"
               stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
            <path d="M18 6 6 18" /><path d="m6 6 12 12" />
          </svg>
        </button>
      </header>

      <div class="location-modal__search">
        <input
          v-model="keyword"
          type="search"
          placeholder="장소명 또는 주소 검색"
          @input="scheduleSearch"
        />
        <button type="button" :disabled="loading" @click="useCurrentLocation">
          {{ locating ? '확인 중' : '현재 위치' }}
        </button>
      </div>

      <div v-if="places.length" class="location-results">
        <button
          v-for="place in places"
          :key="place.id || `${place.x}-${place.y}`"
          type="button"
          class="location-results__item"
          @click="choosePlace(place)"
        >
          <strong>{{ place.place_name }}</strong>
          <span>{{ place.road_address_name || place.address_name }}</span>
        </button>
      </div>

      <div
        ref="mapEl"
        class="location-map"
        :class="{ 'location-map--loading': !mapReady }"
      >
        <template v-if="!mapReady">
          <span class="location-map__loader" aria-hidden="true">
            <svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor"
                 stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M20 10c0 4.8-8 11-8 11S4 14.8 4 10a8 8 0 1 1 16 0Z" />
              <circle cx="12" cy="10" r="3" />
            </svg>
          </span>
          <span class="location-map__notice">{{ notice }}</span>
        </template>
      </div>

      <div class="location-form">
        <label>
          <span>장소명</span>
          <input v-model="name" type="text" maxlength="100" placeholder="예: 강남역 2번 출구" />
        </label>
        <label>
          <span>주소</span>
          <input v-model="address" type="text" maxlength="255" placeholder="선택 사항" />
        </label>
        <div class="location-form__grid">
          <label>
            <span>위도</span>
            <input v-model.number="latitude" type="number" step="0.0000001" />
          </label>
          <label>
            <span>경도</span>
            <input v-model.number="longitude" type="number" step="0.0000001" />
          </label>
        </div>
      </div>

      <p v-if="accuracyMeters !== null" class="location-modal__accuracy">
        위치 정확도: 약 {{ accuracyLabel }}
      </p>
      <p class="location-modal__notice">{{ notice }}</p>

      <footer class="location-modal__actions">
        <button type="button" class="location-modal__ghost" @click="emit('close')">취소</button>
        <button type="button" class="location-modal__primary" :disabled="loading" @click="confirm">
          이 장소 공유
        </button>
      </footer>
    </div>
  </div>
</template>

<style scoped>
.location-modal {
  position: fixed;
  inset: 0;
  z-index: 120;
  display: grid;
  place-items: end center;
  background: rgba(20, 17, 13, 0.36);
}
.location-modal__panel {
  width: min(480px, 100%);
  max-height: 92vh;
  overflow-y: auto;
  background: var(--color-canvas);
  border-radius: 18px 18px 0 0;
  box-shadow: 0 -16px 40px rgba(20, 17, 13, 0.18);
}
.location-modal__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 16px 18px 12px;
  border-bottom: 1px solid rgba(20, 17, 13, 0.08);
}
.location-modal__head strong {
  font-size: 16px;
  color: var(--color-ink);
}
.location-modal__icon {
  width: 36px;
  height: 36px;
  border: 0;
  border-radius: 50%;
  display: grid;
  place-items: center;
  color: var(--color-ink);
  background: var(--color-canvas-soft);
}
.location-modal__search {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 8px;
  padding: 14px 16px 10px;
}
.location-modal__search input,
.location-form input {
  width: 100%;
  min-width: 0;
  border: 1px solid rgba(20, 17, 13, 0.12);
  border-radius: 10px;
  padding: 10px 12px;
  color: var(--color-ink);
  background: var(--color-canvas);
  font: inherit;
}
.location-modal__search button,
.location-modal__primary,
.location-modal__ghost {
  border: 0;
  border-radius: 10px;
  padding: 0 14px;
  font-weight: 700;
  cursor: pointer;
}
.location-modal__search button {
  color: var(--color-ink);
  background: var(--color-canvas-soft);
}
.location-results {
  display: grid;
  gap: 4px;
  padding: 0 16px 10px;
}
.location-results__item {
  border: 1px solid rgba(20, 17, 13, 0.08);
  border-radius: 10px;
  padding: 10px 12px;
  text-align: left;
  background: var(--color-canvas);
  cursor: pointer;
}
.location-results__item strong {
  display: block;
  font-size: 13px;
  color: var(--color-ink);
}
.location-results__item span {
  display: block;
  margin-top: 2px;
  font-size: 12px;
  color: var(--color-mute);
}
.location-map {
  height: 240px;
  margin: 0 16px;
  border-radius: 12px;
  overflow: hidden;
  background: var(--color-canvas-soft);
  position: relative;
}
.location-map--loading {
  display: grid;
  place-items: center;
}
.location-map__loader {
  position: absolute;
  left: 50%;
  top: calc(50% - 18px);
  display: grid;
  place-items: center;
  color: var(--color-primary);
  filter: drop-shadow(0 2px 4px rgba(20, 17, 13, 0.25));
  transform: translate(-50%, -50%);
  pointer-events: none;
}
.location-map__notice {
  position: absolute;
  left: 12px;
  right: 12px;
  bottom: 10px;
  padding: 7px 10px;
  border-radius: 9999px;
  color: var(--color-ink);
  background: rgba(255, 255, 255, 0.88);
  font-size: 12px;
  font-weight: 700;
  text-align: center;
  pointer-events: none;
}
.location-form {
  display: grid;
  gap: 10px;
  padding: 14px 16px 4px;
}
.location-form label {
  display: grid;
  gap: 5px;
  font-size: 12px;
  font-weight: 700;
  color: var(--color-body);
}
.location-form__grid {
  display: grid;
  grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
  gap: 8px;
}
.location-modal__notice {
  margin: 8px 16px 0;
  color: var(--color-body);
  font-size: 12px;
}
.location-modal__actions {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
  padding: 14px 16px calc(16px + env(safe-area-inset-bottom, 0));
}
.location-modal__ghost {
  height: 44px;
  color: var(--color-ink);
  background: var(--color-canvas-soft);
}
.location-modal__primary {
  height: 44px;
  color: var(--color-on-primary);
  background: var(--color-primary);
}
.location-modal__primary:disabled {
  color: var(--color-mute);
  background: var(--color-canvas-soft);
  cursor: not-allowed;
}
</style>
