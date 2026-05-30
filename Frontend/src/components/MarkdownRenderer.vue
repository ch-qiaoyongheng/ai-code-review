<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { marked } from 'marked'
import hljs from 'highlight.js'
import { NIcon, NButton, NTooltip, useMessage } from 'naive-ui'
import { CopyOutline, CheckmarkOutline } from '@vicons/ionicons5'

const props = defineProps({
  content: {
    type: String,
    default: ''
  }
})

const message = useMessage()
const copiedBlocks = ref(new Set())

// 配置 marked
marked.setOptions({
  highlight: function (code, lang) {
    if (lang && hljs.getLanguage(lang)) {
      try {
        return hljs.highlight(code, { language: lang }).value
      } catch (e) {
        console.error('Highlight error:', e)
      }
    }
    return hljs.highlightAuto(code).value
  },
  breaks: true,
  gfm: true
})

// 渲染 Markdown
const renderedContent = computed(() => {
  if (!props.content) return ''
  try {
    return marked(props.content)
  } catch (e) {
    console.error('Markdown render error:', e)
    return props.content
  }
})

// 复制代码块
const copyCode = (code, index) => {
  navigator.clipboard.writeText(code).then(() => {
    copiedBlocks.value.add(index)
    message.success('已复制到剪贴板')
    setTimeout(() => {
      copiedBlocks.value.delete(index)
    }, 2000)
  }).catch(() => {
    message.error('复制失败')
  })
}

// 处理代码块，添加复制按钮
const processedContent = computed(() => {
  if (!renderedContent.value) return ''
  let index = 0
  return renderedContent.value.replace(
    /<pre><code class="language-(\w+)">([\s\S]*?)<\/code><\/pre>/g,
    (match, lang, code) => {
      const decodedCode = code
        .replace(/&amp;/g, '&')
        .replace(/&lt;/g, '<')
        .replace(/&gt;/g, '>')
        .replace(/&quot;/g, '"')
        .replace(/&#39;/g, "'")
      const blockIndex = index++
      const isCopied = copiedBlocks.value.has(blockIndex)
      return `
        <div class="code-block">
          <div class="code-header">
            <span class="code-lang">${lang || 'code'}</span>
            <button class="copy-btn ${isCopied ? 'copied' : ''}" onclick="window.__copyCode(${blockIndex})" data-code="${encodeURIComponent(decodedCode)}" data-index="${blockIndex}">
              ${isCopied ? '已复制' : '复制'}
            </button>
          </div>
          <pre><code class="language-${lang}">${code}</code></pre>
        </div>
      `
    }
  )
})

// 挂载复制函数到 window
onMounted(() => {
  window.__copyCode = (index) => {
    const btn = document.querySelector(`[data-index="${index}"]`)
    if (btn) {
      const code = decodeURIComponent(btn.dataset.code)
      copyCode(code, index)
    }
  }
})
</script>

<template>
  <div class="markdown-body" v-html="processedContent" />
</template>

<style lang="scss">
@use '../styles/variables' as *;

.markdown-body {
  font-family: $font-sans;
  font-size: 14px;
  line-height: 1.6;
  color: $text-primary;

  h1, h2, h3, h4, h5, h6 {
    margin-top: 24px;
    margin-bottom: 16px;
    font-weight: 600;
    line-height: 1.25;
    color: $text-primary;
  }

  h1 {
    font-size: 2em;
    padding-bottom: 0.3em;
    border-bottom: 1px solid $border-primary;
  }

  h2 {
    font-size: 1.5em;
    padding-bottom: 0.3em;
    border-bottom: 1px solid $border-primary;
  }

  h3 {
    font-size: 1.25em;
  }

  h4 {
    font-size: 1em;
  }

  p {
    margin-top: 0;
    margin-bottom: 16px;
  }

  a {
    color: $text-link;
    text-decoration: none;

    &:hover {
      text-decoration: underline;
    }
  }

  strong {
    font-weight: 600;
  }

  em {
    font-style: italic;
  }

  blockquote {
    margin: 0;
    padding: 0 1em;
    color: $text-secondary;
    border-left: 0.25em solid $border-primary;
  }

  ul, ol {
    margin-top: 0;
    margin-bottom: 16px;
    padding-left: 2em;
  }

  li {
    margin-top: 0.25em;
  }

  li + li {
    margin-top: 0.25em;
  }

  code {
    padding: 0.2em 0.4em;
    margin: 0;
    font-size: 85%;
    background: rgba($border-primary, 0.4);
    border-radius: 6px;
    font-family: $font-code;
  }

  pre {
    margin-top: 0;
    margin-bottom: 16px;
    padding: 16px;
    overflow: auto;
    font-size: 85%;
    line-height: 1.45;
    background: $bg-secondary;
    border-radius: 6px;
    border: 1px solid $border-primary;

    code {
      padding: 0;
      margin: 0;
      background: transparent;
      border-radius: 0;
      font-size: 100%;
    }
  }

  table {
    width: 100%;
    border-collapse: collapse;
    margin-top: 0;
    margin-bottom: 16px;

    th, td {
      padding: 6px 13px;
      border: 1px solid $border-primary;
    }

    th {
      font-weight: 600;
      background: $bg-overlay;
    }

    tr {
      background: $bg-primary;
      border-top: 1px solid $border-primary;

      &:nth-child(2n) {
        background: $bg-secondary;
      }
    }
  }

  img {
    max-width: 100%;
    box-sizing: border-box;
    border-style: none;
    border-radius: 6px;
  }

  hr {
    height: 0.25em;
    padding: 0;
    margin: 24px 0;
    background-color: $border-primary;
    border: 0;
    border-radius: 2px;
  }

  // 代码块样式
  .code-block {
    position: relative;
    margin-top: 0;
    margin-bottom: 16px;

    .code-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 8px 16px;
      background: $bg-overlay;
      border: 1px solid $border-primary;
      border-bottom: none;
      border-radius: 6px 6px 0 0;

      .code-lang {
        font-size: 12px;
        font-weight: 500;
        color: $text-secondary;
        text-transform: uppercase;
        font-family: $font-code;
      }

      .copy-btn {
        font-size: 12px;
        color: $text-secondary;
        background: transparent;
        border: 1px solid $border-primary;
        border-radius: 4px;
        padding: 4px 8px;
        cursor: pointer;
        transition: all $transition-fast;
        font-family: $font-sans;

        &:hover {
          color: $text-primary;
          background: $bg-overlay;
          border-color: $text-tertiary;
        }

        &.copied {
          color: $color-success;
          border-color: $color-success;
        }
      }
    }

    pre {
      margin-top: 0;
      margin-bottom: 0;
      border-top-left-radius: 0;
      border-top-right-radius: 0;
    }
  }
}
</style>
