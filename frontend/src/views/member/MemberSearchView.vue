<script setup>
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { searchMembers } from '@/api/member'
import AppPagination from '@/components/common/AppPagination.vue'
import FollowButton from '@/components/member/FollowButton.vue'
import FollowRelationBadge from '@/components/member/FollowRelationBadge.vue'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

/** 회원 검색 (닉네임). 검색어 · 페이지는 URL 쿼리(keyword, page)에 둔다. 로그인하지 않아도 쓸 수 있다. */
const PAGE_SIZE = 20
const MIN_LENGTH = 2
const SEARCH_DELAY_MS = 300

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const keyword = computed(() => (typeof route.query.keyword === 'string' ? route.query.keyword : ''))
const page = computed(() => (/^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0))
const searchable = computed(() => keyword.value.trim().length >= MIN_LENGTH)

const result = ref(null)
const loading = ref(false)
const errorMessage = ref('')
const actionError = ref('')

async function load() {
  errorMessage.value = ''
  actionError.value = ''
  if (!searchable.value) {
    result.value = null
    return
  }
  loading.value = true
  try {
    const { data } = await searchMembers({
      keyword: keyword.value,
      page: page.value,
      size: PAGE_SIZE,
    })
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '회원을 찾지 못했어요. 잠시 후 다시 시도해 주세요.')
  } finally {
    loading.value = false
  }
}

watch([keyword, page], load, { immediate: true })

/* 입력이 멈추고 300ms 뒤에 검색하고, 페이지는 처음으로 돌린다. */
const searchInput = ref(keyword.value)
let searchTimer = null

watch(keyword, (value) => {
  if (value !== searchInput.value.trim()) searchInput.value = value
})

function onSearchInput() {
  clearTimeout(searchTimer)
  searchTimer = setTimeout(() => {
    const next = searchInput.value.trim()
    if (next === keyword.value) return
    router.replace({ query: { keyword: next || undefined } })
  }, SEARCH_DELAY_MS)
}

onBeforeUnmount(() => clearTimeout(searchTimer))

function changePage(nextPage) {
  router.push({ query: { ...route.query, page: nextPage === 0 ? undefined : nextPage } })
  window.scrollTo({ top: 0 })
}

function onFollowChange(member, following) {
  member.followedByMe = following
  member.followerCount += following ? 1 : -1
}

const hint = computed(() => {
  const typed = searchInput.value.trim()
  if (typed.length === 0) return '닉네임으로 다른 회원을 찾아보세요.'
  if (typed.length < MIN_LENGTH) return '검색어를 2자 이상 입력해 주세요.'
  return ''
})
</script>

<template>
  <section class="search-page">
    <h1 class="page-title">회원 찾기</h1>

    <div class="search-box">
      <input
        v-model="searchInput"
        type="search"
        class="input"
        placeholder="닉네임을 2자 이상 입력해 주세요"
        aria-label="닉네임으로 회원 찾기"
        maxlength="20"
        autofocus
        @input="onSearchInput"
      />
    </div>

    <div class="card list-card">
      <div v-if="hint && !searchable" class="state-box">
        <p>{{ hint }}</p>
      </div>

      <div v-else-if="loading" class="state-box">찾는 중…</div>

      <div v-else-if="errorMessage" class="state-box">
        <p>{{ errorMessage }}</p>
        <button class="btn btn-secondary" type="button" @click="load">다시 시도</button>
      </div>

      <div v-else-if="result && result.content.length === 0" class="state-box">
        <p>'{{ keyword }}'(이)가 들어간 닉네임이 없어요.</p>
      </div>

      <template v-else-if="result">
        <p class="result-count">회원 {{ result.totalElements }}명</p>
        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>
        <ul class="member-list">
          <li v-for="member in result.content" :key="member.memberId" class="member-item">
            <RouterLink
              :to="{ name: 'member-profile', params: { memberId: member.memberId } }"
              class="member-link"
            >
              <span class="avatar" aria-hidden="true">{{ member.nickname.charAt(0) }}</span>
              <span>
                <span class="nickname">
                  {{ member.nickname }}
                  <FollowRelationBadge
                    :followed-by-me="member.followedByMe"
                    :follows-me="member.followsMe"
                  />
                </span>
                <span class="meta">
                  {{ member.schoolLevel }} {{ member.grade ?? '' }} · 팔로워
                  {{ member.followerCount }}
                </span>
              </span>
            </RouterLink>
            <FollowButton
              v-if="member.memberId !== auth.memberId"
              :member-id="member.memberId"
              :following="member.followedByMe"
              size="sm"
              @change="onFollowChange(member, $event)"
              @error="actionError = $event"
            />
          </li>
        </ul>
      </template>
    </div>

    <AppPagination
      v-if="result && searchable"
      :page="result.page"
      :total-pages="result.totalPages"
      @change="changePage"
    />
  </section>
</template>

<style scoped>
.search-page {
  max-width: 720px;
  margin: 0 auto;
}

.page-title {
  margin-bottom: 16px;
}

.search-box {
  margin-bottom: 12px;
}

.search-box .input {
  width: 100%;
}

.list-card {
  padding: 8px 20px;
}

.list-card .alert {
  margin: 12px 0;
}

.result-count {
  margin: 12px 0 4px;
  font-size: 13px;
  color: var(--color-text-sub);
}

.member-list {
  margin: 0;
  padding: 0;
  list-style: none;
}

.member-item {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 14px 0;
}

.member-item + .member-item {
  border-top: 1px solid var(--color-border);
}

.member-link {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  font-weight: 700;
}

.nickname {
  display: flex;
  align-items: center;
  gap: 6px;
  font-weight: 600;
}

.meta {
  display: block;
  font-size: 13px;
  color: var(--color-text-sub);
}
</style>
