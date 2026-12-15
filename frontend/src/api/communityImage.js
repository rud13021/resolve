import http from './http'

/**
 * 커뮤니티 글 · 댓글 이미지 (docs/design/community_image.md)
 * 본문에는 ![설명](/api/community/images/{32hex}.jpg|png) 표기로 들어간다. 서버(CommunityImageService.IMAGE_MARKUP)와 같은 규칙이다.
 */
export const IMAGE_URL_PREFIX = '/api/community/images/'

/** 본문 이미지 표기. 설명 100자 이내(줄바꿈 · ] 불가), 주소는 우리 서버 이미지 경로만. 1: 설명, 2: 파일 이름 */
export const IMAGE_MARKUP =
  /!\[([^\]\n]{0,100})\]\(\/api\/community\/images\/([0-9a-f]{32}\.(?:jpg|png))\)/g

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
