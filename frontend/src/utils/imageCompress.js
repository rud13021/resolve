/**
 * 업로드 전에 브라우저에서 이미지를 줄인다. (docs/design/community_image.md 7단계, 새 라이브러리 없음)
 * - 사진 방향(EXIF)을 반영해 그린 뒤 긴 변 2048px 로 줄이고, PNG 는 PNG 로 · 그 밖(JPG · WEBP · HEIC 등)은 JPEG 0.85 로 바꾼다.
 *   canvas 로 다시 만든 파일에는 위치 정보 같은 EXIF 가 남지 않는다. (서버도 다시 지운다)
 * - 이미 2048px 이하 · 1MB 이하인 JPG/PNG 는 그대로 보낸다.
 * - 브라우저가 그리지 못하는 형식이면 원본을 그대로 보내고, 서버가 형식을 안내한다.
 */
const MAX_LONG_EDGE = 2048
const JPEG_QUALITY = 0.85
const KEEP_AS_IS_BYTES = 1024 * 1024

export async function compressImage(file) {
  if (typeof createImageBitmap !== 'function') return file
  let bitmap
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' })
  } catch {
    return file
  }
  try {
    const { width, height } = bitmap
    const longEdge = Math.max(width, height)
    const simple = file.type === 'image/jpeg' || file.type === 'image/png'
    if (simple && file.size <= KEEP_AS_IS_BYTES && longEdge <= MAX_LONG_EDGE) return file

    const scale = Math.min(1, MAX_LONG_EDGE / longEdge)
    const canvas = document.createElement('canvas')
    canvas.width = Math.max(1, Math.round(width * scale))
    canvas.height = Math.max(1, Math.round(height * scale))
    const context = canvas.getContext('2d')
    if (!context) return file
    context.drawImage(bitmap, 0, 0, canvas.width, canvas.height)

    const type = file.type === 'image/png' ? 'image/png' : 'image/jpeg'
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, type, JPEG_QUALITY))
    if (!blob) return file
    const baseName = (file.name || 'image').replace(/\.[^.]+$/, '')
    return new File([blob], `${baseName}.${type === 'image/png' ? 'png' : 'jpg'}`, { type })
  } catch {
    return file
  } finally {
    bitmap.close?.()
  }
}
