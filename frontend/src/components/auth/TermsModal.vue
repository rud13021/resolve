<script setup>
import { computed } from 'vue'
import AppModal from '@/components/common/AppModal.vue'

/**
 * 이용약관 · 개인정보 수집 및 이용 안내 모달.
 * TODO: 아래 본문은 화면 확인용 임시 문구다. 서비스 공개 전에 실제 약관으로 교체해야 한다.
 */
const props = defineProps({
  /** 'terms' | 'privacy' */
  type: { type: String, default: 'terms' },
})
const open = defineModel('open', { type: Boolean, default: false })

const DOCUMENTS = {
  terms: {
    title: '이용약관',
    sections: [
      {
        heading: '제1조 (목적)',
        body: '이 약관은 Re:Solve(이하 "서비스")가 제공하는 수학 학습 서비스의 이용 조건과 절차를 정합니다.',
      },
      {
        heading: '제2조 (회원 가입과 계정)',
        body: '회원은 정확한 정보를 입력해 가입해야 하며, 계정과 비밀번호를 스스로 관리할 책임이 있습니다.',
      },
      {
        heading: '제3조 (게시물)',
        body: '회원이 커뮤니티에 올린 글과 댓글의 책임은 작성자에게 있습니다. 다른 사람의 권리를 침해하거나 관련 법령에 어긋나는 게시물은 사전 안내 없이 삭제될 수 있습니다.',
      },
      {
        heading: '제4조 (탈퇴)',
        body: '회원은 언제든지 마이페이지에서 탈퇴할 수 있습니다. 탈퇴한 뒤에도 작성한 글과 댓글은 "탈퇴한 회원"으로 표시되어 남습니다.',
      },
    ],
  },
  privacy: {
    title: '개인정보 수집 및 이용 안내',
    sections: [
      {
        heading: '수집하는 항목',
        body: '이메일, 비밀번호(암호화하여 저장), 이름, 닉네임, 학교급, 학년, 학습 목표, 하루 목표 문항 수',
      },
      {
        heading: '수집 · 이용 목적',
        body: '회원 식별과 로그인, 학습 기록 관리, 수준에 맞는 문제 추천, 커뮤니티 이용',
      },
      {
        heading: '보유 기간',
        body: '회원 탈퇴 시까지 보관합니다. 탈퇴한 계정은 비활성화되며, 같은 이메일로 다시 가입할 수 없습니다.',
      },
      {
        heading: '동의를 거부할 권리',
        body: '동의를 거부할 수 있습니다. 다만 필수 항목이므로 동의하지 않으면 회원가입을 할 수 없습니다.',
      },
    ],
  },
}

const doc = computed(() => DOCUMENTS[props.type] ?? DOCUMENTS.terms)
</script>

<template>
  <AppModal v-model:open="open" :title="doc.title">
    <p class="notice">
      ※ 아래 내용은 화면 확인용 임시 문구입니다. 실제 약관으로 교체될 예정입니다.
    </p>
    <section v-for="section in doc.sections" :key="section.heading" class="section">
      <h3>{{ section.heading }}</h3>
      <p>{{ section.body }}</p>
    </section>
    <template #footer>
      <button type="button" class="btn btn-primary" @click="open = false">확인</button>
    </template>
  </AppModal>
</template>

<style scoped>
.notice {
  margin: 0 0 16px;
  padding: 10px 12px;
  border-radius: var(--radius);
  background: var(--color-bg);
  font-size: 13px;
  color: var(--color-text-sub);
}

.section h3 {
  margin: 0 0 4px;
  font-size: 15px;
}

.section p {
  margin: 0 0 16px;
  font-size: 14px;
}
</style>
