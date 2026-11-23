import { computed, onBeforeUnmount, ref } from 'vue'

export interface ImageItem {
  id: string
  file: File
  previewUrl: string
}

const MAX_IMAGES = 10
const MAX_IMAGE_SIZE = 5 * 1024 * 1024
const ALLOWED_TYPES = new Set(['image/png', 'image/jpeg', 'image/webp'])

export function useImageUpload(initialFiles: File[] = []) {
  const items = ref<ImageItem[]>(initialFiles.map(toImageItem))
  const error = ref('')

  const files = computed(() => items.value.map((item) => item.file))
  const canAddMore = computed(() => items.value.length < MAX_IMAGES)

  function addFiles(nextFiles: FileList | File[], existingCount = 0) {
    error.value = ''
    const selected = Array.from(nextFiles)
    const remaining = MAX_IMAGES - existingCount - items.value.length
    if (remaining <= 0) {
      error.value = `이미지는 최대 ${MAX_IMAGES}장까지 첨부할 수 있어요.`
      return
    }
    const accepted: ImageItem[] = []
    for (const file of selected) {
      const validationError = validateImageFile(file)
      if (validationError) {
        error.value = validationError
        continue
      }
      if (accepted.length >= remaining) {
        error.value = `이미지는 최대 ${MAX_IMAGES}장까지 첨부할 수 있어요.`
        break
      }
      accepted.push(toImageItem(file))
    }
    items.value = [...items.value, ...accepted]
  }

  function removeImage(id: string) {
    const target = items.value.find((item) => item.id === id)
    if (target) URL.revokeObjectURL(target.previewUrl)
    items.value = items.value.filter((item) => item.id !== id)
  }

  function clearImages() {
    items.value.forEach((item) => URL.revokeObjectURL(item.previewUrl))
    items.value = []
    error.value = ''
  }

  onBeforeUnmount(clearImages)

  return {
    items,
    files,
    error,
    canAddMore,
    addFiles,
    removeImage,
    clearImages,
  }
}

export function validateImageFile(file: File): string {
  if (!ALLOWED_TYPES.has(file.type)) {
    return '이미지는 PNG, JPG, WEBP 형식만 첨부할 수 있어요.'
  }
  if (file.size > MAX_IMAGE_SIZE) {
    return '이미지는 한 장당 5MB 이하만 첨부할 수 있어요.'
  }
  return ''
}

function toImageItem(file: File): ImageItem {
  return {
    id: `${file.name}-${file.size}-${file.lastModified}-${uniqueId()}`,
    file,
    previewUrl: URL.createObjectURL(file),
  }
}

function uniqueId(): string {
  return globalThis.crypto?.randomUUID?.() ?? Math.random().toString(36).slice(2)
}
