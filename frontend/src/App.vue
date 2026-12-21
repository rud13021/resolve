<script setup>
import { computed, defineAsyncComponent } from 'vue'
import { RouterView, useRoute } from 'vue-router'
import AppHeader from '@/components/layout/AppHeader.vue'
import AppFooter from '@/components/layout/AppFooter.vue'
import KakaoChatButton from '@/components/common/KakaoChatButton.vue'
import AppToast from '@/components/common/AppToast.vue'
import SiteNoticeBanner from '@/components/layout/SiteNoticeBanner.vue'

// 관리자 레이아웃은 관리자 화면에서만 받아 온다. (일반 사용자 번들에 섞이지 않게)
const AdminLayout = defineAsyncComponent(() => import('@/components/admin/AdminLayout.vue'))

const route = useRoute()
const isAdminLayout = computed(() => route.meta.layout === 'admin')
</script>

<template>
  <AdminLayout v-if="isAdminLayout">
    <RouterView />
  </AdminLayout>
  <template v-else>
    <div class="app-shell">
      <SiteNoticeBanner />
      <AppHeader />
      <main class="app-main">
        <RouterView />
      </main>
      <AppFooter />
    </div>
    <KakaoChatButton />
  </template>
  <AppToast />
</template>

<style scoped>
.app-shell {
  display: flex;
  flex-direction: column;
  min-height: 100vh;
}

.app-main {
  flex: 1;
  width: 100%;
  max-width: var(--content-width);
  margin: 0 auto;
  padding: 32px 20px 48px;
}
</style>
