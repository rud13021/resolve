<script setup>
import { ref, watch } from 'vue'
import { RouterLink, useRoute } from 'vue-router'
import { getMember } from '@/api/member'
import FollowButton from '@/components/member/FollowButton.vue'
import FollowRelationBadge from '@/components/member/FollowRelationBadge.vue'
import { getErrorMessage } from '@/utils/error'

const route = useRoute()

const profile = ref(null)
const loading = ref(true)
const errorMessage = ref('')
const notFound = ref(false)
const actionError = ref('')

async function loadProfile() {
  loading.value = true
  errorMessage.value = ''
  notFound.value = false
  actionError.value = ''
  try {
    const { data } = await getMember(route.params.memberId)
    profile.value = data
  } catch (error) {
    profile.value = null
    notFound.value = error.response?.status === 404
    errorMessage.value = getErrorMessage(error, '프로필을 불러오지 못했어요.')
  } finally {
    loading.value = false
  }
}

// 같은 화면에서 다른 회원 프로필로 이동해도 다시 불러온다.
watch(() => route.params.memberId, loadProfile, { immediate: true })

function onFollowChange(following) {
  profile.value.followedByMe = following
  profile.value.followerCount += following ? 1 : -1
}
</script>

<template>
  <section class="profile-page">
    <div v-if="loading" class="card state-box">프로필을 불러오는 중…</div>

    <div v-else-if="!profile" class="card state-box">
      <p>{{ notFound ? '탈퇴했거나 존재하지 않는 회원이에요.' : errorMessage }}</p>
      <button v-if="!notFound" class="btn btn-secondary" type="button" @click="loadProfile">
        다시 시도
      </button>
      <RouterLink v-else :to="{ name: 'home' }" class="text-link">홈으로</RouterLink>
    </div>

    <div v-else class="card profile-card">
      <div class="avatar" aria-hidden="true">{{ profile.nickname.charAt(0) }}</div>

      <div class="profile-body">
        <h1 class="nickname">
          {{ profile.nickname }}
          <FollowRelationBadge
            v-if="!profile.me"
            :followed-by-me="profile.followedByMe"
            :follows-me="profile.followsMe"
          />
        </h1>
        <p class="meta">
          {{ profile.schoolLevel }} {{ profile.grade ?? '' }}
          <span v-if="profile.targetLevel"> · 목표: {{ profile.targetLevel }}</span>
        </p>
        <p class="counts">
          <RouterLink
            :to="{
              name: 'member-follows',
              params: { memberId: profile.memberId },
              query: { type: 'follower' },
            }"
            class="count-link"
          >
            <strong>{{ profile.followerCount }}</strong> 팔로워
          </RouterLink>
          <RouterLink
            :to="{
              name: 'member-follows',
              params: { memberId: profile.memberId },
              query: { type: 'following' },
            }"
            class="count-link"
          >
            <strong>{{ profile.followingCount }}</strong> 팔로잉
          </RouterLink>
        </p>
        <p v-if="actionError" class="alert alert-error" role="alert">{{ actionError }}</p>
      </div>

      <RouterLink v-if="profile.me" :to="{ name: 'mypage' }" class="btn btn-secondary">
        마이페이지
      </RouterLink>
      <FollowButton
        v-else
        :member-id="profile.memberId"
        :following="profile.followedByMe"
        @change="onFollowChange"
        @error="actionError = $event"
      />
    </div>
  </section>
</template>

<style scoped>
.profile-page {
  max-width: 720px;
  margin: 0 auto;
}

.profile-card {
  display: flex;
  align-items: center;
  gap: 24px;
}

.avatar {
  display: grid;
  place-items: center;
  flex-shrink: 0;
  width: 80px;
  height: 80px;
  border-radius: 50%;
  background: var(--color-primary);
  color: #fff;
  font-size: 32px;
  font-weight: 700;
}

.profile-body {
  flex: 1;
  min-width: 0;
}

.nickname {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 8px;
  margin: 0 0 4px;
  font-size: 22px;
}

.meta {
  margin: 0 0 10px;
  color: var(--color-text-sub);
}

.counts {
  display: flex;
  gap: 16px;
  margin: 0;
  color: var(--color-text-sub);
}

.counts strong {
  color: var(--color-text);
}

.count-link {
  color: inherit;
}

.count-link:hover {
  color: var(--color-primary);
}

.alert {
  margin-top: 12px;
}

@media (max-width: 600px) {
  .profile-card {
    flex-direction: column;
    text-align: center;
  }

  .counts {
    justify-content: center;
  }
}
</style>
