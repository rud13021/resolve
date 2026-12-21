import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'

/**
 * 관리자 목록 화면의 URL 쿼리 도우미. 필터 · 페이지 · 열린 상세(detail)를 쿼리에 둔다. (새로고침 · 뒤로 가기 유지)
 *   const { page, detailId, pick, updateQuery } = useAdminQuery()
 *   pick('status', ['ACTIVE', 'SUSPENDED'])  → 허용된 값이면 그 값, 아니면 undefined
 */
export function useAdminQuery() {
  const route = useRoute()
  const router = useRouter()

  const digits = (value) => (/^\d+$/.test(value ?? '') ? Number(value) : null)

  const page = computed(() => digits(route.query.page) ?? 0)
  const detailId = computed(() => digits(route.query.detail))

  function pick(key, allowed) {
    const value = route.query[key]
    if (typeof value !== 'string' || value === '') return undefined
    if (allowed && !allowed.includes(value)) return undefined
    return value
  }

  /** undefined · null · '' 인 키는 쿼리에서 지운다. 상세 열고 닫기는 기록을 쌓지 않게 replace 를 쓴다. */
  function updateQuery(changes, { replace = false } = {}) {
    const next = { ...route.query, ...changes }
    Object.keys(next).forEach((key) => {
      if (next[key] === undefined || next[key] === null || next[key] === '') delete next[key]
    })
    return replace ? router.replace({ query: next }) : router.push({ query: next })
  }

  function changePage(target) {
    updateQuery({ page: target === 0 ? undefined : target })
    window.scrollTo({ top: 0 })
  }

  const openDetail = (id) => updateQuery({ detail: id }, { replace: true })
  const closeDetail = () => updateQuery({ detail: undefined }, { replace: true })

  return {
    route,
    router,
    page,
    detailId,
    pick,
    digits,
    updateQuery,
    changePage,
    openDetail,
    closeDetail,
  }
}
