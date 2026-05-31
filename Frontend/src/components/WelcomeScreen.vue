<script setup>
import { ref, computed, onMounted } from 'vue'
import { NIcon, NInput, NButton, NDropdown, useMessage } from 'naive-ui'
import { GitNetworkOutline, ArrowForwardOutline, ChevronDownOutline } from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'

const emit = defineEmits(['submit'])

const reviewStore = useReviewStore()
const message = useMessage()

const inputValue = ref(reviewStore.repoUrl || '')
const isFocused = ref(false)
const showDropdown = ref(false)

// 仓库下拉选项
const repoOptions = computed(() => {
  return reviewStore.repoList.map(repo => ({
    label: repo.repoName || repo.repoUrl,
    key: repo.repoUrl
  }))
})

// 验证仓库地址
const isValidUrl = (url) => {
  return /^https:\/\/github\.com\/[\w.-]+\/[\w.-]+\/?$/.test(url)
}

// 提交
const handleSubmit = async () => {
  const url = inputValue.value.trim()
  if (!url) {
    message.warning('请输入 GitHub 仓库地址')
    return
  }
  if (!isValidUrl(url)) {
    message.error('请输入有效的 GitHub 仓库地址')
    return
  }
  reviewStore.repoUrl = url
  reviewStore.saveConfig()

  // 保存仓库到数据库
  try {
    await reviewStore.addNewRepo(url)
  } catch (err) {
    console.log('保存仓库到数据库失败:', err)
  }

  emit('submit')
}

// 选择仓库
const handleSelectRepo = (url) => {
  inputValue.value = url
  reviewStore.repoUrl = url
  reviewStore.saveConfig()
  emit('submit')
}

// 加载仓库列表
onMounted(() => {
  reviewStore.loadRepoList()
})
</script>

<template>
  <div class="welcome-screen">
    <div class="content">
      <!-- Logo -->
      <div class="logo">
        <div class="logo-icon">
          <NIcon size="48" color="#2385ff">
            <GitNetworkOutline />
          </NIcon>
        </div>
        <h1 class="title">AI Code Review</h1>
        <p class="subtitle">智能代码评审工具</p>
      </div>

      <!-- 输入框 -->
      <div class="input-section" :class="{ focused: isFocused }">
        <div class="input-wrapper">
          <NInput
            v-model:value="inputValue"
            placeholder="输入 GitHub 仓库地址..."
            size="large"
            :style="{ '--n-font-size': '16px' }"
            @focus="isFocused = true"
            @blur="isFocused = false"
            @keyup.enter="handleSubmit"
          >
            <template #prefix>
              <NIcon :size="18" :color="isFocused ? '#2385ff' : '#8b949e'">
                <GitNetworkOutline />
              </NIcon>
            </template>
          </NInput>
          <NDropdown
            :options="repoOptions"
            trigger="click"
            @select="handleSelectRepo"
          >
            <NButton
              quaternary
              size="large"
              class="dropdown-btn"
            >
              <template #icon>
                <NIcon><ChevronDownOutline /></NIcon>
              </template>
            </NButton>
          </NDropdown>
          <NButton
            type="primary"
            size="large"
            class="submit-btn"
            @click="handleSubmit"
          >
            <template #icon>
              <NIcon><ArrowForwardOutline /></NIcon>
            </template>
          </NButton>
        </div>
        <p class="hint">例如: https://github.com/owner/repo</p>
      </div>
    </div>

    <!-- 背景装饰 -->
    <div class="bg-decoration">
      <div class="grid"></div>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.welcome-screen {
  height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
  background: $bg-primary;
}

.content {
  position: relative;
  z-index: 10;
  text-align: center;
  width: 100%;
  max-width: 600px;
  padding: 0 $spacing-xl;
}

.logo {
  margin-bottom: 60px;
}

.logo-icon {
  margin-bottom: $spacing-lg;
  animation: fadeInUp 0.6s ease;
}

.title {
  font-size: 42px;
  font-weight: 700;
  color: $text-primary;
  margin: 0 0 $spacing-sm 0;
  letter-spacing: -0.5px;
  animation: fadeInUp 0.6s ease 0.1s both;
}

.subtitle {
  font-size: 16px;
  color: $text-tertiary;
  margin: 0;
  animation: fadeInUp 0.6s ease 0.2s both;
}

.input-section {
  animation: fadeInUp 0.6s ease 0.3s both;

  &.focused {
    .input-wrapper {
      border-color: $color-primary;
      box-shadow: 0 0 0 3px rgba($color-primary, 0.15);
    }
  }
}

.input-wrapper {
  display: flex;
  gap: $spacing-sm;
  background: $bg-tertiary;
  border: 2px solid $border-primary;
  border-radius: 12px;
  padding: $spacing-sm;
  transition: all $transition-normal;

  &:hover {
    border-color: $text-tertiary;
  }
}

.dropdown-btn {
  border-radius: 8px;
  min-width: 40px;
  color: #8b949e;

  &:hover {
    color: #2385ff;
  }
}

.submit-btn {
  border-radius: 8px;
  min-width: 48px;
}

.hint {
  font-size: 12px;
  color: $text-tertiary;
  margin: $spacing-md 0 0 0;
}

// 背景装饰
.bg-decoration {
  position: absolute;
  inset: 0;
  z-index: 1;
}

.grid {
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(rgba($border-primary, 0.3) 1px, transparent 1px),
    linear-gradient(90deg, rgba($border-primary, 0.3) 1px, transparent 1px);
  background-size: 60px 60px;
  mask-image: radial-gradient(ellipse at center, black 30%, transparent 70%);
  -webkit-mask-image: radial-gradient(ellipse at center, black 30%, transparent 70%);
}

@keyframes fadeInUp {
  from {
    opacity: 0;
    transform: translateY(20px);
  }
  to {
    opacity: 1;
    transform: translateY(0);
  }
}
</style>
