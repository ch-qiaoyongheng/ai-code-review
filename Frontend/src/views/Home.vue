<script setup>
import { ref, computed, watch } from 'vue'
import { NLayout, NLayoutSider, NLayoutContent } from 'naive-ui'
import LeftSidebar from '@/components/LeftSidebar.vue'
import MainContent from '@/components/MainContent.vue'
import WelcomeScreen from '@/components/WelcomeScreen.vue'
import { useReviewStore } from '@/stores/review'

const reviewStore = useReviewStore()

// 是否显示欢迎页面（首次没有 repoUrl 时显示，或用户主动返回时显示）
const showWelcomeScreen = ref(!reviewStore.repoUrl)
const showWelcome = computed(() => showWelcomeScreen.value)

// 侧边栏折叠状态
const leftCollapsed = ref(false)

// 侧边栏宽度
const leftWidth = ref(280)

// 拖拽调整宽度
const isDraggingLeft = ref(false)
const startX = ref(0)
const startWidth = ref(0)

// 开始拖拽左侧边栏
const startDragLeft = (e) => {
  isDraggingLeft.value = true
  startX.value = e.clientX
  startWidth.value = leftWidth.value
  document.addEventListener('mousemove', onDragLeft)
  document.addEventListener('mouseup', stopDragLeft)
  document.body.style.cursor = 'col-resize'
  document.body.style.userSelect = 'none'
}

// 拖拽左侧边栏
const onDragLeft = (e) => {
  if (!isDraggingLeft.value) return
  const diff = e.clientX - startX.value
  leftWidth.value = Math.max(200, Math.min(400, startWidth.value + diff))
}

// 停止拖拽左侧边栏
const stopDragLeft = () => {
  isDraggingLeft.value = false
  document.removeEventListener('mousemove', onDragLeft)
  document.removeEventListener('mouseup', stopDragLeft)
  document.body.style.cursor = ''
  document.body.style.userSelect = ''
}

// 返回欢迎页（保留 repoUrl）
const backToWelcome = () => {
  showWelcomeScreen.value = true
}

// 从欢迎页进入主界面
const enterMainView = () => {
  showWelcomeScreen.value = false
}
</script>

<template>
  <div class="home">
    <!-- 欢迎页面 -->
    <WelcomeScreen v-if="showWelcome" @submit="enterMainView" />

    <!-- 主界面 -->
    <NLayout v-else has-sider class="layout">
      <!-- 左侧边栏 -->
      <NLayoutSider
        bordered
        :width="leftWidth"
        :collapsed="leftCollapsed"
        :collapsed-width="48"
        show-trigger="bar"
        collapse-mode="width"
        @collapse="leftCollapsed = true"
        @expand="leftCollapsed = false"
        class="left-sider"
      >
        <LeftSidebar
          :collapsed="leftCollapsed"
          @toggle="leftCollapsed = !leftCollapsed"
          @back-to-welcome="backToWelcome"
        />
      </NLayoutSider>

      <!-- 左侧拖拽条 -->
      <div
        v-if="!leftCollapsed"
        class="drag-bar drag-bar-left"
        @mousedown="startDragLeft"
      />

      <!-- 主内容区 -->
      <NLayoutContent class="main-content">
        <MainContent />
      </NLayoutContent>
    </NLayout>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.home {
  height: 100vh;
  overflow: hidden;
  position: relative;
}

.layout {
  height: 100%;
}

.left-sider {
  background: $bg-secondary;
  border-right: 1px solid $border-primary;
}

.main-content {
  background: $bg-primary;
  flex: 1;
  overflow: hidden;
}

.drag-bar {
  width: 4px;
  cursor: col-resize;
  background: transparent;
  transition: background $transition-fast;
  position: relative;
  z-index: 10;

  &:hover {
    background: $color-primary;
  }

  &:active {
    background: $color-primary-hover;
  }

  &-left {
    margin-left: -2px;
    margin-right: -2px;
  }
}
</style>
