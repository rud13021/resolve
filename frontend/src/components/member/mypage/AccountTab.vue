<script setup>
import { computed } from 'vue'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useMembershipStore } from '@/stores/membership'
import LoginIdCard from '@/components/member/mypage/LoginIdCard.vue'
import PasswordCard from '@/components/member/mypage/PasswordCard.vue'
import MembershipCard from '@/components/member/mypage/MembershipCard.vue'
import WithdrawCard from '@/components/member/mypage/WithdrawCard.vue'

/** 마이페이지 "계정" 탭: 아이디 설정, 로그인 방식 · 비밀번호 변경, 멤버십 · 결제, 로그아웃, 회원 탈퇴 */
defineProps({
  profileReady: { type: Boolean, default: false },
})

const auth = useAuthStore()
const membership = useMembershipStore()
const router = useRouter()
const member = computed(() => auth.member)
// Google 로 가입한 회원은 비밀번호가 없어 비밀번호 변경을 보여 주지 않는다.
const isGoogleMember = computed(() => auth.member?.provider === 'GOOGLE')

/** 헤더의 로그아웃과 같다. */
async function logout() {
  membership.reset()
  await auth.logout()
  router.push({ name: 'home' })
}
</script>

<template>
  <template v-if="member">
    <LoginIdCard :profile-ready="profileReady" />

    <div v-if="isGoogleMember" class="card">
      <h2 class="section-title">로그인 방식</h2>
      <p class="meta">
        Google 계정({{ member.email }})으로 로그인하는 회원이에요. 비밀번호가 없어서 비밀번호 변경은
        사용할 수 없어요.
      </p>
    </div>
    <template v-else>
      <div class="card">
        <h2 class="section-title">로그인 방식</h2>
        <p class="meta">
          <template v-if="member.loginId">
            이메일 또는 아이디({{ member.loginId }})와 비밀번호로 로그인하는 회원이에요.
          </template>
          <template v-else>이메일과 비밀번호로 로그인하는 회원이에요.</template>
        </p>
      </div>
      <PasswordCard />
    </template>

    <MembershipCard />

    <div class="card row-card">
      <div>
        <h2 class="section-title">로그아웃</h2>
        <p class="meta">이 기기에서 로그아웃해요.</p>
      </div>
      <button type="button" class="btn btn-secondary" @click="logout">로그아웃</button>
    </div>

    <WithdrawCard />
  </template>
</template>

<style scoped>
.section-title {
  font-size: 17px;
  margin-bottom: 8px;
}

.meta {
  margin: 0;
  font-size: 14px;
  color: var(--color-text-sub);
}

.row-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.row-card .section-title {
  margin-bottom: 4px;
}
</style>
