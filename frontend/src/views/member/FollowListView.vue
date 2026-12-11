<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getMemberFollows, getMyFollows, removeFollower } from '@/api/follow'
import { getMember } from '@/api/member'
import AppModal from '@/components/common/AppModal.vue'
import AppPagination from '@/components/common/AppPagination.vue'
import FollowButton from '@/components/member/FollowButton.vue'
import { useAuthStore } from '@/stores/auth'
import { getErrorMessage } from '@/utils/error'

/**
 * 팔로잉 · 팔로워 목록. 두 라우트가 함께 쓴다.
 * - /mypage/follows           : 내 목록 (memberId 파라미터 없음)
 * - /members/:memberId/follows : 다른 회원의 목록 (비로그인도 볼 수 있다)
 * 목록 종류(type) · 페이지(page)는 URL 쿼리에 둔다.
 */
const PAGE_SIZE = 20

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const TABS = [
  { type: 'following', label: '팔로잉' },
  { type: 'follower', label: '팔로워' },
]

// 다른 회원의 목록이면 그 회원 ID. 내 ID 로 들어왔어도 내 목록으로 본다.
const targetId = computed(() => (route.params.memberId ? Number(route.params.memberId) : null))
const isMine = computed(() => targetId.value === null || targetId.value === auth.memberId)
const type = computed(() => (route.query.type === 'follower' ? 'follower' : 'following'))
const page = computed(() => (/^\d+$/.test(route.query.page ?? '') ? Number(route.query.page) : 0))

const result = ref(null)
const nickname = ref('')
const loading = ref(true)
const errorMessage = ref('')
const notFound = ref(false)
const actionError = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  notFound.value = false
  actionError.value = ''
  const paging = { page: page.value, size: PAGE_SIZE }
  try {
    if (isMine.value) {
      const { data } = await getMyFollows(type.value, paging)
      result.value = data
    } else {
      const [{ data }, profile] = await Promise.all([
        getMemberFollows(targetId.value, type.value, paging),
        getMember(targetId.value),
      ])
      result.value = data
      nickname.value = profile.data.nickname
    }
  } catch (error) {
    result.value = null
    notFound.value = error.response?.status === 404
    errorMessage.value = getErrorMessage(error, '목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch([targetId, type, page], load, { immediate: true })

function selectTab(nextType) {
  if (nextType !== type.value) {
    router.replace({ query: { type: nextType } })
  }
}

function changePage(nextPage) {
  router.push({ query: { ...route.query, page: nextPage === 0 ? undefined : nextPage } })
  window.scrollTo({ top: 0 })
}

/** 버튼을 눌러도 목록에서 바로 빼지 않고 상태만 바꿔, 실수로 눌렀을 때 되돌릴 수 있게 한다. */
function onFollowChange(member, following) {
  member.followedByMe = following
  // 내 목록이면 상단의 내 팔로잉 수도 바뀐다. (다른 회원의 목록 숫자는 그 회원 기준이라 그대로)
  if (isMine.value) result.value.followingCount += following ? 1 : -1
}

/* ───── 팔로워 삭제 (내 팔로워 목록에서만) ───── */
const removeTarget = ref(null)
const removing = ref(false)
const removeOpen = computed({
  get: () => removeTarget.value !== null,
  set: (value) => {
    if (!value && !removing.value) removeTarget.value = null
  },
})
const canRemoveFollower = computed(() => isMine.value && type.value === 'follower')

async function confirmRemove() {
  const member = removeTarget.value
  if (!member) return
  actionError.value = ''
  removing.value = true
  try {
    await removeFollower(member.memberId)
    removing.value = false
    removeTarget.value = null
    // 페이지 구성이 바뀌므로 다시 불러온다. (이 페이지의 마지막 한 명이었으면 앞 페이지로)
    if (result.value.members.content.length === 1 && page.value > 0) changePage(page.value - 1)
    else await load()
  } catch (error) {
    removing.value = false
    removeTarget.value = null
    actionError.value = getErrorMessage(error, '팔로워를 삭제하지 못했어요.')
  }
}

function countOf(tabType) {
  if (!result.value) return ''
  return tabType === 'following' ? result.value.followingCount : result.value.followerCount
}

const title = computed(() => (isMine.value ? '팔로우' : `${nickname.value}님의 팔로우`))
const backLink = computed(() =>
  isMine.value
    ? { to: { name: 'mypage' }, label: '← 마이페이지' }
    : { to: { name: 'member-profile', params: { memberId: targetId.value } }, label: '← 프로필' },
)

const emptyText = computed(() => {
  if (isMine.value) {
    return type.value === 'following'
      ? '아직 팔로우한 회원이 없어요. 커뮤니티에서 다른 회원을 찾아보세요.'
      : '아직 나를 팔로우한 회원이 없어요.'
  }
  return type.value === 'following' ? '아직 팔로우한 회원이 없어요.' : '아직 팔로워가 없어요.'
})
</script>

<template>
  <section class="follow-page">
    <div class="page-head">
      <RouterLink :to="backLink.to" class="back-link">{{ backLink.label }}</RouterLink>
      <h1 class="page-title">{{ title }}</h1>
    </div>

    <div class="tabs" role="tablist">
      <button
        v-for="tab in TABS"
        :key="tab.type"
        type="button"
        role="tab"
        class="tab"
        :class="{ active: type === tab.type }"
        :aria-selected="type === tab.type"
        @click="selectTab(tab.type)"
      >
        {{ tab.label }} <span class="tab-count">{{ countOf(tab.type) }}</span>
      </button>
    </div>

    <div class="card list-card">
      <div v-if="loading" class="state-box">불러오는 중…</div>

      <div v-else-if="errorMessage" class="state-box">
        <p>{{ notFound ? '탈퇴했거나 존재하지 않는 회원이에요.' : errorMessage }}</p>
        <button v-if="!notFound" class="btn btn-secondary" type="button" @click="load">
          다시 시도
        </button>
        <RouterLink v-else :to="{ name: 'home' }" class="text-link">홈으로</RouterLink>
      </div>

      <div v-else-if="result.members.content.length === 0" class="state-box">
        <p>{{ emptyText }}</p>
        <RouterLink
          v-if="isMine && type === 'following'"
          :to="{ name: 'boards' }"
          class="text-link"
        >
          커뮤니티 둘러보기
        </RouterLink>
      </div>

      <template v-else>
        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>
        <ul class="member-list">
          <li v-for="member in result.members.content" :key="member.memberId" class="member-item">
            <RouterLink
              :to="{ name: 'member-profile', params: { memberId: member.memberId } }"
              class="member-link"
            >
              <span class="avatar" aria-hidden="true">{{ member.nickname.charAt(0) }}</span>
              <span>
                <span class="nickname">{{ member.nickname }}</span>
                <span class="meta">{{ member.schoolLevel }} {{ member.grade ?? '' }}</span>
              </span>
            </RouterLink>
            <!-- 본인 행에는 팔로우 버튼을 두지 않는다. -->
            <span v-if="member.memberId !== auth.memberId" class="member-actions">
              <FollowButton
                :member-id="member.memberId"
                :following="member.followedByMe"
                size="sm"
                @change="onFollowChange(member, $event)"
                @error="actionError = $event"
              />
              <button
                v-if="canRemoveFollower"
                type="button"
                class="btn btn-danger follow-remove"
                @click="removeTarget = member"
              >
                삭제
              </button>
            </span>
          </li>
        </ul>
      </template>
    </div>

    <AppModal v-model:open="removeOpen" title="팔로워 삭제">
      <p class="confirm-message">
        <strong>{{ removeTarget?.nickname }}</strong
        >님을 팔로워에서 삭제할까요? 상대에게 알림은 가지 않고, 상대가 다시 팔로우할 수 있어요.
      </p>
      <template #footer>
        <button
          type="button"
          class="btn btn-secondary"
          :disabled="removing"
          @click="removeOpen = false"
        >
          취소
        </button>
        <button type="button" class="btn btn-danger" :disabled="removing" @click="confirmRemove">
          {{ removing ? '삭제 중…' : '삭제' }}
        </button>
      </template>
    </AppModal>

    <AppPagination
      v-if="result"
      :page="result.members.page"
      :total-pages="result.members.totalPages"
      @change="changePage"
    />
  </section>
</template>

<style scoped>
.follow-page {
  max-width: 720px;
  margin: 0 auto;
}

.page-head {
  margin-bottom: 16px;
}

.back-link {
  font-size: 14px;
  color: var(--color-text-sub);
}

.tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 12px;
  border-bottom: 1px solid var(--color-border);
}

.tab {
  padding: 10px 16px;
  border: none;
  border-bottom: 2px solid transparent;
  background: none;
  color: var(--color-text-sub);
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.tab.active {
  color: var(--color-primary);
  border-bottom-color: var(--color-primary);
}

.tab-count {
  margin-left: 4px;
  font-weight: 500;
}

.list-card {
  padding: 8px 20px;
}

.list-card .alert {
  margin: 12px 0;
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
  display: block;
  font-weight: 600;
}

.follow-remove {
  min-height: 34px;
  padding: 0 12px;
  font-size: 14px;
}

.confirm-message {
  margin: 0;
  line-height: 1.6;
}

.member-actions {
  display: flex;
  flex-shrink: 0;
  gap: 6px;
}

.meta {
  display: block;
  font-size: 13px;
  color: var(--color-text-sub);
}
</style>
