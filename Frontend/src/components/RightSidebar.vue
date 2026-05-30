<script setup>
import { ref, computed, watch, h } from 'vue'
import {
  NCard,
  NIcon,
  NButton,
  NTooltip,
  NEmpty,
  NTag,
  NScrollbar,
  NTree,
  NInput
} from 'naive-ui'
import {
  CodeSlashOutline,
  SearchOutline,
  FolderOutline,
  DocumentOutline,
  AddOutline,
  RemoveOutline,
  SwapHorizontalOutline,
  ChevronDownOutline,
  ChevronForwardOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'

const props = defineProps({
  collapsed: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['toggle'])

const reviewStore = useReviewStore()

// 搜索关键词
const searchKeyword = ref('')

// 选中的文件
const selectedFile = ref(null)

// 文件树数据
const fileTree = computed(() => {
  if (!reviewStore.reviewResult?.fileChanges) return []

  const files = reviewStore.reviewResult.fileChanges
  const tree = {}

  files.forEach((file) => {
    const parts = file.path.split('/')
    let current = tree

    parts.forEach((part, index) => {
      if (!current[part]) {
        current[part] = {
          key: parts.slice(0, index + 1).join('/'),
          label: part,
          isLeaf: index === parts.length - 1,
          children: index === parts.length - 1 ? undefined : {},
          status: index === parts.length - 1 ? file.status : undefined,
          additions: index === parts.length - 1 ? file.additions : undefined,
          deletions: index === parts.length - 1 ? file.deletions : undefined
        }
      }
      if (index < parts.length - 1) {
        current = current[part].children
      }
    })
  })

  const convertToTreeData = (obj) => {
    return Object.values(obj).map((item) => ({
      ...item,
      children: item.children ? convertToTreeData(item.children) : undefined,
      prefix: () => {
        if (item.isLeaf) {
          return h(NIcon, {
            color: item.status === 'added' ? '#2ea043' : item.status === 'removed' ? '#f85149' : '#d29922'
          }, {
            default: () => h(DocumentOutline)
          })
        }
        return h(NIcon, null, {
          default: () => h(FolderOutline)
        })
      },
      suffix: () => {
        if (item.isLeaf && (item.additions || item.deletions)) {
          return h('div', { class: 'file-stats' }, [
            item.additions ? h('span', { class: 'additions' }, `+${item.additions}`) : null,
            item.deletions ? h('span', { class: 'deletions' }, `-${item.deletions}`) : null
          ])
        }
        return null
      }
    }))
  }

  return convertToTreeData(tree)
})

// 过滤后的文件树
const filteredFileTree = computed(() => {
  if (!searchKeyword.value) return fileTree.value

  const filterTree = (nodes) => {
    return nodes.reduce((acc, node) => {
      const matchesSearch = node.label.toLowerCase().includes(searchKeyword.value.toLowerCase())
      const filteredChildren = node.children ? filterTree(node.children) : []

      if (matchesSearch || filteredChildren.length > 0) {
        acc.push({
          ...node,
          children: filteredChildren.length > 0 ? filteredChildren : node.children
        })
      }

      return acc
    }, [])
  }

  return filterTree(fileTree.value)
})

// 选中文件变化
const onFileSelect = (keys) => {
  if (keys.length > 0) {
    selectedFile.value = keys[0]
  }
}

// 获取选中文件的详情
const selectedFileDetail = computed(() => {
  if (!selectedFile.value || !reviewStore.reviewResult?.fileChanges) return null
  return reviewStore.reviewResult.fileChanges.find((f) => f.path === selectedFile.value)
})

// 获取状态颜色
const getStatusColor = (status) => {
  switch (status) {
    case 'added':
      return 'success'
    case 'removed':
      return 'error'
    case 'modified':
      return 'warning'
    default:
      return 'info'
  }
}

// 获取状态文本
const getStatusText = (status) => {
  switch (status) {
    case 'added':
      return '新增'
    case 'removed':
      return '删除'
    case 'modified':
      return '修改'
    default:
      return '未知'
  }
}
</script>

<template>
  <div class="right-sidebar">
    <!-- 头部 -->
    <div class="sidebar-header">
      <div class="header-title">
        <NIcon><CodeSlashOutline /></NIcon>
        <span>代码变更</span>
      </div>
      <NTooltip trigger="hover" placement="left">
        <template #trigger>
          <NButton quaternary circle size="small" @click="emit('toggle')">
            <template #icon>
              <NIcon><SwapHorizontalOutline /></NIcon>
            </template>
          </NButton>
        </template>
        收起面板
      </NTooltip>
    </div>

    <!-- 搜索框 -->
    <div class="search-box">
      <NInput
        v-model:value="searchKeyword"
        placeholder="搜索文件..."
        clearable
        size="small"
      >
        <template #prefix>
          <NIcon><SearchOutline /></NIcon>
        </template>
      </NInput>
    </div>

    <!-- 文件统计 -->
    <div class="file-stats-summary" v-if="reviewStore.reviewResult?.fileChanges">
      <NTag type="success" size="small">
        +{{ reviewStore.reviewResult.fileChanges.reduce((sum, f) => sum + (f.additions || 0), 0) }}
      </NTag>
      <NTag type="error" size="small">
        -{{ reviewStore.reviewResult.fileChanges.reduce((sum, f) => sum + (f.deletions || 0), 0) }}
      </NTag>
      <span class="file-count">{{ reviewStore.reviewResult.fileChanges.length }} 个文件</span>
    </div>

    <!-- 文件树 -->
    <div class="file-tree-container">
      <NScrollbar v-if="filteredFileTree.length > 0">
        <NTree
          :data="filteredFileTree"
          :selected-keys="selectedFile ? [selectedFile] : []"
          selectable
          default-expand-all
          @update:selected-keys="onFileSelect"
          :render-prefix="({ option }) => option.prefix"
          :render-suffix="({ option }) => option.suffix"
        />
      </NScrollbar>
      <NEmpty v-else description="暂无文件变更" class="empty-state" />
    </div>

    <!-- 文件详情 -->
    <div class="file-detail" v-if="selectedFileDetail">
      <div class="detail-header">
        <span class="file-path">{{ selectedFileDetail.path }}</span>
        <NTag :type="getStatusColor(selectedFileDetail.status)" size="small">
          {{ getStatusText(selectedFileDetail.status) }}
        </NTag>
      </div>
      <div class="detail-stats">
        <span class="additions" v-if="selectedFileDetail.additions">+{{ selectedFileDetail.additions }}</span>
        <span class="deletions" v-if="selectedFileDetail.deletions">-{{ selectedFileDetail.deletions }}</span>
      </div>
      <div class="detail-changes" v-if="selectedFileDetail.changes">
        <pre class="diff-content">{{ selectedFileDetail.changes }}</pre>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.right-sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: $bg-secondary;
}

.sidebar-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: $spacing-md $spacing-lg;
  border-bottom: 1px solid $border-primary;
  min-height: 48px;
}

.header-title {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  font-size: 13px;
  font-weight: 600;
  color: $text-primary;
}

.search-box {
  padding: $spacing-md;
  border-bottom: 1px solid $border-primary;
}

.file-stats-summary {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-sm $spacing-md;
  border-bottom: 1px solid $border-primary;
}

.file-count {
  font-size: 12px;
  color: $text-secondary;
  margin-left: auto;
}

.file-tree-container {
  flex: 1;
  overflow: hidden;
  padding: $spacing-sm;
}

.file-detail {
  border-top: 1px solid $border-primary;
  padding: $spacing-md;
  max-height: 300px;
  overflow-y: auto;
}

.detail-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: $spacing-sm;
}

.file-path {
  font-family: $font-code;
  font-size: 12px;
  color: $text-primary;
  word-break: break-all;
}

.detail-stats {
  display: flex;
  gap: $spacing-md;
  font-family: $font-code;
  font-size: 12px;
  margin-bottom: $spacing-md;
}

.additions {
  color: $color-success;
}

.deletions {
  color: $color-error;
}

.detail-changes {
  background: $bg-primary;
  border-radius: $radius-sm;
  border: 1px solid $border-primary;
  overflow: auto;
}

.diff-content {
  font-family: $font-code;
  font-size: 11px;
  line-height: 1.5;
  padding: $spacing-sm;
  margin: 0;
  white-space: pre-wrap;
  word-break: break-all;
}

.empty-state {
  margin-top: $spacing-2xl;
}

:deep(.file-stats) {
  display: flex;
  gap: $spacing-xs;
  font-family: $font-code;
  font-size: 11px;

  .additions {
    color: $color-success;
  }

  .deletions {
    color: $color-error;
  }
}
</style>
