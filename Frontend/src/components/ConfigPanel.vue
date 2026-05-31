<script setup>
import { ref, watch, onMounted } from 'vue'
import {
  NCard,
  NInput,
  NSelect,
  NButton,
  NIcon,
  NSpace,
  NTooltip,
  NSpin
} from 'naive-ui'
import {
  GitNetworkOutline,
  PlayOutline,
  RefreshOutline,
  LinkOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'

const reviewStore = useReviewStore()

// 仓库地址验证状态
const repoUrlValid = ref(true)
const repoUrlValidating = ref(false)

// PR 选项
const prOptions = ref([])

// 仓库选项（从后端获取的已保存仓库列表）
const repoOptions = ref([])

// 验证仓库地址格式
const validateRepoUrl = (url) => {
  if (!url) return true
  const pattern = /^https:\/\/github\.com\/[\w.-]+\/[\w.-]+\/?$/
  return pattern.test(url)
}

// 仓库地址变化
const onRepoUrlChange = (value) => {
  reviewStore.repoUrl = value
  repoUrlValid.value = validateRepoUrl(value)
  reviewStore.saveConfig()

  // 如果地址有效，加载 PR 列表
  if (repoUrlValid.value && value) {
    loadPullRequests()
  }
}

// 加载 PR 列表
const loadPullRequests = async () => {
  repoUrlValidating.value = true
  await reviewStore.loadPullRequests()

  // 转换为下拉选项格式
  prOptions.value = reviewStore.pullRequests.map((pr) => ({
    label: `#${pr.number} - ${pr.title}`,
    value: pr.number,
    description: `by ${pr.user?.login || 'unknown'}`
  }))

  repoUrlValidating.value = false
}

// PR 选择变化
const onPrChange = (value) => {
  reviewStore.prNumber = value
  reviewStore.saveConfig()
}

// 开始分析
const startAnalysis = () => {
  reviewStore.startReviewProcess()
}

// 刷新 PR 列表
const refreshPRs = () => {
  if (reviewStore.repoUrl) {
    loadPullRequests()
  }
}

// 加载仓库列表
const loadRepoList = async () => {
  await reviewStore.loadRepoList()

  // 转换为下拉选项格式
  repoOptions.value = reviewStore.repoList.map((repo) => ({
    label: repo.repoName || repo.repoUrl,
    value: repo.repoUrl
  }))
}

// 组件挂载时加载数据
onMounted(() => {
  // 加载仓库列表
  loadRepoList()

  // 如果已有仓库地址，加载 PR 列表
  if (reviewStore.repoUrl && repoUrlValid.value) {
    loadPullRequests()
  }
})
</script>

<template>
  <NCard size="small" class="config-panel">
    <div class="config-content">
      <!-- GitHub 仓库地址 -->
      <div class="config-item">
        <label class="config-label">
          <NIcon><GitNetworkOutline /></NIcon>
          <span>GitHub 仓库</span>
        </label>
        <NSelect
          v-model:value="reviewStore.repoUrl"
          :options="repoOptions"
          placeholder="https://github.com/owner/repo"
          :status="repoUrlValid ? 'success' : 'error'"
          filterable
          tag
          clearable
          @update:value="onRepoUrlChange"
        >
          <template #prefix>
            <NIcon><LinkOutline /></NIcon>
          </template>
        </NSelect>
        <span v-if="!repoUrlValid" class="error-hint">
          请输入有效的 GitHub 仓库地址
        </span>
      </div>

      <!-- PR 选择 -->
      <div class="config-item">
        <label class="config-label">
          <NIcon><GitNetworkOutline /></NIcon>
          <span>Pull Request</span>
        </label>
        <div class="pr-select-wrapper">
          <NSelect
            v-model:value="reviewStore.prNumber"
            :options="prOptions"
            placeholder="选择 PR"
            :loading="repoUrlValidating"
            filterable
            @update:value="onPrChange"
            :disabled="!reviewStore.repoUrl || !repoUrlValid"
          />
          <NTooltip trigger="hover">
            <template #trigger>
              <NButton
                quaternary
                size="small"
                @click="refreshPRs"
                :loading="repoUrlValidating"
                :disabled="!reviewStore.repoUrl || !repoUrlValid"
              >
                <template #icon>
                  <NIcon><RefreshOutline /></NIcon>
                </template>
              </NButton>
            </template>
            刷新 PR 列表
          </NTooltip>
        </div>
      </div>

      <!-- 操作按钮 -->
      <div class="config-actions">
        <NButton
          type="primary"
          :loading="reviewStore.loading"
          :disabled="!reviewStore.repoUrl || !reviewStore.prNumber || reviewStore.loading"
          @click="startAnalysis"
        >
          <template #icon>
            <NIcon><PlayOutline /></NIcon>
          </template>
          开始分析
        </NButton>
      </div>
    </div>
  </NCard>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.config-panel {
  background: $bg-tertiary;
}

.config-content {
  display: flex;
  align-items: flex-end;
  gap: $spacing-lg;
  flex-wrap: wrap;
}

.config-item {
  flex: 1;
  min-width: 200px;
}

.config-label {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  font-size: 12px;
  font-weight: 500;
  color: $text-secondary;
  margin-bottom: $spacing-sm;
}

.error-hint {
  font-size: 11px;
  color: $color-error;
  margin-top: $spacing-xs;
  display: block;
}

.pr-select-wrapper {
  display: flex;
  gap: $spacing-sm;
  align-items: center;
}

.pr-select-wrapper .n-select {
  flex: 1;
}

.config-actions {
  display: flex;
  align-items: flex-end;
  padding-bottom: 1px;
}
</style>
