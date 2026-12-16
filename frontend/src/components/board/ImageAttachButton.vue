<script setup>
import { ref } from 'vue'

/**
 * 글쓰기 · 댓글의 사진 넣기 버튼과 업로드 상태. 상태 · 동작은 useImageUpload 가 맡고, 이 컴포넌트는 보여 주기만 한다.
 *   <ImageAttachButton :uploader="images" />
 * 모바일(터치)에는 카메라로 바로 찍는 버튼도 보인다.
 */
defineProps({
  uploader: { type: Object, required: true },
  compact: { type: Boolean, default: false },
})

const albumInput = ref(null)
const cameraInput = ref(null)

function pick(input, uploader, event) {
  uploader.addFiles(event.target.files)
  // 같은 파일을 다시 고를 수 있게 비운다.
  input.value = ''
}
</script>

<template>
  <div class="image-attach" :class="{ compact }">
    <div class="attach-row">
      <button
        type="button"
        class="attach-btn"
        :disabled="uploader.full"
        @click="albumInput.click()"
      >
        <span aria-hidden="true">🖼</span> 사진
      </button>
      <button
        type="button"
        class="attach-btn camera"
        :disabled="uploader.full"
        @click="cameraInput.click()"
      >
        <span aria-hidden="true">📷</span> 촬영
      </button>
      <span class="count" :class="{ full: uploader.full }">
        사진 {{ uploader.count }}/{{ uploader.max }}
      </span>
      <span v-if="!compact" class="tip">붙여넣기 · 끌어 놓기도 돼요</span>
      <input
        ref="albumInput"
        type="file"
        accept="image/jpeg,image/png,image/webp"
        multiple
        class="sr-only"
        tabindex="-1"
        aria-hidden="true"
        @change="pick(albumInput, uploader, $event)"
      />
      <input
        ref="cameraInput"
        type="file"
        accept="image/*"
        capture="environment"
        class="sr-only"
        tabindex="-1"
        aria-hidden="true"
        @change="pick(cameraInput, uploader, $event)"
      />
    </div>

    <ul v-if="uploader.uploads.length" class="uploads">
      <li v-for="item in uploader.uploads" :key="item.id" class="upload" :class="item.status">
        <span class="upload-name">{{ item.name }}</span>
        <template v-if="item.status === 'uploading'">
          <span class="upload-state" role="status">올리는 중… {{ item.progress }}%</span>
          <span class="bar" aria-hidden="true"
            ><span :style="{ width: `${item.progress}%` }"
          /></span>
        </template>
        <template v-else>
          <span class="upload-state error" role="alert">{{ item.error }}</span>
          <button v-if="item.retryable" type="button" class="link" @click="uploader.retry(item)">
            다시 시도
          </button>
          <button type="button" class="link" @click="uploader.remove(item)">빼기</button>
        </template>
      </li>
    </ul>
    <p v-if="uploader.message" class="attach-message" role="status">{{ uploader.message }}</p>
  </div>
</template>

<style scoped>
.image-attach {
  display: flex;
  flex-direction: column;
  gap: 6px;
  min-width: 0;
}

.attach-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px 8px;
}

.attach-btn {
  display: inline-flex;
  align-items: center;
  gap: 4px;
  min-width: 40px;
  min-height: 40px;
  padding: 0 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface);
  color: var(--color-text);
  font: inherit;
  font-size: 14px;
  font-weight: 600;
  cursor: pointer;
}

.attach-btn:hover:not(:disabled) {
  border-color: var(--color-primary-border);
  background: var(--color-primary-soft);
}

.attach-btn:disabled {
  opacity: 0.5;
  cursor: not-allowed;
}

/* 카메라 버튼은 터치 기기에서만 (데스크톱에서는 사진 버튼과 같은 파일 선택 창이 열린다) */
.attach-btn.camera {
  display: none;
}

@media (pointer: coarse) {
  .attach-btn.camera {
    display: inline-flex;
  }
}

.count {
  font-size: 13px;
  color: var(--color-text-sub);
}

.count.full {
  color: var(--color-warn);
  font-weight: 600;
}

.tip {
  font-size: 12.5px;
  color: var(--color-text-muted);
}

.uploads {
  display: flex;
  flex-direction: column;
  gap: 4px;
  margin: 0;
  padding: 0;
  list-style: none;
}

.upload {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 4px 10px;
  padding: 6px 10px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius-sm);
  background: var(--color-surface-subtle);
  font-size: 13px;
}

.upload.failed {
  border-color: var(--color-danger);
  background: var(--color-danger-bg);
}

.upload-name {
  max-width: 100%;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-weight: 600;
}

.upload-state {
  color: var(--color-text-sub);
}

.upload-state.error {
  color: var(--color-danger);
  overflow-wrap: anywhere;
}

.bar {
  flex: 1 1 80px;
  height: 4px;
  border-radius: 999px;
  background: var(--color-border);
  overflow: hidden;
}

.bar > span {
  display: block;
  height: 100%;
  background: var(--color-primary);
  transition: width 0.2s ease;
}

.link {
  padding: 0;
  border: none;
  background: none;
  color: var(--color-primary);
  font: inherit;
  font-weight: 600;
  cursor: pointer;
}

.attach-message {
  margin: 0;
  font-size: 13px;
  color: var(--color-warn);
}

.compact .attach-btn {
  padding: 0 10px;
  font-size: 13px;
}

.sr-only {
  position: absolute;
  width: 1px;
  height: 1px;
  overflow: hidden;
  clip: rect(0 0 0 0);
  white-space: nowrap;
}
</style>
