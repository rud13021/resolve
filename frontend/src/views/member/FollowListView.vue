<script setup>
import { computed, ref, watch } from 'vue'
import { RouterLink, useRoute, useRouter } from 'vue-router'
import { getMyFollows } from '@/api/follow'
import FollowButton from '@/components/member/FollowButton.vue'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()
const router = useRouter()

const TABS = [
  { type: 'following', label: '팔로잉' },
  { type: 'follower', label: '팔로워' },
]

const type = computed(() => (route.query.type === 'follower' ? 'follower' : 'following'))
const result = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const actionError = ref('')

async function load() {
  loading.value = true
  errorMessage.value = ''
  actionError.value = ''
  try {
    const { data } = await getMyFollows(type.value)
    result.value = data
  } catch (error) {
    result.value = null
    errorMessage.value = getErrorMessage(error, '목록을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

watch(type, load, { immediate: true })

function selectTab(nextType) {
  if (nextType !== type.value) {
    router.replace({ query: { type: nextType } })
  }
}

/** 버튼을 눌러도 목록에서 바로 빼지 않고 상태만 바꿔, 실수로 눌렀을 때 되돌릴 수 있게 한다. */
function onFollowChange(member, following) {
  member.followedByMe = following
  result.value.followingCount += following ? 1 : -1
}

function countOf(tabType) {
  if (!result.value) return ''
  return tabType === 'following' ? result.value.followingCount : result.value.followerCount
}

const emptyText = computed(() =>
  type.value === 'following'
    ? '아직 팔로우한 회원이 없어요. 커뮤니티에서 다른 회원을 찾아보세요.'
    : '아직 나를 팔로우한 회원이 없어요.',
)
</script>

<template>
  <section class="follow-page">
    <div class="page-head">
      <RouterLink :to="{ name: 'mypage' }" class="back-link">← 마이페이지</RouterLink>
      <h1 class="page-title">팔로우</h1>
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
        <p>{{ errorMessage }}</p>
        <button class="btn btn-secondary" type="button" @click="load">다시 시도</button>
      </div>

      <div v-else-if="result.members.length === 0" class="state-box">
        <p>{{ emptyText }}</p>
        <RouterLink v-if="type === 'following'" :to="{ name: 'boards' }" class="text-link">
          커뮤니티 둘러보기
        </RouterLink>
      </div>

      <template v-else>
        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>
        <ul class="member-list">
          <li v-for="member in result.members" :key="member.memberId" class="member-item">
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
            <FollowButton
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

.meta {
  display: block;
  font-size: 13px;
  color: var(--color-text-sub);
}
</style>
