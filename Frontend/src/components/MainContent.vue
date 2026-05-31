<script setup>
import { ref, watch } from 'vue'
import {
  NCard,
  NTabs,
  NTabPane,
  NButton,
  NIcon,
  NProgress,
  NSpin,
  NAlert,
  NSpace,
  NResult
} from 'naive-ui'
import {
  GitPullRequestOutline,
  PlayOutline,
  RefreshOutline,
  AlertCircleOutline,
  DocumentTextOutline,
  ShieldCheckmarkOutline,
  BulbOutline,
  CodeOutline
} from '@vicons/ionicons5'
import { useReviewStore } from '@/stores/review'
import ConfigPanel from './ConfigPanel.vue'
import ChangeSummary from './ChangeSummary.vue'
import RiskAnalysis from './RiskAnalysis.vue'
import ImprovementSuggestions from './ImprovementSuggestions.vue'
import CodeChanges from './CodeChanges.vue'

const reviewStore = useReviewStore()

// 当前激活的标签页
const activeTab = ref('summary')

// 监听评审结果变化，自动切换到结果标签页
watch(
  () => reviewStore.hasResult,
  (newValue) => {
    if (newValue) {
      activeTab.value = 'summary'
    }
  }
)
</script>

<template>
  <div class="main-content">
    <!-- 顶部配置栏 -->
    <div class="config-section">
      <ConfigPanel />
    </div>

    <!-- 加载状态 -->
    <div v-if="reviewStore.isAnalyzing" class="analyzing-section">
      <NCard class="analyzing-card">
        <div class="analyzing-content">
          <div class="analyzing-icon">
            <NSpin size="large" />
          </div>
          <div class="analyzing-info">
            <h3 class="analyzing-title">AI 正在分析中...</h3>

            <!-- 三阶段进度条 -->
            <div class="progress-stages">
              <!-- 变更总结 -->
              <div class="progress-stage">
                <div class="stage-header">
                  <span class="stage-label">变更总结</span>
                  <span class="stage-status">{{ reviewStore.changeSummaryText }}</span>
                </div>
                <NProgress
                  type="line"
                  :percentage="reviewStore.changeSummaryProgress"
                  :show-indicator="false"
                  :border-radius="4"
                  :status="reviewStore.changeSummaryProgress === 100 ? 'success' : 'default'"
                  class="stage-progress"
                />
              </div>

              <!-- 风险分析 -->
              <div class="progress-stage">
                <div class="stage-header">
                  <span class="stage-label">风险分析</span>
                  <span class="stage-status">{{ reviewStore.riskAnalysisText }}</span>
                </div>
                <NProgress
                  type="line"
                  :percentage="reviewStore.riskAnalysisProgress"
                  :show-indicator="false"
                  :border-radius="4"
                  :status="reviewStore.riskAnalysisProgress === 100 ? 'success' : 'default'"
                  class="stage-progress"
                />
              </div>

              <!-- 改进建议 -->
              <div class="progress-stage">
                <div class="stage-header">
                  <span class="stage-label">改进建议</span>
                  <span class="stage-status">{{ reviewStore.improvementSuggestionsText }}</span>
                </div>
                <NProgress
                  type="line"
                  :percentage="reviewStore.improvementSuggestionsProgress"
                  :show-indicator="false"
                  :border-radius="4"
                  :status="reviewStore.improvementSuggestionsProgress === 100 ? 'success' : 'default'"
                  class="stage-progress"
                />
              </div>
            </div>
          </div>
        </div>
        <div class="analyzing-animation">
          <div class="typing-indicator">
            <span></span>
            <span></span>
            <span></span>
          </div>
        </div>
      </NCard>

      <!-- 等待时可以浏览代码变更 -->
      <div v-if="reviewStore.repoUrl && reviewStore.prNumber" class="code-changes-section">
        <NTabs v-model:value="activeTab" type="line" animated>
          <NTabPane name="changes" tab="代码变更">
            <template #tab>
              <div class="tab-label">
                <NIcon><CodeOutline /></NIcon>
                <span>代码变更</span>
              </div>
            </template>
            <CodeChanges
              :repo-url="reviewStore.repoUrl"
              :pr-number="reviewStore.prNumber"
            />
          </NTabPane>
        </NTabs>
      </div>
    </div>

    <!-- 错误提示 -->
    <div v-if="reviewStore.error" class="error-section">
      <NAlert type="error" closable @close="reviewStore.error = null">
        <template #icon>
          <NIcon><AlertCircleOutline /></NIcon>
        </template>
        {{ reviewStore.error }}
      </NAlert>
    </div>

    <!-- 分析结果 -->
    <div v-if="reviewStore.hasResult" class="result-section">
      <NTabs v-model:value="activeTab" type="line" animated>
        <NTabPane name="summary" tab="变更总结">
          <template #tab>
            <div class="tab-label">
              <NIcon><DocumentTextOutline /></NIcon>
              <span>变更总结</span>
            </div>
          </template>
          <ChangeSummary :data="reviewStore.reviewResult.summary" />
        </NTabPane>

        <NTabPane name="risks" tab="风险分析">
          <template #tab>
            <div class="tab-label">
              <NIcon><ShieldCheckmarkOutline /></NIcon>
              <span>风险分析</span>
              <span v-if="reviewStore.reviewResult.risks?.length" class="risk-badge">
                {{ reviewStore.reviewResult.risks.length }}
              </span>
            </div>
          </template>
          <RiskAnalysis :data="reviewStore.reviewResult.risks" />
        </NTabPane>

        <NTabPane name="suggestions" tab="改进建议">
          <template #tab>
            <div class="tab-label">
              <NIcon><BulbOutline /></NIcon>
              <span>改进建议</span>
              <span v-if="reviewStore.reviewResult.suggestions?.length" class="suggestion-badge">
                {{ reviewStore.reviewResult.suggestions.length }}
              </span>
            </div>
          </template>
          <ImprovementSuggestions :data="reviewStore.reviewResult.suggestions" />
        </NTabPane>

        <NTabPane name="changes" tab="代码变更">
          <template #tab>
            <div class="tab-label">
              <NIcon><CodeOutline /></NIcon>
              <span>代码变更</span>
            </div>
          </template>
          <CodeChanges
            :repo-url="reviewStore.repoUrl"
            :pr-number="reviewStore.prNumber"
          />
        </NTabPane>
      </NTabs>
    </div>

    <!-- 空状态 -->
    <div v-if="!reviewStore.isAnalyzing && !reviewStore.hasResult && !reviewStore.error" class="empty-section">
      <NResult status="info" title="开始代码评审" description="填写 GitHub 仓库地址和 PR 编号，点击开始分析">
        <template #icon>
          <NIcon :size="64" style="font-size: 64px !important; width: 64px !important; height: 64px !important;">
            <GitPullRequestOutline />
          </NIcon>
        </template>
        <template #footer>
          <NSpace justify="center">
            <NButton type="primary" @click="reviewStore.startReviewProcess" :disabled="!reviewStore.repoUrl || !reviewStore.prNumber">
              <template #icon>
                <NIcon><PlayOutline /></NIcon>
              </template>
              开始分析
            </NButton>
          </NSpace>
        </template>
      </NResult>
    </div>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.main-content {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.config-section {
  padding: $spacing-lg;
  border-bottom: 1px solid $border-primary;
  background: $bg-secondary;
}

.analyzing-section {
  flex: 1;
  padding: $spacing-2xl;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: $spacing-xl;
  overflow: hidden;
}

.code-changes-section {
  width: 100%;
  flex: 1;
  overflow: hidden;
  min-height: 0;
}

.code-changes-section :deep(.n-tabs) {
  height: 100%;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.code-changes-section :deep(.n-tabs-content) {
  flex: 1;
  overflow: hidden;
  min-height: 0;
}

.code-changes-section :deep(.n-tab-pane) {
  height: 100%;
  overflow: hidden;
}

.analyzing-card {
  max-width: 500px;
  width: 100%;
}

.analyzing-content {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: $spacing-xl;
}

.analyzing-icon {
  margin-bottom: $spacing-md;
}

.analyzing-info {
  text-align: center;
  width: 100%;
}

.analyzing-title {
  font-size: 18px;
  font-weight: 600;
  color: $text-primary;
  margin-bottom: $spacing-lg;
}

.progress-stages {
  width: 100%;
  display: flex;
  flex-direction: column;
  gap: $spacing-md;
}

.progress-stage {
  width: 100%;
}

.stage-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: $spacing-xs;
}

.stage-label {
  font-size: 13px;
  font-weight: 600;
  color: $text-primary;
}

.stage-status {
  font-size: 12px;
  color: $text-secondary;
}

.stage-progress {
  width: 100%;
}

.analyzing-animation {
  margin-top: $spacing-xl;
  display: flex;
  justify-content: center;
}

.typing-indicator {
  display: flex;
  gap: 6px;

  span {
    width: 8px;
    height: 8px;
    background: $color-primary;
    border-radius: 50%;
    animation: typing 1.4s infinite;

    &:nth-child(2) {
      animation-delay: 0.2s;
    }

    &:nth-child(3) {
      animation-delay: 0.4s;
    }
  }
}

@keyframes typing {
  0%, 100% {
    opacity: 0.3;
    transform: scale(0.8);
  }
  50% {
    opacity: 1;
    transform: scale(1);
  }
}

.error-section {
  padding: $spacing-lg;
}

.result-section {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
  padding-left: $spacing-lg;
  min-height: 0;
}

.result-section :deep(.n-tabs) {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  min-height: 0;
}

.result-section :deep(.n-tabs-content) {
  flex: 1;
  overflow: hidden;
  min-height: 0;
}

.result-section :deep(.n-tab-pane) {
  height: 100%;
  overflow: hidden;
}

.tab-label {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
}

.risk-badge {
  background: $color-error;
  color: white;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 10px;
  min-width: 18px;
  text-align: center;
}

.suggestion-badge {
  background: $color-warning;
  color: white;
  font-size: 10px;
  padding: 2px 6px;
  border-radius: 10px;
  min-width: 18px;
  text-align: center;
}

.empty-section {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
}

.empty-icon {
  font-size: 36px;
  color: $text-tertiary;
}

.empty-section :deep(.n-result-icon) {
  font-size: 36px;
}
</style>
