<script setup>
import { ref, computed, h } from 'vue'
import {
  NMenu,
  NIcon,
  NButton,
  NTooltip
} from 'naive-ui'
import {
  SettingsOutline,
  GitPullRequestOutline,
  CodeSlashOutline,
  ArrowBackOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'
import PRList from './PRList.vue'

const props = defineProps({
  collapsed: {
    type: Boolean,
    default: false
  }
})

const emit = defineEmits(['toggle', 'backToWelcome'])

const reviewStore = useReviewStore()

// 菜单选中值
const activeKey = ref('prs')

// 菜单项
const menuOptions = computed(() => [
  {
    label: 'PR 记录',
    key: 'prs',
    icon: () => h(NIcon, null, { default: () => h(GitPullRequestOutline) })
  },
  {
    label: '配置',
    key: 'config',
    icon: () => h(NIcon, null, { default: () => h(SettingsOutline) })
  }
])

// 返回欢迎页
const backToWelcome = () => {
  emit('backToWelcome')
}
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

    <!-- 配置面板 (简化版) -->
    <div class="config-section" v-if="!collapsed && activeKey === 'config'">
      <div class="config-content">
        <div class="config-item">
          <label class="config-label">当前仓库</label>
          <div class="config-value">{{ reviewStore.repoUrl || '未设置' }}</div>
        </div>
        <div class="config-item" v-if="reviewStore.prNumber">
          <label class="config-label">当前 PR</label>
          <div class="config-value">#{{ reviewStore.prNumber }}</div>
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
}

.config-content {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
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

.config-value {
  font-size: 13px;
  color: $text-primary;
  font-family: $font-code;
  padding: $spacing-sm;
  background: $bg-overlay;
  border-radius: $radius-sm;
  word-break: break-all;
}
</style>
