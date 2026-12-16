import http from './http'
import { IMAGE_MARKUP, IMAGE_URL_PREFIX } from '@/utils/imageTokens'

/**
 * 커뮤니티 글 · 댓글 이미지 (docs/design/community_image.md)
 * 본문에는 ![설명](/api/community/images/{32hex}.jpg|png) 표기로 들어간다. 서버(CommunityImageService.IMAGE_MARKUP)와 같은 규칙이다.
 */
// 표기 규칙은 node 검사 스크립트도 쓰도록 utils/imageTokens.js 에 둔다.
export { IMAGE_MARKUP, IMAGE_URL_PREFIX }

/** 서버 설정(app.upload)과 같은 장수 제한 */
export const MAX_BOARD_IMAGES = 10
export const MAX_COMMENT_IMAGES = 2

/** <img src> 로 쓸 주소. 프로덕션에서 API 도메인이 다르면(VITE_API_BASE_URL) 앞에 붙인다. */
export const communityImageSrc = (fileName) =>
  `${http.defaults.baseURL ?? ''}${IMAGE_URL_PREFIX}${fileName}`

/** 본문에 쓰인 이미지 수 (같은 이미지를 두 번 써도 1장) */
export function countImages(text) {
  const names = new Set()
  for (const match of (text ?? '').matchAll(IMAGE_MARKUP)) names.add(match[2])
  return names.size
}

/** 업로드는 사진 크기 · 회선에 따라 오래 걸릴 수 있어 기본(10초)보다 길게 기다린다. */
const UPLOAD_TIMEOUT = 60000

/**
 * 이미지 업로드 → { imageId, url, width, height }. url 을 본문에 ![설명](url) 로 넣는다.
 * @param onProgress 0 ~ 1 진행률
 */
export function uploadCommunityImage(file, onProgress) {
  const formData = new FormData()
  formData.append('image', file)
  return http.post('/api/community/images', formData, {
    timeout: UPLOAD_TIMEOUT,
    onUploadProgress: (event) => {
      if (onProgress && event.total) onProgress(event.loaded / event.total)
    },
  })
}
