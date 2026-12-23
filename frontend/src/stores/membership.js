import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { getMembershipStatus } from '@/api/payment'

export const useMembershipStore = defineStore('membership', () => {
  const status = ref(null)
  const loaded = ref(false)
  const loading = ref(false)

  const upgradeModalOpen = ref(false)
  const upgradeReason = ref('')

  const isPro = computed(() => Boolean(status.value?.proActive))
  const canUseAi = computed(() => (status.value ? Boolean(status.value.canUseAi) : true))
  const dailyFreeLimit = computed(() => status.value?.dailyFreeLimit ?? 5)
  const dailyFreeUsed = computed(() => status.value?.dailyFreeUsed ?? 0)
  const dailyFreeRemaining = computed(() => status.value?.dailyFreeRemaining ?? 5)
  const aiCredits = computed(() => status.value?.aiCredits ?? 0)
  const totalAiRemaining = computed(() => dailyFreeRemaining.value + aiCredits.value)
  const remainingProDays = computed(() => status.value?.remainingProDays ?? 0)

  const quotaChipText = computed(() => {
    if (!status.value) return ''
    if (status.value.proActive) return `PRO 무제한 (D-${status.value.remainingProDays})`
    if (status.value.dailyFreeRemaining > 0) {
      const creditSuffix = status.value.aiCredits > 0 ? ` + 크레딧 ${status.value.aiCredits}` : ''
      return `오늘 무료 ${status.value.dailyFreeRemaining}/${status.value.dailyFreeLimit}회${creditSuffix}`
    }
    if (status.value.aiCredits > 0) return `보유 크레딧 ${status.value.aiCredits}회`
    return '오늘 무료 AI 소진 · 업그레이드'
  })

  async function fetchStatus() {
    loading.value = true
    try {
      const { data } = await getMembershipStatus()
      status.value = data
      loaded.value = true
      return data
    } catch {
      return null
    } finally {
      loading.value = false
    }
  }

  function setStatus(next) {
    status.value = next
    loaded.value = true
  }

  function reset() {
    status.value = null
    loaded.value = false
    upgradeModalOpen.value = false
    upgradeReason.value = ''
  }

  function openUpgradeModal(reason = '') {
    upgradeReason.value =
      reason ||
      `오늘의 무료 AI 사용 횟수(${dailyFreeLimit.value}회)와 보유 크레딧을 모두 사용했어요. 패스 또는 크레딧을 충전하고 이어서 학습해 보세요.`
    upgradeModalOpen.value = true
  }

  function closeUpgradeModal() {
    upgradeModalOpen.value = false
  }

  return {
    status,
    loaded,
    loading,
    upgradeModalOpen,
    upgradeReason,
    isPro,
    canUseAi,
    dailyFreeLimit,
    dailyFreeUsed,
    dailyFreeRemaining,
    aiCredits,
    totalAiRemaining,
    remainingProDays,
    quotaChipText,
    fetchStatus,
    setStatus,
    reset,
    openUpgradeModal,
    closeUpgradeModal,
  }
})
