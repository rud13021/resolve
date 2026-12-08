<script setup>
import { computed } from 'vue'
import MathContent from '@/components/common/MathContent.vue'

/**
 * AI 응답(Markdown + LaTeX)을 안전하게 HTML로 변환해 MathContent(mode="html")로 렌더링한다.
 * MathContent 가 '\n' 을 '<br>' 로 치환하므로 수식 내부 개행은 공백으로 정리한다.
 */
const props = defineProps({
    content: { type: String, default: '' },
})

function escapeHtml(str) {
    return str.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;')
}

function renderInline(text) {
    return text
        .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
        .replace(/`([^`]+)`/g, '<code>$1</code>')
}

function parseTable(lines) {
    const rows = lines.map((line) =>
        line
            .trim()
            .replace(/^\|/, '')
            .replace(/\|$/, '')
            .split('|')
            .map((cell) => renderInline(cell.trim())),
    )
    if (rows.length < 2) return ''
    const [header, ...rest] = rows
    const bodyRows = rest.filter((cols) => !cols.every((c) => /^:?-{2,}:?$/.test(c)))
    const thead = `<thead><tr>${header.map((c) => `<th>${c}</th>`).join('')}</tr></thead>`
    const tbody = `<tbody>${bodyRows.map((r) => `<tr>${r.map((c) => `<td>${c}</td>`).join('')}</tr>`).join('')}</tbody>`
    return `<table>${thead}${tbody}</table>`
}

const renderedHtml = computed(() => {
    const raw = (props.content ?? '').replace(/\r\n/g, '\n')
    if (!raw.trim()) return ''

    // 1) HTML 특수문자 이스케이프 후 수식 블록을 플레이스홀더로 보호
    //    수식 내부의 개행(\n)은 공백으로 치환해 MathContent가 <br>을 끼워 넣지 못하게 차단
    const escaped = escapeHtml(raw)
    const mathTokens = []
    const protectedText = escaped.replace(
        /(\$\$[\s\S]+?\$\$|\\\[[\s\S]+?\\\]|\\\([\s\S]+?\\\)|\$[^$\n]+?\$)/g,
        (match) => {
            const idx = mathTokens.length
            mathTokens.push(match.replace(/\n+/g, ' '))
            return `@@MATH_${idx}@@`
        },
    )

    // 2) 줄 단위 Markdown 블록 변환
    const lines = protectedText.split('\n')
    const blocks = []
    let i = 0

    while (i < lines.length) {
        const trimmed = lines[i].trim()

        if (!trimmed) {
            i += 1
            continue
        }

        // 제목 (# ~ ###)
        const headingMatch = trimmed.match(/^(#{1,3})\s+(.+)$/)
        if (headingMatch) {
            const level = headingMatch[1].length + 1
            blocks.push(`<h${level} class="md-heading">${renderInline(headingMatch[2])}</h${level}>`)
            i += 1
            continue
        }

        // 표 (| ... |)
        if (trimmed.startsWith('|') && trimmed.endsWith('|')) {
            const tableLines = []
            while (i < lines.length && lines[i].trim().startsWith('|') && lines[i].trim().endsWith('|')) {
                tableLines.push(lines[i])
                i += 1
            }
            blocks.push(parseTable(tableLines))
            continue
        }

        // 비순서 목록 (- 또는 *)
        if (/^[-*]\s+/.test(trimmed)) {
            const items = []
            while (i < lines.length && /^[-*]\s+/.test(lines[i].trim())) {
                items.push(`<li>${renderInline(lines[i].trim().replace(/^[-*]\s+/, ''))}</li>`)
                i += 1
            }
            blocks.push(`<ul class="md-list">${items.join('')}</ul>`)
            continue
        }

        // 순서 목록 (1. / 2. / 3. 시작 번호 유지)
        if (/^\d+\.\s+/.test(trimmed)) {
            const startMatch = trimmed.match(/^(\d+)\.\s+/)
            const startNum = startMatch ? Number(startMatch[1]) : 1
            const items = []
            while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
                items.push(`<li>${renderInline(lines[i].trim().replace(/^\d+\.\s+/, ''))}</li>`)
                i += 1
            }
            const startAttr = startNum !== 1 ? ` start="${startNum}"` : ''
            blocks.push(`<ol${startAttr} class="md-list">${items.join('')}</ol>`)
            continue
        }

        // 일반 문단
        const paraLines = []
        while (
            i < lines.length &&
            lines[i].trim() &&
            !/^#{1,3}\s+/.test(lines[i].trim()) &&
            !/^[-*]\s+/.test(lines[i].trim()) &&
            !/^\d+\.\s+/.test(lines[i].trim()) &&
            !(lines[i].trim().startsWith('|') && lines[i].trim().endsWith('|'))
        ) {
            paraLines.push(renderInline(lines[i].trim()))
            i += 1
        }
        blocks.push(`<p class="md-para">${paraLines.join('<br>')}</p>`)
    }

    // 3) 보호해 둔 수식 원복
    return blocks.join('').replace(/@@MATH_(\d+)@@/g, (_, idx) => mathTokens[Number(idx)])
})
</script>

<template>
    <MathContent :content="renderedHtml" mode="html" class="markdown-math" />
</template>

<style scoped>
.markdown-math :deep(.md-heading) {
    margin: 16px 0 8px;
    font-size: 16px;
    font-weight: 700;
    color: var(--color-text);
}

.markdown-math :deep(.md-heading:first-child) {
    margin-top: 0;
}

.markdown-math :deep(.md-para) {
    margin: 0 0 10px;
}

.markdown-math :deep(.md-list) {
    margin: 6px 0 12px;
    padding-left: 20px;
}

.markdown-math :deep(.md-list li) {
    margin-bottom: 4px;
}

.markdown-math :deep(code) {
    padding: 2px 6px;
    border-radius: 4px;
    background: var(--color-bg);
    font-size: 13px;
}
</style>