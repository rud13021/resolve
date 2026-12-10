/**
 * 개념별 영상 학습 리졸버 (3단계 하이브리드 + 쇼츠/무관 영상 자동 필터링)
 * 1) CURATED_CONCEPT_VIDEOS: 시연용 핵심 개념 수동 고정 (유튜브 11자리 videoId)
 * 2) YouTube Data API v3 (VITE_YOUTUBE_API_KEY 설정 시):
 *    - videoDuration='medium'(4~20분)으로 #shorts 원천 차단
 *    - 후보 8개 중 제목·설명 키워드 일치도 + 교육 채널 스코어링
 *    - 임계값 미만이면 무관한 영상을 억지로 띄우지 않고 검색 버튼만 표시
 * 3) 폴백: 칸아카데미 한국어 & 유튜브 개념 강의 원클릭 검색 링크
 */

const CACHE_PREFIX = 'resolve_concept_video_v2:'

/**
 * 시연 핵심 개념 수동 고정 맵 (검증된 유튜브 11자리 videoId)
 * 예: '도수분포표': { videoId: 'XXXXXXXXXXX', title: '도수분포표 핵심 정리', channelTitle: 'Khan Academy 한국어' }
 */
export const CURATED_CONCEPT_VIDEOS = {}

const CLICKBAIT_PATTERN =
  /#shorts|쇼츠|1분\s*수학|10초|30초|나만\s*몰랐|충격|레전드|활동지\s*무료|브이로그|먹방|ASMR/i

const TRUSTED_CHANNEL_PATTERN =
  /khan\s*academy|칸아카데미|ebs|수악중독|개념원리|정승제|현우진|매쓰|math|수학|중학|고등|초등|쌤|선생님|티처|교육|강의/i

const STOPWORDS = new Set([
  '알아보기',
  '이해하기',
  '설명하기',
  '나타내기',
  '구하기',
  '비교하기',
  '조사하여',
  '이용하여',
  '활용하기',
  '활용',
  '개념',
  '의미',
  '성질',
  '방법',
  '관계',
  '계산',
  '문제',
  '풀이',
  '대한',
  '하는',
  '하기',
  '으로',
  '에서',
])

/** LaTeX 기호($, \, {})를 제거해 검색에 적합한 순수 개념명으로 정제 */
export function cleanConceptKeyword(rawName) {
  return String(rawName || '')
    .replace(/\$/g, '')
    .replace(/\\[a-zA-Z]+/g, ' ')
    .replace(/[{}]/g, '')
    .replace(/\s+/g, ' ')
    .trim()
}

export function getKhanAcademySearchUrl(conceptName) {
  const q = cleanConceptKeyword(conceptName)
  return `https://ko.khanacademy.org/search?page_search_query=${encodeURIComponent(q)}`
}

export function getYouTubeSearchUrl(conceptName, semester = '') {
  const q = cleanConceptKeyword(conceptName)
  const schoolHint = semester && /^[초중고]/.test(semester) ? `${semester.slice(0, 2)} ` : ''
  return `https://www.youtube.com/results?search_query=${encodeURIComponent(`${schoolHint}${q} 수학 개념 강의`)}`
}

export function getYouTubeEmbedUrl(videoId) {
  return `https://www.youtube-nocookie.com/embed/${encodeURIComponent(videoId)}?rel=0`
}

export function hasYouTubeApiKey() {
  const key = (import.meta.env.VITE_YOUTUBE_API_KEY || '').trim()
  return Boolean(key && !key.includes('여기에'))
}

function decodeHtmlEntities(str) {
  if (!str) return ''
  const doc = new DOMParser().parseFromString(str, 'text/html')
  return doc.documentElement.textContent || str
}

function readCache(cacheKey) {
  try {
    const raw = localStorage.getItem(cacheKey)
    if (!raw) return null
    const parsed = JSON.parse(raw)
    if (parsed && parsed.notFound) return { notFound: true }
    if (parsed && parsed.videoId) {
      return {
        ...parsed,
        title: decodeHtmlEntities(parsed.title),
        channelTitle: decodeHtmlEntities(parsed.channelTitle),
      }
    }
  } catch {
    // storage 접근 불가 환경 무시
  }
  return null
}

function writeCache(cacheKey, payload) {
  try {
    localStorage.setItem(cacheKey, JSON.stringify(payload))
  } catch {
    // storage 용량 초과 등 무시
  }
}

function extractCoreTokens(cleanName) {
  const rawTokens = cleanName
    .replace(/[(),·ㆍ]/g, ' ')
    .split(/\s+/)
    .map((t) => t.replace(/(은|는|이|가|을|를|의|로|으로|와|과|에서|하여)$/g, '').trim())
    .filter(Boolean)

  const filtered = rawTokens.filter((t) => t.length >= 2 && !STOPWORDS.has(t))
  if (filtered.length > 0) return [...new Set(filtered)]
  return [...new Set(rawTokens)]
}

function scoreCandidate(item, cleanName, coreTokens) {
  const title = decodeHtmlEntities(item.snippet?.title || '')
  const desc = decodeHtmlEntities(item.snippet?.description || '')
  const channel = decodeHtmlEntities(item.snippet?.channelTitle || '')

  if (!item.id?.videoId || !title) return -999
  if (CLICKBAIT_PATTERN.test(title)) return -999

  const normTitle = title.replace(/\s+/g, '').toLowerCase()
  const normDesc = desc.replace(/\s+/g, '').toLowerCase()
  const normConcept = cleanName.replace(/\s+/g, '').toLowerCase()

  let score = 0
  let titleHits = 0

  if (normConcept.length >= 2 && normTitle.includes(normConcept)) {
    score += 65
    titleHits += 2
  }

  for (const token of coreTokens) {
    const normTok = token.toLowerCase()
    if (normTitle.includes(normTok)) {
      score += 24
      titleHits += 1
    } else if (normDesc.includes(normTok)) {
      score += 7
    }
  }

  // 제목에 핵심 개념 키워드가 단 하나도 없으면 무관한 영상으로 탈락
  if (titleHits === 0) return -100

  if (TRUSTED_CHANNEL_PATTERN.test(channel)) score += 16
  if (/수학|개념|강의|정리|유형|단원|학기|중[1-3]|고[1-3]|초[1-6]/i.test(title)) score += 8

  return score
}

async function searchYouTubeApi(query, apiKey, cleanName, coreTokens) {
  const params = new URLSearchParams({
    part: 'snippet',
    type: 'video',
    videoEmbeddable: 'true',
    videoDuration: 'medium', // 4~20분: #shorts(1분 미만) 원천 차단
    safeSearch: 'strict',
    relevanceLanguage: 'ko',
    maxResults: '8',
    q: query,
    key: apiKey,
  })

  const res = await fetch(`https://www.googleapis.com/youtube/v3/search?${params.toString()}`)
  if (!res.ok) {
    throw new Error(`YouTube API HTTP ${res.status}`)
  }

  const data = await res.json()
  const items = Array.isArray(data?.items) ? data.items : []

  let bestItem = null
  let bestScore = -Infinity

  for (const item of items) {
    const sc = scoreCandidate(item, cleanName, coreTokens)
    if (sc > bestScore) {
      bestScore = sc
      bestItem = item
    }
  }

  // 관련도 임계값(24점) 이상일 때만 임베드 영상 채택
  if (!bestItem || bestScore < 24) return null

  return {
    videoId: bestItem.id.videoId,
    title: decodeHtmlEntities(bestItem.snippet?.title || cleanName),
    channelTitle: decodeHtmlEntities(bestItem.snippet?.channelTitle || 'YouTube'),
    source: 'youtube-api',
  }
}

/**
 * 선택된 개념 노드에 대한 임베드 가능 영상 조회
 */
export async function resolveConceptVideo(node) {
  if (!node) return null

  const cleanName = cleanConceptKeyword(node.name)
  if (!cleanName) return null

  // 1) 수동 큐레이션 우선
  const curated = CURATED_CONCEPT_VIDEOS[node.conceptId] || CURATED_CONCEPT_VIDEOS[cleanName]
  if (curated?.videoId) {
    return {
      ...curated,
      title: decodeHtmlEntities(curated.title),
      channelTitle: decodeHtmlEntities(curated.channelTitle),
      source: 'curated',
    }
  }

  // 2) 캐시 조회
  const cacheKey = `${CACHE_PREFIX}${node.conceptId || cleanName}`
  const cached = readCache(cacheKey)
  if (cached) {
    return cached.notFound ? null : cached
  }

  // 3) YouTube Data API v3 자동 검색 (키가 있을 때만)
  const apiKey = (import.meta.env.VITE_YOUTUBE_API_KEY || '').trim()
  if (!apiKey || apiKey.includes('여기에')) {
    return null
  }

  const coreTokens = extractCoreTokens(cleanName)
  const schoolHint =
    node.semester && /^[초중고]/.test(node.semester) ? `${node.semester.slice(0, 2)} ` : ''

  try {
    // 1차: 학년 힌트 + 개념명 + 수학 개념 강의
    let found = await searchYouTubeApi(
      `${schoolHint}${cleanName} 수학 개념 강의`,
      apiKey,
      cleanName,
      coreTokens,
    )
    // 2차: 칸아카데미 한국어 우선 검색
    if (!found) {
      found = await searchYouTubeApi(`칸아카데미 ${cleanName} 수학`, apiKey, cleanName, coreTokens)
    }

    if (found) {
      writeCache(cacheKey, found)
    } else {
      writeCache(cacheKey, { notFound: true })
    }
    return found
  } catch {
    return null
  }
}
