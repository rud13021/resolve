import { computed, reactive, ref, toValue } from 'vue'
import { countImages, uploadCommunityImage } from '@/api/communityImage'
import { insertTextAt, isInsideMath } from '@/composables/useMathInsert'
import { compressImage } from '@/utils/imageCompress'
import { getErrorMessage } from '@/utils/error'

export const IMAGE_INSERT_TOO_LONG = '글자 수 제한을 넘어서 이미지를 넣을 수 없어요.'
const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/heic', 'image/heif']
const DEFAULT_ALT = '사진'

let nextId = 1

/**
 * 글쓰기 · 댓글 textarea 의 이미지 넣기 (docs/design/community_image.md 7단계)
 * 버튼 · 붙여넣기 · 끌어 놓기로 받은 파일을 줄여서 올리고, 끝나면 커서 자리에 ![사진](url) 을 한 줄로 넣는다.
 *
 *   const images = useImageUpload(contentEl, { max: MAX_BOARD_IMAGES, content: () => form.content })
 *   <textarea @paste="images.onPaste" @dragover="images.onDragOver" @dragleave="images.onDragLeave" @drop="images.onDrop" />
 *   <ImageAttachButton :uploader="images" />
 *
 * @param target  textarea 요소 · 그 ref · 요소를 돌려주는 함수
 * @param options.max      넣을 수 있는 이미지 수
 * @param options.content  지금 본문을 돌려주는 함수 (개수 세기용, 토큰을 쓰면 펼친 긴 글)
 * @param options.toText   업로드한 url 을 입력칸에 넣을 글로 바꾸는 함수. 없으면 ![사진](url).
 *                         null 을 돌려주면 넣지 않고 글자 수 안내를 띄운다. (작성 칸의 ![사진 N] 토큰용)
 * @returns reactive 객체 (템플릿에서 바로 쓸 수 있다)
 */
export function useImageUpload(target, { max, content, toText }) {
  const uploads = ref([])
  const message = ref('')
  const dragging = ref(false)

  const used = computed(() => countImages(toValue(content)))
  const uploading = computed(
    () => uploads.value.filter((item) => item.status === 'uploading').length,
  )
  const count = computed(() => used.value + uploading.value)
  const full = computed(() => count.value >= max)
  const busy = computed(() => uploading.value > 0)

  const isImage = (file) =>
    ACCEPTED_TYPES.includes(file.type) || /\.(jpe?g|png|webp|heic|heif)$/i.test(file.name)

  /** 파일 목록을 받아 남은 장수만큼 올린다. */
  function addFiles(fileList) {
    message.value = ''
    const files = [...(fileList ?? [])]
    const images = files.filter(isImage)
    if (images.length === 0) {
      if (files.length > 0) message.value = 'JPG, PNG, WEBP 이미지만 넣을 수 있어요.'
      return
    }
    const room = max - count.value
    if (room <= 0) {
      message.value = `이미지는 ${max}장까지 넣을 수 있어요.`
      return
    }
    if (images.length > room)
      message.value = `이미지는 ${max}장까지 넣을 수 있어서 ${room}장만 올려요.`
    images.slice(0, room).forEach((file) => start(reactiveItem(file)))
  }

  function reactiveItem(file) {
    const element = toValue(target)
    const anchor = element ? (element.selectionEnd ?? element.value.length) : 0
    const item = reactive({
      id: nextId++,
      file,
      name: file.name || '이미지',
      progress: 0,
      status: 'uploading',
      error: '',
      retryable: false,
      anchor,
      prefix: element ? element.value.slice(0, anchor) : '',
    })
    uploads.value.push(item)
    return item
  }

  async function start(item) {
    item.status = 'uploading'
    item.progress = 0
    item.error = ''
    try {
      const file = await compressImage(item.file)
      const { data } = await uploadCommunityImage(file, (ratio) => {
        item.progress = Math.round(ratio * 100)
      })
      remove(item)
      insertMarkup(item, data.url)
    } catch (error) {
      const status = error?.response?.status
      item.status = 'failed'
      item.error = getErrorMessage(error, '이미지를 올리지 못했어요.')
      // 형식 · 크기 · 횟수 문제(4xx)는 다시 해도 같으므로 다시 시도는 네트워크 · 서버 오류에서만
      item.retryable = !status || status >= 500
    }
  }

  /** 업로드를 시작한 자리에 넣는다. 그 사이 앞쪽 글이 바뀌었으면 지금 커서 자리에 넣는다. 수식 안이면 그 줄 끝으로 옮긴다. */
  function insertMarkup(item, url) {
    const element = toValue(target)
    if (!element) return
    const value = element.value
    let position =
      value.slice(0, item.anchor) === item.prefix
        ? item.anchor
        : (element.selectionEnd ?? value.length)
    if (isInsideMath(value, position)) {
      const lineEnd = value.indexOf('\n', position)
      position = lineEnd === -1 ? value.length : lineEnd
    }
    const before = position > 0 && value[position - 1] !== '\n' ? '\n' : ''
    const after = position < value.length && value[position] !== '\n' ? '\n' : ''
    const text = toText ? toText(url) : `![${DEFAULT_ALT}](${url})`
    if (text === null || !insertTextAt(element, `${before}${text}${after}`, position)) {
      message.value = IMAGE_INSERT_TOO_LONG
    }
  }

  function remove(item) {
    uploads.value = uploads.value.filter((candidate) => candidate !== item)
  }

  function retry(item) {
    message.value = ''
    if (full.value) {
      message.value = `이미지는 ${max}장까지 넣을 수 있어요.`
      return
    }
    start(item)
  }

  const hasFiles = (event) => [...(event.dataTransfer?.types ?? [])].includes('Files')

  /** 붙여넣은 것 중 이미지 파일이 있으면 올린다. 글자만 붙여넣으면 그대로 둔다. */
  function onPaste(event) {
    const files = [...(event.clipboardData?.files ?? [])].filter(isImage)
    if (files.length === 0) return
    event.preventDefault()
    addFiles(files)
  }

  function onDragOver(event) {
    if (!hasFiles(event)) return
    event.preventDefault()
    dragging.value = true
  }

  function onDragLeave() {
    dragging.value = false
  }

  function onDrop(event) {
    dragging.value = false
    if (!hasFiles(event)) return
    event.preventDefault()
    addFiles(event.dataTransfer.files)
  }

  /** 새 댓글 등록 · 수정 취소처럼 본문을 비울 때 남은 상태를 지운다. */
  function reset() {
    uploads.value = uploads.value.filter((item) => item.status === 'uploading')
    message.value = ''
  }

  return reactive({
    max,
    uploads,
    message,
    dragging,
    count,
    full,
    busy,
    addFiles,
    retry,
    remove,
    reset,
    onPaste,
    onDragOver,
    onDragLeave,
    onDrop,
  })
}
