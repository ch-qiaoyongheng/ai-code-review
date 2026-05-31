<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import {
  NCard,
  NList,
  NListItem,
  NTag,
  NSpace,
  NIcon,
  NEmpty,
  NSpin,
  NAlert,
  NCollapse,
  NCollapseItem,
  NDescriptions,
  NDescriptionsItem,
  NStatistic,
  NGrid,
  NGi
} from 'naive-ui'
import {
  DocumentTextOutline,
  AddCircleOutline,
  RemoveCircleOutline,
  GitCompareOutline,
  CodeOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'
import { getPRChanges } from '@/api'

const props = defineProps({
  repoUrl: {
    type: String,
    required: true
  },
  prNumber: {
    type: Number,
    required: true
  }
})

const reviewStore = useReviewStore()
const loading = ref(false)
const error = ref(null)
const changesData = ref(null)
const selectedFile = ref(null)

// 计算属性
const files = computed(() => changesData.value?.files || [])
const totalFiles = computed(() => changesData.value?.totalFiles || 0)
const totalAdditions = computed(() => changesData.value?.totalAdditions || 0)
const totalDeletions = computed(() => changesData.value?.totalDeletions || 0)

// 获取状态颜色
const getStatusColor = (status) => {
  switch (status) {
    case 'added':
      return 'success'
    case 'modified':
      return 'warning'
    case 'removed':
      return 'error'
    case 'renamed':
      return 'info'
    default:
      return 'default'
  }
}

// 获取状态文本
const getStatusText = (status) => {
  switch (status) {
    case 'added':
      return '新增'
    case 'modified':
      return '修改'
    case 'removed':
      return '删除'
    case 'renamed':
      return '重命名'
    default:
      return status
  }
}

// 格式化 patch 内容
const formatPatch = (patch) => {
  if (!patch) return ''

  const lines = patch.split('\n')
  return lines.map((line, index) => {
    let type = 'normal'
    if (line.startsWith('+') && !line.startsWith('+++')) {
      type = 'addition'
    } else if (line.startsWith('-') && !line.startsWith('---')) {
      type = 'deletion'
    } else if (line.startsWith('@@')) {
      type = 'header'
    }
    return { line, type, index }
  })
}

// 选择文件
const selectFile = (file) => {
  selectedFile.value = file
}

// 加载代码变更
const loadChanges = async () => {
  if (!props.repoUrl || !props.prNumber) return

  loading.value = true
  error.value = null

  try {
    const result = await getPRChanges(props.repoUrl, props.prNumber)
    if (result.code === 200) {
      changesData.value = result.data
      // 默认选中第一个文件
      if (result.data.files?.length > 0) {
        selectedFile.value = result.data.files[0]
      }
    } else {
      error.value = result.message || '获取代码变更失败'
    }
  } catch (err) {
    error.value = err.message || '获取代码变更失败'
  } finally {
    loading.value = false
  }
}

// 监听 props 变化
watch(
  () => [props.repoUrl, props.prNumber],
  () => {
    loadChanges()
  },
  { immediate: true }
)
</script>

<template>
  <div class="code-changes">
    <!-- 加载状态 -->
    <div v-if="loading" class="loading-section">
      <NSpin size="large" />
      <p>正在加载代码变更...</p>
    </div>

    <!-- 错误提示 -->
    <div v-else-if="error" class="error-section">
      <NAlert type="error" closable @close="error = null">
        {{ error }}
      </NAlert>
    </div>

    <!-- 代码变更内容 -->
    <div v-else-if="changesData" class="changes-content">
      <!-- 统计信息 -->
      <div class="stats-section">
        <NGrid :cols="4" :x-gap="12">
          <NGi>
            <NStatistic label="文件数" :value="totalFiles">
              <template #prefix>
                <NIcon><DocumentTextOutline /></NIcon>
              </template>
            </NStatistic>
          </NGi>
          <NGi>
            <NStatistic label="新增行" :value="totalAdditions">
              <template #prefix>
                <NIcon color="#18a058"><AddCircleOutline /></NIcon>
              </template>
            </NStatistic>
          </NGi>
          <NGi>
            <NStatistic label="删除行" :value="totalDeletions">
              <template #prefix>
                <NIcon color="#d03050"><RemoveCircleOutline /></NIcon>
              </template>
            </NStatistic>
          </NGi>
          <NGi>
            <NStatistic label="变更行" :value="totalAdditions + totalDeletions">
              <template #prefix>
                <NIcon color="#f0a020"><GitCompareOutline /></NIcon>
              </template>
            </NStatistic>
          </NGi>
        </NGrid>
      </div>

      <!-- 文件列表和 Diff 内容 -->
      <div class="diff-container">
        <!-- 文件列表 -->
        <div class="file-list">
          <div class="file-list-header">
            <NIcon><CodeOutline /></NIcon>
            <span>文件列表</span>
            <NTag size="small" type="info">{{ files.length }} 个文件</NTag>
          </div>
          <NList hoverable clickable>
            <NListItem
              v-for="file in files"
              :key="file.filename"
              :class="{ 'active-file': selectedFile?.filename === file.filename }"
              @click="selectFile(file)"
            >
              <div class="file-item">
                <div class="file-info">
                  <span class="file-name" :title="file.filename">
                    {{ file.filename.split('/').pop() }}
                  </span>
                  <span class="file-path">{{ file.filename }}</span>
                </div>
                <div class="file-stats">
                  <NTag :type="getStatusColor(file.status)" size="small">
                    {{ getStatusText(file.status) }}
                  </NTag>
                  <span class="file-changes">
                    <span class="additions">+{{ file.additions }}</span>
                    <span class="deletions">-{{ file.deletions }}</span>
                  </span>
                </div>
              </div>
            </NListItem>
          </NList>
        </div>

        <!-- Diff 内容 -->
        <div class="diff-content">
          <div v-if="selectedFile" class="diff-viewer">
            <div class="diff-header">
              <span class="diff-filename">{{ selectedFile.filename }}</span>
              <div class="diff-stats">
                <NTag :type="getStatusColor(selectedFile.status)" size="small">
                  {{ getStatusText(selectedFile.status) }}
                </NTag>
                <span class="additions">+{{ selectedFile.additions }}</span>
                <span class="deletions">-{{ selectedFile.deletions }}</span>
              </div>
            </div>
            <div class="diff-body">
              <pre class="diff-code"><code><template v-for="(item, index) in formatPatch(selectedFile.patch)" :key="index"><span :class="['diff-line', item.type]">{{ item.line }}</span></template></code></pre>
            </div>
          </div>
          <div v-else class="no-file-selected">
            <NEmpty description="请选择一个文件查看变更" />
          </div>
        </div>
      </div>
    </div>

    <!-- 空状态 -->
    <div v-else class="empty-section">
      <NEmpty description="暂无代码变更数据" />
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.code-changes {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.loading-section {
  flex: 1;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: $spacing-md;
  color: $text-secondary;
}

.error-section {
  padding: $spacing-lg;
}

.changes-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-height: 0;
}

.stats-section {
  padding: $spacing-lg;
  background: $bg-secondary;
  border-bottom: 1px solid $border-primary;
}

.diff-container {
  flex: 1;
  display: flex;
  overflow: hidden;
  min-height: 0;
}

.file-list {
  width: 300px;
  border-right: 1px solid $border-primary;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.file-list-header {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-md $spacing-lg;
  background: $bg-secondary;
  border-bottom: 1px solid $border-primary;
  font-weight: 600;
  color: $text-primary;
}

.file-list :deep(.n-list) {
  flex: 1;
  overflow-y: auto;
}

.file-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  width: 100%;
}

.file-info {
  display: flex;
  flex-direction: column;
  min-width: 0;
  flex: 1;
}

.file-name {
  font-weight: 600;
  color: $text-primary;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-path {
  font-size: 11px;
  color: $text-tertiary;
  font-family: $font-code;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.file-stats {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  flex-shrink: 0;
}

.file-changes {
  display: flex;
  gap: $spacing-xs;
  font-size: 11px;
  font-family: $font-code;
}

.additions {
  color: #18a058;
}

.deletions {
  color: #d03050;
}

.active-file {
  background: $bg-tertiary;
}

.diff-content {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-height: 0;
}

.diff-viewer {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-height: 0;
}

.diff-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: $spacing-md $spacing-lg;
  background: $bg-secondary;
  border-bottom: 1px solid $border-primary;
}

.diff-filename {
  font-weight: 600;
  color: $text-primary;
  font-family: $font-code;
}

.diff-stats {
  display: flex;
  align-items: center;
  gap: $spacing-md;
}

.diff-body {
  flex: 1;
  overflow: auto;
  background: $bg-primary;
  min-height: 0;
  position: relative;

  // 隐藏滚动条按钮/箭头
  &::-webkit-scrollbar-button {
    display: none;
  }

  // 自定义滚动条样式
  &::-webkit-scrollbar {
    width: 8px;
    height: 8px;
  }

  &::-webkit-scrollbar-track {
    background: transparent;
  }

  &::-webkit-scrollbar-thumb {
    background: rgba(255, 255, 255, 0.2);
    border-radius: 4px;

    &:hover {
      background: rgba(255, 255, 255, 0.3);
    }
  }
}

.diff-code {
  margin: 0;
  padding: $spacing-md;
  font-family: $font-code;
  font-size: 12px;
  line-height: 1.5;
  white-space: pre;
  overflow-x: auto;
  min-width: fit-content;
}

.diff-line {
  display: block;
  padding: 0 $spacing-sm;
  margin: 0 -#{$spacing-md};
  padding-left: $spacing-md;
  padding-right: $spacing-md;

  &.addition {
    background: rgba(24, 160, 88, 0.1);
    color: #18a058;
  }

  &.deletion {
    background: rgba(208, 48, 80, 0.1);
    color: #d03050;
  }

  &.header {
    color: #f0a020;
    font-weight: 600;
  }
}

.no-file-selected {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.empty-section {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}
</style>
