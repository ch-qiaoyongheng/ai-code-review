<script setup>
import { ref, computed, watch } from 'vue'
import { NLayout, NLayoutSider, NLayoutContent } from 'naive-ui'
import LeftSidebar from '@/components/LeftSidebar.vue'
import MainContent from '@/components/MainContent.vue'
import RightSidebar from '@/components/RightSidebar.vue'
import WelcomeScreen from '@/components/WelcomeScreen.vue'
import { useReviewStore } from '@/stores/review'

const reviewStore = useReviewStore()

// 是否显示欢迎页面（首次没有 repoUrl 时显示，或用户主动返回时显示）
const showWelcomeScreen = ref(!reviewStore.repoUrl)
const showWelcome = computed(() => showWelcomeScreen.value)

// 侧边栏折叠状态
const leftCollapsed = ref(false)
const rightCollapsed = ref(true) // 默认折叠右侧

// 侧边栏宽度
const leftWidth = ref(280)
const rightWidth = ref(360)

// 拖拽调整宽度
const isDraggingLeft = ref(false)
const isDraggingRight = ref(false)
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

// 开始拖拽右侧边栏
const startDragRight = (e) => {
  isDraggingRight.value = true
  startX.value = e.clientX
  startWidth.value = rightWidth.value
  document.addEventListener('mousemove', onDragRight)
  document.addEventListener('mouseup', stopDragRight)
  document.body.style.cursor = 'col-resize'
  document.body.style.userSelect = 'none'
}

// 拖拽右侧边栏
const onDragRight = (e) => {
  if (!isDraggingRight.value) return
  const diff = startX.value - e.clientX
  rightWidth.value = Math.max(280, Math.min(500, startWidth.value + diff))
}

// 停止拖拽右侧边栏
const stopDragRight = () => {
  isDraggingRight.value = false
  document.removeEventListener('mousemove', onDragRight)
  document.removeEventListener('mouseup', stopDragRight)
  document.body.style.cursor = ''
  document.body.style.userSelect = ''
}

// 切换右侧边栏
const toggleRightSidebar = () => {
  rightCollapsed.value = !rightCollapsed.value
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

      <!-- 右侧拖拽条 -->
      <div
        v-if="!rightCollapsed"
        class="drag-bar drag-bar-right"
        @mousedown="startDragRight"
      />

      <!-- 右侧边栏 -->
      <NLayoutSider
        v-if="!rightCollapsed"
        bordered
        :width="rightWidth"
        class="right-sider"
      >
        <RightSidebar @toggle="toggleRightSidebar" />
      </NLayoutSider>
    </NLayout>

    <!-- 右侧边栏切换按钮 -->
    <button
      v-if="!showWelcome"
      class="toggle-right-btn"
      @click="toggleRightSidebar"
      :title="rightCollapsed ? '展开代码预览' : '收起代码预览'"
    >
      <span class="icon">{{ rightCollapsed ? '◀' : '▶' }}</span>
    </button>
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

.right-sider {
  background: $bg-secondary;
  border-left: 1px solid $border-primary;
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

  &-right {
    margin-left: -2px;
    margin-right: -2px;
  }
}

.toggle-right-btn {
  position: fixed;
  right: 10px;
  top: 50%;
  transform: translateY(-50%);
  width: 24px;
  height: 48px;
  background: $bg-overlay;
  border: 1px solid $border-primary;
  border-radius: $radius-sm 0 0 $radius-sm;
  color: $text-secondary;
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: pointer;
  transition: all $transition-fast;
  z-index: 100;

  &:hover {
    background: $color-primary;
    color: white;
    border-color: $color-primary;
  }

  .icon {
    font-size: 10px;
  }
}
</style>
