const STORAGE_PREFIX = 'resolve:arcade:v1:'

function getKey(memberId) {
  return `${STORAGE_PREFIX}${memberId || 'guest'}`
}

export function defaultArcadeStats() {
  return {
    mathleWins: 0,
    mathleStreak: 0,
    mathleBestStreak: 0,
    mathleBestTries: null,
    graphClears: 0,
    graphBestStage: 0,
    geoClears: 0,
    geoBestStage: 0,
    statsClears: 0,
    statsBestStage: 0,
    sprintBestScore: 0,
    sprintBestCombo: 0,
    sprintPlays: 0,
    totalPlayed: 0,
    updatedAt: null,
  }
}

export function loadArcadeStats(memberId) {
  try {
    const raw = window.localStorage.getItem(getKey(memberId))
    if (!raw) return defaultArcadeStats()
    return { ...defaultArcadeStats(), ...JSON.parse(raw) }
  } catch {
    return defaultArcadeStats()
  }
}

export function updateArcadeStats(memberId, updater) {
  const current = loadArcadeStats(memberId)
  const next = {
    ...current,
    ...updater(current),
    updatedAt: new Date().toISOString(),
  }
  try {
    window.localStorage.setItem(getKey(memberId), JSON.stringify(next))
  } catch {
    // 저장 공간 제한 시 무시
  }
  return next
}
