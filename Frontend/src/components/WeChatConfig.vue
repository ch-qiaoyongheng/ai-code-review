<script setup>
import { ref, onMounted } from 'vue'
import {
  NCard,
  NInput,
  NButton,
  NIcon,
  NSpace,
  useMessage
} from 'naive-ui'
import {
  LogoWechat,
  CheckmarkCircleOutline,
  SaveOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'

const reviewStore = useReviewStore()
const message = useMessage()

// 表单数据
const formData = ref({
  appId: '',
  secret: '',
  templateId: '',
  openId: ''
})

// 加载状态
const applying = ref(false)
const confirming = ref(false)

// 从 store 加载已保存的配置，并从后端同步
onMounted(async () => {
  const config = reviewStore.wechatConfig
  if (config) {
    formData.value = { ...config }
  }
  // 从后端加载最新配置
  await reviewStore.loadWechatConfig()
  const latestConfig = reviewStore.wechatConfig
  if (latestConfig) {
    formData.value = { ...latestConfig }
  }
})

// 应用配置（保存但不关闭）
const handleApply = async () => {
  if (!formData.value.appId || !formData.value.secret) {
    message.warning('请填写 APPID 和 SECRET')
    return
  }
  applying.value = true
  await reviewStore.saveWechatConfig({ ...formData.value })
  message.success('配置已应用')
  applying.value = false
}

// 确认配置（保存并提示完成）
const handleConfirm = async () => {
  if (!formData.value.appId || !formData.value.secret) {
    message.warning('请填写 APPID 和 SECRET')
    return
  }
  confirming.value = true
  await reviewStore.saveWechatConfig({ ...formData.value })
  message.success('微信公众号配置完成')
  confirming.value = false
}
</script>

<template>
  <div class="wechat-config">
    <!-- 公众号基础信息 -->
    <div class="config-group">
      <div class="group-title">
        <NIcon size="14"><LogoWechat /></NIcon>
        <span>公众号基础信息</span>
      </div>
      <div class="config-item">
        <label class="config-label">APPID</label>
        <NInput
          v-model:value="formData.appId"
          placeholder="公众号应用 ID"
          size="small"
          class="dark-input"
        />
      </div>
      <div class="config-item">
        <label class="config-label">SECRET</label>
        <NInput
          v-model:value="formData.secret"
          placeholder="公众号应用密钥"
          size="small"
          class="dark-input"
          type="password"
          show-password-on="click"
        />
      </div>
    </div>

    <!-- 模板消息配置 -->
    <div class="config-group">
      <div class="group-title">
        <NIcon size="14"><LogoWechat /></NIcon>
        <span>模板消息配置</span>
      </div>
      <div class="config-item">
        <label class="config-label">模板 ID</label>
        <NInput
          v-model:value="formData.templateId"
          placeholder="模板消息 ID"
          size="small"
          class="dark-input"
        />
      </div>
      <div class="config-item">
        <label class="config-label">用户 OpenID</label>
        <NInput
          v-model:value="formData.openId"
          placeholder="接收消息的用户 OpenID"
          size="small"
          class="dark-input"
        />
      </div>
    </div>

    <!-- 操作按钮 -->
    <div class="config-actions">
      <NButton
        size="small"
        :loading="applying"
        @click="handleApply"
      >
        <template #icon>
          <NIcon><SaveOutline /></NIcon>
        </template>
        应用
      </NButton>
      <NButton
        type="primary"
        size="small"
        :loading="confirming"
        @click="handleConfirm"
      >
        <template #icon>
          <NIcon><CheckmarkCircleOutline /></NIcon>
        </template>
        确认
      </NButton>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.wechat-config {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
}

.config-group {
  display: flex;
  flex-direction: column;
  gap: $spacing-sm;
}

.group-title {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  font-size: 12px;
  font-weight: 600;
  color: $text-secondary;
  padding-bottom: $spacing-xs;
  border-bottom: 1px solid $border-primary;
  margin-bottom: $spacing-xs;

  .n-icon {
    color: $color-success;
  }
}

.config-item {
  display: flex;
  flex-direction: column;
  gap: 4px;
}

.config-label {
  font-size: 11px;
  font-weight: 500;
  color: $text-tertiary;
  letter-spacing: 0.3px;
}

.dark-input {
  :deep(.n-input__border),
  :deep(.n-input__state-border) {
    border-color: $border-primary;
  }

  :deep(.n-input) {
    background-color: $bg-primary !important;
    color: $text-primary;
  }

  :deep(.n-input__input-el),
  :deep(.n-input__textarea-el) {
    color: $text-primary;
    font-family: $font-code;
    font-size: 12px;
  }

  :deep(.n-input--focus .n-input__state-border) {
    border-color: $color-primary !important;
  }

  &::placeholder {
    color: $text-tertiary;
  }
}

.config-actions {
  display: flex;
  gap: $spacing-sm;
  justify-content: flex-end;
  padding-top: $spacing-sm;
  border-top: 1px solid $border-primary;
}
</style>
