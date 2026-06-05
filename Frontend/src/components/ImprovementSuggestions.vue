<script setup>
import { ref, computed } from 'vue'
import {
  NCard,
  NIcon,
  NTag,
  NSpace,
  NButton,
  NEmpty,
  NCollapse,
  NCollapseItem,
  NDescriptions,
  NDescriptionsItem,
  NCheckbox,
  NTooltip,
  useMessage
} from 'naive-ui'
import {
  BulbOutline,
  CopyOutline,
  CheckmarkCircleOutline,
  CloseCircleOutline,
  LocationOutline,
  StarOutline,
  Star
} from '@vicons/ionicons5'
import MarkdownRenderer from './MarkdownRenderer.vue'

const props = defineProps({
  data: {
    type: Array,
    default: () => []
  }
})

const message = useMessage()

// 已解决的建议
const resolvedSuggestions = ref(new Set())

// 已忽略的建议
const ignoredSuggestions = ref(new Set())

// 按文件分组
const suggestionsByFile = computed(() => {
  const grouped = {}

  props.data.forEach((suggestion, index) => {
    const file = suggestion.file || '通用建议'
    if (!grouped[file]) {
      grouped[file] = []
    }
    grouped[file].push({ ...suggestion, index })
  })

  return grouped
})

// 按优先级排序
const sortedSuggestions = computed(() => {
  const priorityOrder = { high: 0, medium: 1, low: 2 }
  return props.data
    .map((suggestion, index) => ({ ...suggestion, index }))
    .sort((a, b) => {
      const aPriority = priorityOrder[a.priority?.toLowerCase()] ?? 2
      const bPriority = priorityOrder[b.priority?.toLowerCase()] ?? 2
      return aPriority - bPriority
    })
})

// 获取优先级颜色
const getPriorityColor = (priority) => {
  switch (priority?.toLowerCase()) {
    case 'high':
      return 'error'
    case 'medium':
      return 'warning'
    case 'low':
      return 'info'
    default:
      return 'info'
  }
}

// 获取优先级文本
const getPriorityText = (priority) => {
  switch (priority?.toLowerCase()) {
    case 'high':
      return '高优先级'
    case 'medium':
      return '中优先级'
    case 'low':
      return '低优先级'
    default:
      return '普通'
  }
}

// 获取分类标签颜色
const getCategoryColor = (category) => {
  switch (category?.toLowerCase()) {
    case 'performance':
      return 'warning'
    case 'security':
      return 'error'
    case 'readability':
      return 'info'
    case 'maintainability':
      return 'success'
    default:
      return 'default'
  }
}

// 获取分类文本
const getCategoryText = (category) => {
  switch (category?.toLowerCase()) {
    case 'performance':
      return '性能'
    case 'security':
      return '安全'
    case 'readability':
      return '可读性'
    case 'maintainability':
      return '可维护性'
    default:
      return category || '其他'
  }
}

// 复制建议
const copySuggestion = (suggestion) => {
  const text = `## ${suggestion.title || '建议'}\n\n${suggestion.description}\n\n${suggestion.suggestion ? `**建议：** ${suggestion.suggestion}` : ''}`
  navigator.clipboard.writeText(text).then(() => {
    message.success('已复制到剪贴板')
  }).catch(() => {
    message.error('复制失败')
  })
}

// 复制全部建议
const copyAllSuggestions = () => {
  if (props.data.length === 0) {
    message.warning('暂无建议内容可复制')
    return
  }

  const priorityMap = { high: '高优先级', medium: '中优先级', low: '低优先级' }
  const categoryMap = { performance: '性能', security: '安全', readability: '可读性', maintainability: '可维护性' }
  const lines = ['# 改进建议报告\n']

  props.data.forEach((suggestion, index) => {
    const priority = priorityMap[suggestion.priority?.toLowerCase()] || '普通'
    const category = categoryMap[suggestion.category?.toLowerCase()] || suggestion.category || '其他'
    lines.push(`## ${index + 1}. ${suggestion.title || '未命名建议'} [${priority}] [${category}]`)
    if (suggestion.file) lines.push(`**文件：** ${suggestion.file}`)
    if (suggestion.location) lines.push(`**位置：** ${suggestion.location}`)
    lines.push(`\n${suggestion.description || ''}`)
    if (suggestion.suggestion) lines.push(`\n**改进建议：** ${suggestion.suggestion}`)
    lines.push('')
  })

  navigator.clipboard.writeText(lines.join('\n')).then(() => {
    message.success('已复制全部建议内容')
  }).catch(() => {
    message.error('复制失败')
  })
}

// 标记为已解决
const markResolved = (index) => {
  if (resolvedSuggestions.value.has(index)) {
    resolvedSuggestions.value.delete(index)
  } else {
    resolvedSuggestions.value.add(index)
    ignoredSuggestions.value.delete(index)
  }
}

// 标记为忽略
const markIgnored = (index) => {
  if (ignoredSuggestions.value.has(index)) {
    ignoredSuggestions.value.delete(index)
  } else {
    ignoredSuggestions.value.add(index)
    resolvedSuggestions.value.delete(index)
  }
}

// 获取状态
const getSuggestionStatus = (index) => {
  if (resolvedSuggestions.value.has(index)) return 'resolved'
  if (ignoredSuggestions.value.has(index)) return 'ignored'
  return 'pending'
}
</script>

<template>
  <div class="improvement-suggestions">
    <!-- 统计信息 -->
    <NCard title="建议统计" class="stats-card">
      <template #header-extra>
        <NTooltip trigger="hover">
          <template #trigger>
            <NButton size="small" quaternary @click="copyAllSuggestions">
              <template #icon>
                <NIcon><CopyOutline /></NIcon>
              </template>
            </NButton>
          </template>
          复制全部建议
        </NTooltip>
      </template>
      <div class="suggestion-stats">
        <div class="stat-item">
          <NIcon><BulbOutline /></NIcon>
          <span class="stat-count">{{ data.length }}</span>
          <span class="stat-label">总建议数</span>
        </div>
        <div class="stat-item resolved">
          <NIcon><CheckmarkCircleOutline /></NIcon>
          <span class="stat-count">{{ resolvedSuggestions.size }}</span>
          <span class="stat-label">已解决</span>
        </div>
        <div class="stat-item ignored">
          <NIcon><CloseCircleOutline /></NIcon>
          <span class="stat-count">{{ ignoredSuggestions.size }}</span>
          <span class="stat-label">已忽略</span>
        </div>
      </div>
    </NCard>

    <!-- 按文件分组展示 -->
    <NCard
      v-for="(suggestions, file) in suggestionsByFile"
      :key="file"
      :title="file"
      class="file-card"
    >
      <template #header-extra>
        <NTag size="small">{{ suggestions.length }} 条建议</NTag>
      </template>

      <NCollapse>
        <NCollapseItem
          v-for="suggestion in suggestions"
          :key="suggestion.index"
          :title="suggestion.title || '未命名建议'"
          :name="suggestion.index.toString()"
          :class="{
            'resolved-item': getSuggestionStatus(suggestion.index) === 'resolved',
            'ignored-item': getSuggestionStatus(suggestion.index) === 'ignored'
          }"
        >
          <div class="suggestion-content">
            <!-- 标签 -->
            <div class="suggestion-tags">
              <NTag
                :type="getPriorityColor(suggestion.priority)"
                size="small"
              >
                {{ getPriorityText(suggestion.priority) }}
              </NTag>
              <NTag
                :type="getCategoryColor(suggestion.category)"
                size="small"
              >
                {{ getCategoryText(suggestion.category) }}
              </NTag>
              <NTag
                v-if="getSuggestionStatus(suggestion.index) === 'resolved'"
                type="success"
                size="small"
              >
                已解决
              </NTag>
              <NTag
                v-if="getSuggestionStatus(suggestion.index) === 'ignored'"
                type="default"
                size="small"
              >
                已忽略
              </NTag>
            </div>

            <!-- 位置信息 -->
            <div class="suggestion-location" v-if="suggestion.location">
              <NIcon><LocationOutline /></NIcon>
              <span>{{ suggestion.location }}</span>
            </div>

            <!-- 描述 -->
            <div class="suggestion-description">
              <MarkdownRenderer :content="suggestion.description" />
            </div>

            <!-- 建议内容 -->
            <div class="suggestion-action" v-if="suggestion.suggestion">
              <h4>改进建议</h4>
              <MarkdownRenderer :content="suggestion.suggestion" />
            </div>

            <!-- 操作按钮 -->
            <div class="suggestion-actions">
              <NSpace>
                <NTooltip trigger="hover">
                  <template #trigger>
                    <NButton
                      size="small"
                      quaternary
                      :type="getSuggestionStatus(suggestion.index) === 'resolved' ? 'success' : 'default'"
                      @click="markResolved(suggestion.index)"
                    >
                      <template #icon>
                        <NIcon><CheckmarkCircleOutline /></NIcon>
                      </template>
                    </NButton>
                  </template>
                  {{ getSuggestionStatus(suggestion.index) === 'resolved' ? '取消已解决' : '标记为已解决' }}
                </NTooltip>

                <NTooltip trigger="hover">
                  <template #trigger>
                    <NButton
                      size="small"
                      quaternary
                      :type="getSuggestionStatus(suggestion.index) === 'ignored' ? 'warning' : 'default'"
                      @click="markIgnored(suggestion.index)"
                    >
                      <template #icon>
                        <NIcon><CloseCircleOutline /></NIcon>
                      </template>
                    </NButton>
                  </template>
                  {{ getSuggestionStatus(suggestion.index) === 'ignored' ? '取消忽略' : '忽略此建议' }}
                </NTooltip>

                <NTooltip trigger="hover">
                  <template #trigger>
                    <NButton
                      size="small"
                      quaternary
                      @click="copySuggestion(suggestion)"
                    >
                      <template #icon>
                        <NIcon><CopyOutline /></NIcon>
                      </template>
                    </NButton>
                  </template>
                  复制建议
                </NTooltip>
              </NSpace>
            </div>
          </div>
        </NCollapseItem>
      </NCollapse>
    </NCard>

    <!-- 空状态 -->
    <NEmpty v-if="data.length === 0" description="暂无改进建议" class="empty-state">
      <template #icon>
        <NIcon size="48" color="#d29922">
          <BulbOutline />
        </NIcon>
      </template>
    </NEmpty>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.improvement-suggestions {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
  padding: $spacing-lg;
  overflow-y: auto;
  height: calc(100vh - 200px);
}

.stats-card {
  background: $bg-tertiary;
  border: 1px solid $border-primary;
}

.suggestion-stats {
  display: flex;
  gap: $spacing-xl;
  flex-wrap: wrap;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-md $spacing-lg;
  background: $bg-overlay;
  border-radius: $radius-md;
  border: 1px solid $border-primary;

  &.resolved {
    border-color: rgba($color-success, 0.3);
    background: rgba($color-success, 0.1);
  }

  &.ignored {
    border-color: rgba($text-tertiary, 0.3);
    background: rgba($text-tertiary, 0.1);
  }
}

.stat-count {
  font-size: 20px;
  font-weight: 700;
  color: $text-primary;
  font-family: $font-code;
}

.stat-label {
  font-size: 12px;
  color: $text-secondary;
}

.file-card {
  background: $bg-tertiary;
  border: 1px solid $border-primary;
}

.suggestion-content {
  display: flex;
  flex-direction: column;
  gap: $spacing-md;
}

.suggestion-tags {
  display: flex;
  gap: $spacing-sm;
  flex-wrap: wrap;
}

.suggestion-location {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  font-size: 12px;
  color: $text-secondary;
  font-family: $font-code;
}

.suggestion-description {
  margin-top: $spacing-sm;
}

.suggestion-action {
  background: $bg-overlay;
  padding: $spacing-lg;
  border-radius: $radius-md;
  border-left: 3px solid $color-primary;

  h4 {
    font-size: 13px;
    font-weight: 600;
    color: $color-primary;
    margin: 0 0 $spacing-sm 0;
  }
}

.suggestion-actions {
  margin-top: $spacing-md;
  padding-top: $spacing-md;
  border-top: 1px solid $border-primary;
}

.resolved-item {
  opacity: 0.7;
}

.ignored-item {
  opacity: 0.5;
}

.empty-state {
  margin-top: $spacing-2xl;
}
</style>
