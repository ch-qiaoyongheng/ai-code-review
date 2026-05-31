<script setup>
import { ref, computed, h, onMounted, watch } from 'vue'
import {
  NMenu,
  NIcon,
  NButton,
  NTooltip,
  NInputGroup,
  NInput,
  NScrollbar,
  NPopconfirm,
  useMessage
} from 'naive-ui'
import {
  SettingsOutline,
  GitPullRequestOutline,
  CodeSlashOutline,
  ArrowBackOutline,
  AddOutline,
  TrashOutline,
  GitNetworkOutline,
  CheckmarkOutline,
  LogoWechat
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'
import PRList from './PRList.vue'
import WeChatConfig from './WeChatConfig.vue'

const props = defineProps({
  collapsed: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['toggle', 'backToWelcome'])

const reviewStore = useReviewStore()
const message = useMessage()

// 菜单选中值
const activeKey = ref('prs')

// 新仓库输入
const newRepoUrl = ref('')
const addingRepo = ref(false)

// 菜单项
const menuOptions = computed(() => [
  {
    label: 'PR 记录',
    key: 'prs',
    icon: () => h(NIcon, null, { default: () => h(GitPullRequestOutline) })
  },
  {
    label: '配置GitHub仓库',
    key: 'config',
    icon: () => h(NIcon, null, { default: () => h(SettingsOutline) })
  },
  {
    label: '配置微信公众号',
    key: 'wechat',
    icon: () => h(NIcon, null, { default: () => h(LogoWechat) })
  }
])

// 返回欢迎页
const backToWelcome = () => {
  emit('backToWelcome')
}

// 选择仓库
const handleSelectRepo = async (repoUrl) => {
  reviewStore.repoUrl = repoUrl
  reviewStore.saveConfig()
  activeKey.value = 'prs'
  await reviewStore.loadPullRequests()
}

// 删除仓库
const handleDeleteRepo = async (id) => {
  try {
    await reviewStore.removeRepo(id)
    message.success('删除成功')
  } catch (err) {
    message.error(err.message || '删除失败')
  }
}

// 添加新仓库
const handleAddRepo = async () => {
  if (!newRepoUrl.value || !newRepoUrl.value.trim()) {
    message.warning('请输入仓库地址')
    return
  }

  addingRepo.value = true
  try {
    await reviewStore.addNewRepo(newRepoUrl.value.trim())
    newRepoUrl.value = ''
    message.success('仓库添加成功')
  } catch (err) {
    message.error(err.message || '添加失败')
  } finally {
    addingRepo.value = false
  }
}

// 组件挂载时加载仓库列表
onMounted(() => {
  reviewStore.loadRepoList()
})

// 监听菜单切换，当切换到配置页面时自动加载仓库列表
watch(activeKey, (newKey) => {
  if (newKey === 'config') {
    reviewStore.loadRepoList()
  }
})
</script>

<template>
  <div class="left-sidebar">
    <!-- 头部 -->
    <div class="sidebar-header">
      <NTooltip trigger="hover" placement="right">
        <template #trigger>
          <NButton quaternary circle size="small" @click="backToWelcome" class="back-btn">
            <template #icon>
              <NIcon size="18"><ArrowBackOutline /></NIcon>
            </template>
          </NButton>
        </template>
        返回首页
      </NTooltip>
      <div class="logo" v-if="!collapsed">
        <CodeSlashOutline class="logo-icon" />
        <span class="logo-text">AI Code Review</span>
      </div>
    </div>

    <!-- 菜单 -->
    <div class="sidebar-menu" v-if="!collapsed">
      <NMenu
        v-model:value="activeKey"
        :options="menuOptions"
        :indent="24"
      />
    </div>

    <!-- PR 列表 -->
    <div class="pr-section" v-if="!collapsed && activeKey === 'prs'">
      <PRList />
    </div>

    <!-- 微信公众号配置 -->
    <div class="wechat-section" v-if="!collapsed && activeKey === 'wechat'">
      <WeChatConfig />
    </div>

    <!-- 配置面板 -->
    <div class="config-section" v-if="!collapsed && activeKey === 'config'">
      <div class="config-content">
        <!-- 添加新仓库 -->
        <div class="config-item">
          <label class="config-label">添加仓库</label>
          <NInputGroup>
            <NInput
              v-model:value="newRepoUrl"
              placeholder="输入 GitHub 仓库地址"
              size="small"
              @keyup.enter="handleAddRepo"
            />
            <NButton type="primary" size="small" @click="handleAddRepo" :loading="addingRepo">
              <template #icon>
                <NIcon><AddOutline /></NIcon>
              </template>
            </NButton>
          </NInputGroup>
        </div>

        <!-- 仓库列表 -->
        <div class="config-item repo-list-section">
          <label class="config-label">仓库列表</label>
          <NScrollbar v-if="reviewStore.repoList.length > 0" class="repo-scroll">
            <div class="repo-list">
              <div
                v-for="repo in reviewStore.repoList"
                :key="repo.id"
                class="repo-item"
                :class="{ active: reviewStore.repoUrl === repo.repoUrl }"
                @click="handleSelectRepo(repo.repoUrl)"
              >
                <div class="repo-icon">
                  <NIcon size="16" :color="reviewStore.repoUrl === repo.repoUrl ? '#2385ff' : '#8b949e'">
                    <GitNetworkOutline />
                  </NIcon>
                </div>
                <div class="repo-info">
                  <div class="repo-name">{{ repo.repoName || 'Unknown' }}</div>
                  <div class="repo-url">{{ repo.repoUrl }}</div>
                </div>
                <div class="repo-actions">
                  <NIcon
                    v-if="reviewStore.repoUrl === repo.repoUrl"
                    size="16"
                    color="#2385ff"
                    class="check-icon"
                  >
                    <CheckmarkOutline />
                  </NIcon>
                  <NPopconfirm @positive-click="handleDeleteRepo(repo.id)">
                    <template #trigger>
                      <NButton
                        quaternary
                        size="tiny"
                        type="error"
                        class="delete-btn"
                        @click.stop
                      >
                        <template #icon>
                          <NIcon size="14"><TrashOutline /></NIcon>
                        </template>
                      </NButton>
                    </template>
                    确认删除该仓库？
                  </NPopconfirm>
                </div>
              </div>
            </div>
          </NScrollbar>
          <div v-else class="empty-tip">暂无仓库，请先添加</div>
        </div>
      </div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.left-sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: $bg-secondary;
}

.sidebar-header {
  padding: $spacing-sm $spacing-lg;
  border-bottom: 1px solid $border-primary;
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  min-height: 56px;
}

.back-btn {
  flex-shrink: 0;
  color: $text-secondary;

  &:hover {
    color: $color-primary;
  }
}

.logo {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
}

.logo-icon {
  font-size: 24px;
  color: $color-primary;
}

.logo-text {
  font-size: 15px;
  font-weight: 600;
  color: $text-primary;
  white-space: nowrap;
}

.sidebar-menu {
  padding: $spacing-sm 0;
  border-bottom: 1px solid $border-primary;
}

.pr-section {
  flex: 1;
  overflow: hidden;
}

.config-section {
  flex: 1;
  padding: $spacing-lg;
  overflow: hidden;
}

.wechat-section {
  flex: 1;
  padding: $spacing-lg;
  overflow-y: auto;
}

.config-content {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
  height: 100%;
}

.config-item {
  display: flex;
  flex-direction: column;
  gap: $spacing-xs;
}

.config-label {
  font-size: 11px;
  font-weight: 600;
  color: $text-tertiary;
  text-transform: uppercase;
  letter-spacing: 0.5px;
}

.repo-list-section {
  flex: 1;
  overflow: hidden;
}

.repo-scroll {
  flex: 1;
  max-height: 300px;
}

.repo-list {
  display: flex;
  flex-direction: column;
  gap: $spacing-xs;
}

.repo-item {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-sm $spacing-md;
  border-radius: $radius-md;
  cursor: pointer;
  transition: all $transition-fast;

  &:hover {
    background: $bg-overlay;

    .delete-btn {
      opacity: 1;
    }
  }

  &.active {
    background: rgba($color-primary, 0.1);
    border-left: 2px solid $color-primary;
  }
}

.repo-icon {
  flex-shrink: 0;
}

.repo-info {
  flex: 1;
  min-width: 0;
}

.repo-name {
  font-size: 13px;
  color: $text-primary;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.repo-url {
  font-size: 11px;
  color: $text-tertiary;
  font-family: $font-code;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.repo-actions {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  flex-shrink: 0;
}

.check-icon {
  flex-shrink: 0;
}

.delete-btn {
  opacity: 0;
  transition: opacity $transition-fast;
}

.empty-tip {
  font-size: 12px;
  color: $text-tertiary;
  text-align: center;
  padding: $spacing-lg;
}
</style>
