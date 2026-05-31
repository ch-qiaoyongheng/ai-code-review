<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  NIcon,
  NTag,
  NScrollbar,
  NEmpty,
  NSpin,
  NTooltip,
  NButton
} from 'naive-ui'
import {
  GitPullRequestOutline,
  GitMergeOutline,
  TimeOutline,
  PersonOutline,
  RefreshOutline,
  ChevronForwardOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'

const reviewStore = useReviewStore()

const loading = ref(false)

// PR 状态颜色
const getStatusColor = (state) => {
  return state === 'open' ? 'success' : 'default'
}

// PR 状态文本
const getStatusText = (state) => {
  return state === 'open' ? 'Open' : 'Closed'
}

// 格式化时间
const formatTime = (dateStr) => {
  if (!dateStr) return ''
  const date = new Date(dateStr)
  const now = new Date()
  const diff = now - date
  const days = Math.floor(diff / (1000 * 60 * 60 * 24))

  if (days === 0) return '今天'
  if (days === 1) return '昨天'
  if (days < 7) return `${days} 天前`
  if (days < 30) return `${Math.floor(days / 7)} 周前`
  return `${date.getMonth() + 1}/${date.getDate()}`
}

// 选择 PR
const selectPR = async (pr) => {
  reviewStore.prNumber = pr.number
  reviewStore.saveConfig()

  // 检查是否有历史评审记录，如果有则自动加载
  await reviewStore.checkAndLoadHistory()
}

// 刷新 PR 列表
const refreshList = async () => {
  loading.value = true
  await reviewStore.loadPullRequests()
  loading.value = false
}

// 组件挂载时加载 PR 列表
onMounted(async () => {
  if (reviewStore.repoUrl) {
    loading.value = true
    await reviewStore.loadPullRequests()
    loading.value = false
  }
})
</script>

<template>
  <div class="pr-list">
    <!-- 头部 -->
    <div class="list-header">
      <span class="header-title">PR 记录</span>
      <NTooltip trigger="hover">
        <template #trigger>
          <NButton quaternary circle size="tiny" @click="refreshList" :loading="loading">
            <template #icon>
              <NIcon size="14"><RefreshOutline /></NIcon>
            </template>
          </NButton>
        </template>
        刷新列表
      </NTooltip>
    </div>

    <!-- 仓库信息 -->
    <div class="repo-info" v-if="reviewStore.repoUrl">
      <span class="repo-name">{{ reviewStore.repoUrl.split('/').slice(-2).join('/') }}</span>
    </div>

    <!-- PR 列表 -->
    <div class="list-content">
      <NScrollbar v-if="reviewStore.pullRequests.length > 0">
        <div class="pr-items">
          <div
            v-for="pr in reviewStore.pullRequests"
            :key="pr.number"
            class="pr-item"
            :class="{ active: reviewStore.prNumber === pr.number }"
            @click="selectPR(pr)"
          >
            <div class="pr-icon">
              <NIcon :color="pr.state === 'open' ? '#2ea043' : '#8b949e'" size="16">
                <GitPullRequestOutline v-if="pr.state === 'open'" />
                <GitMergeOutline v-else />
              </NIcon>
            </div>
            <div class="pr-content">
              <div class="pr-title">{{ pr.title }}</div>
              <div class="pr-meta">
                <span class="pr-number">#{{ pr.number }}</span>
                <span class="pr-author">
                  <NIcon size="10"><PersonOutline /></NIcon>
                  {{ pr.user?.login || 'unknown' }}
                </span>
                <span class="pr-time">
                  <NIcon size="10"><TimeOutline /></NIcon>
                  {{ formatTime(pr.createdAt) }}
                </span>
              </div>
            </div>
            <div class="pr-status">
              <NTag :type="getStatusColor(pr.state)" size="tiny">
                {{ getStatusText(pr.state) }}
              </NTag>
            </div>
          </div>
        </div>
      </NScrollbar>

      <NEmpty v-else-if="!loading" description="暂无 PR 记录" class="empty-state" />

      <div v-if="loading" class="loading-state">
        <NSpin size="small" />
        <span>加载中...</span>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.pr-list {
  display: flex;
  flex-direction: column;
  height: 100%;
}

.list-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: $spacing-md $spacing-lg;
  border-bottom: 1px solid $border-primary;
}

.header-title {
  font-size: 12px;
  font-weight: 600;
  color: $text-secondary;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.repo-info {
  padding: $spacing-sm $spacing-lg;
  background: $bg-overlay;
  border-bottom: 1px solid $border-primary;
}

.repo-name {
  font-size: 11px;
  color: $text-tertiary;
  font-family: $font-code;
}

.list-content {
  flex: 1;
  overflow: hidden;
}

.pr-items {
  padding: $spacing-sm;
}

.pr-item {
  display: flex;
  align-items: flex-start;
  gap: $spacing-sm;
  padding: $spacing-md;
  border-radius: $radius-md;
  cursor: pointer;
  transition: all $transition-fast;
  margin-bottom: $spacing-xs;

  &:hover {
    background: $bg-overlay;
  }

  &.active {
    background: rgba($color-primary, 0.1);
    border-left: 2px solid $color-primary;
  }
}

.pr-icon {
  flex-shrink: 0;
  margin-top: 2px;
}

.pr-content {
  flex: 1;
  min-width: 0;
}

.pr-title {
  font-size: 13px;
  color: $text-primary;
  line-height: 1.4;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  margin-bottom: $spacing-xs;
}

.pr-meta {
  display: flex;
  align-items: center;
  gap: $spacing-md;
  font-size: 11px;
  color: $text-tertiary;
}

.pr-number {
  font-family: $font-code;
  color: $text-secondary;
}

.pr-author,
.pr-time {
  display: flex;
  align-items: center;
  gap: 2px;
}

.pr-status {
  flex-shrink: 0;
}

.empty-state {
  margin-top: $spacing-2xl;
}

.loading-state {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-2xl;
  color: $text-tertiary;
  font-size: 12px;
}
</style>
