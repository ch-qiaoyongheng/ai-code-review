<script setup>
import { computed } from 'vue'
import {
  NCard,
  NIcon,
  NTag,
  NSpace,
  NStatistic,
  NGrid,
  NGi,
  NDivider,
  NList,
  NListItem,
  NThing
} from 'naive-ui'
import {
  GitPullRequestOutline,
  PersonOutline,
  TimeOutline,
  DocumentOutline,
  AddOutline,
  RemoveOutline,
  FolderOutline
} from '@vicons/ionicons5'
import MarkdownRenderer from './MarkdownRenderer.vue'

const props = defineProps({
  data: {
    type: Object,
    default: () => ({})
  }
})

// 计算属性：PR 基本信息
const prInfo = computed(() => props.data?.prInfo || {})

// 计算属性：变更摘要
const summary = computed(() => props.data?.summary || '')

// 计算属性：文件变更列表
const fileChanges = computed(() => props.data?.fileChanges || [])

// 计算属性：统计信息
const stats = computed(() => ({
  filesChanged: prInfo.value.filesChanged || 0,
  additions: prInfo.value.additions || 0,
  deletions: prInfo.value.deletions || 0
}))

// 格式化时间
const formatTime = (time) => {
  if (!time) return '未知'
  const date = new Date(time)
  return date.toLocaleString('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit'
  })
}
</script>

<template>
  <div class="change-summary">
    <!-- PR 基本信息卡片 -->
    <NCard title="PR 基本信息" class="info-card">
      <div class="pr-header">
        <div class="pr-title-section">
          <h2 class="pr-title">{{ prInfo.title || '未命名 PR' }}</h2>
          <NTag type="info" size="small">
            #{{ prInfo.number || '---' }}
          </NTag>
        </div>
        <div class="pr-meta">
          <NSpace>
            <span class="meta-item">
              <NIcon><PersonOutline /></NIcon>
              <span>{{ prInfo.author || '未知' }}</span>
            </span>
            <span class="meta-item">
              <NIcon><TimeOutline /></NIcon>
              <span>{{ formatTime(prInfo.createdAt) }}</span>
            </span>
          </NSpace>
        </div>
      </div>

      <NDivider />

      <!-- 统计信息 -->
      <NGrid :cols="3" :x-gap="16" :y-gap="16" responsive="screen">
        <NGi>
          <NStatistic label="修改文件数" :value="stats.filesChanged">
            <template #prefix>
              <NIcon><DocumentOutline /></NIcon>
            </template>
          </NStatistic>
        </NGi>
        <NGi>
          <NStatistic label="新增行数" :value="stats.additions">
            <template #prefix>
              <NIcon color="#2ea043"><AddOutline /></NIcon>
            </template>
          </NStatistic>
        </NGi>
        <NGi>
          <NStatistic label="删除行数" :value="stats.deletions">
            <template #prefix>
              <NIcon color="#f85149"><RemoveOutline /></NIcon>
            </template>
          </NStatistic>
        </NGi>
      </NGrid>
    </NCard>

    <!-- AI 生成的变更摘要 -->
    <NCard title="AI 变更摘要" class="summary-card">
      <MarkdownRenderer :content="summary" />
    </NCard>

    <!-- 文件变更详情 -->
    <NCard title="文件变更详情" class="files-card" v-if="fileChanges.length > 0">
      <NList hoverable clickable>
        <NListItem v-for="(file, index) in fileChanges" :key="index">
          <NThing>
            <template #avatar>
              <NIcon :color="file.status === 'added' ? '#2ea043' : file.status === 'removed' ? '#f85149' : '#d29922'">
                <FolderOutline />
              </NIcon>
            </template>
            <template #header>
              <span class="file-path">{{ file.path }}</span>
            </template>
            <template #header-extra>
              <NTag
                :type="file.status === 'added' ? 'success' : file.status === 'removed' ? 'error' : 'warning'"
                size="small"
              >
                {{ file.status === 'added' ? '新增' : file.status === 'removed' ? '删除' : '修改' }}
              </NTag>
            </template>
            <template #description>
              <div class="file-stats">
                <span class="additions" v-if="file.additions">+{{ file.additions }}</span>
                <span class="deletions" v-if="file.deletions">-{{ file.deletions }}</span>
              </div>
            </template>
          </NThing>
        </NListItem>
      </NList>
    </NCard>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.change-summary {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
  padding: $spacing-lg;
  overflow-y: auto;
  height: calc(100vh - 200px);
}

.info-card,
.summary-card,
.files-card {
  background: $bg-tertiary;
  border: 1px solid $border-primary;
}

.pr-header {
  display: flex;
  flex-direction: column;
  gap: $spacing-md;
}

.pr-title-section {
  display: flex;
  align-items: center;
  gap: $spacing-md;
}

.pr-title {
  font-size: 18px;
  font-weight: 600;
  color: $text-primary;
  margin: 0;
}

.pr-meta {
  display: flex;
  align-items: center;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  font-size: 13px;
  color: $text-secondary;
}

.file-path {
  font-family: $font-code;
  font-size: 13px;
  color: $text-primary;
}

.file-stats {
  display: flex;
  gap: $spacing-md;
  font-family: $font-code;
  font-size: 12px;
}

.additions {
  color: $color-success;
}

.deletions {
  color: $color-error;
}
</style>
