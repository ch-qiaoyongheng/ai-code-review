<script setup>
import { computed } from 'vue'
import {
  NCard,
  NAlert,
  NIcon,
  NTag,
  NSpace,
  NButton,
  NTooltip,
  NEmpty,
  NCollapse,
  NCollapseItem,
  NDescriptions,
  NDescriptionsItem,
  useMessage
} from 'naive-ui'
import {
  ShieldCheckmarkOutline,
  WarningOutline,
  AlertCircleOutline,
  InformationCircleOutline,
  LocationOutline,
  BugOutline,
  CopyOutline
} from '@vicons/ionicons5'
import MarkdownRenderer from './MarkdownRenderer.vue'

const props = defineProps({
  data: {
    type: Array,
    default: () => []
  }
})

const message = useMessage()

// 复制全部风险
const copyAllRisks = () => {
  if (props.data.length === 0) {
    message.warning('暂无风险内容可复制')
    return
  }

  const levelMap = { high: '高风险', medium: '中风险', low: '低风险' }
  const lines = ['# 风险分析报告\n']

  props.data.forEach((risk, index) => {
    const level = levelMap[risk.level?.toLowerCase()] || '未知'
    lines.push(`## ${index + 1}. ${risk.title || '未命名风险'} [${level}]`)
    if (risk.location) lines.push(`**位置：** ${risk.location}`)
    if (risk.impact) lines.push(`**影响范围：** ${risk.impact}`)
    lines.push(`\n${risk.description || ''}`)
    if (risk.suggestion) lines.push(`\n**建议：** ${risk.suggestion}`)
    lines.push('')
  })

  navigator.clipboard.writeText(lines.join('\n')).then(() => {
    message.success('已复制全部风险内容')
  }).catch(() => {
    message.error('复制失败')
  })
}

// 按风险等级分组
const risksByLevel = computed(() => {
  const grouped = {
    high: [],
    medium: [],
    low: []
  }

  props.data.forEach((risk) => {
    const level = risk.level?.toLowerCase() || 'low'
    if (grouped[level]) {
      grouped[level].push(risk)
    } else {
      grouped.low.push(risk)
    }
  })

  return grouped
})

// 获取风险等级颜色
const getRiskColor = (level) => {
  switch (level?.toLowerCase()) {
    case 'high':
      return 'error'
    case 'medium':
      return 'warning'
    case 'low':
      return 'info'
    default:
      return 'info'
  }
}

// 获取风险等级文本
const getRiskText = (level) => {
  switch (level?.toLowerCase()) {
    case 'high':
      return '高风险'
    case 'medium':
      return '中风险'
    case 'low':
      return '低风险'
    default:
      return '未知'
  }
}

// 获取风险等级图标
const getRiskIcon = (level) => {
  switch (level?.toLowerCase()) {
    case 'high':
      return AlertCircleOutline
    case 'medium':
      return WarningOutline
    case 'low':
      return InformationCircleOutline
    default:
      return InformationCircleOutline
  }
}

// 计算总风险数
const totalRisks = computed(() => props.data.length)
const highRisks = computed(() => risksByLevel.value.high.length)
const mediumRisks = computed(() => risksByLevel.value.medium.length)
const lowRisks = computed(() => risksByLevel.value.low.length)
</script>

<template>
  <div class="risk-analysis">
    <!-- 风险统计 -->
    <NCard title="风险统计" class="stats-card">
      <template #header-extra>
        <NTooltip trigger="hover">
          <template #trigger>
            <NButton size="small" quaternary @click="copyAllRisks">
              <template #icon>
                <NIcon><CopyOutline /></NIcon>
              </template>
            </NButton>
          </template>
          复制全部风险
        </NTooltip>
      </template>
      <div class="risk-stats">
        <div class="stat-item high" v-if="highRisks > 0">
          <NIcon><AlertCircleOutline /></NIcon>
          <span class="stat-count">{{ highRisks }}</span>
          <span class="stat-label">高风险</span>
        </div>
        <div class="stat-item medium" v-if="mediumRisks > 0">
          <NIcon><WarningOutline /></NIcon>
          <span class="stat-count">{{ mediumRisks }}</span>
          <span class="stat-label">中风险</span>
        </div>
        <div class="stat-item low" v-if="lowRisks > 0">
          <NIcon><InformationCircleOutline /></NIcon>
          <span class="stat-count">{{ lowRisks }}</span>
          <span class="stat-label">低风险</span>
        </div>
        <div class="stat-item total">
          <NIcon><ShieldCheckmarkOutline /></NIcon>
          <span class="stat-count">{{ totalRisks }}</span>
          <span class="stat-label">总计</span>
        </div>
      </div>
    </NCard>

    <!-- 高风险问题 -->
    <NCard v-if="highRisks > 0" class="risk-card high-risk-card">
      <template #header>
        <div class="card-header">
          <NIcon color="#f85149"><AlertCircleOutline /></NIcon>
          <span>高风险问题</span>
          <NTag type="error" size="small">{{ highRisks }}</NTag>
        </div>
      </template>
      <NCollapse>
        <NCollapseItem
          v-for="(risk, index) in risksByLevel.high"
          :key="'high-' + index"
          :title="risk.title || '未命名风险'"
          :name="'high-' + index"
        >
          <div class="risk-content">
            <NDescriptions bordered size="small">
              <NDescriptionsItem label="风险等级">
                <NTag type="error" size="small">高风险</NTag>
              </NDescriptionsItem>
              <NDescriptionsItem label="问题位置" v-if="risk.location">
                <span class="location">
                  <NIcon><LocationOutline /></NIcon>
                  {{ risk.location }}
                </span>
              </NDescriptionsItem>
              <NDescriptionsItem label="影响范围" v-if="risk.impact">
                {{ risk.impact }}
              </NDescriptionsItem>
            </NDescriptions>
            <div class="risk-description">
              <MarkdownRenderer :content="risk.description" />
            </div>
            <div class="risk-suggestion" v-if="risk.suggestion">
              <h4>建议</h4>
              <MarkdownRenderer :content="risk.suggestion" />
            </div>
          </div>
        </NCollapseItem>
      </NCollapse>
    </NCard>

    <!-- 中风险问题 -->
    <NCard v-if="mediumRisks > 0" class="risk-card medium-risk-card">
      <template #header>
        <div class="card-header">
          <NIcon color="#d29922"><WarningOutline /></NIcon>
          <span>中风险问题</span>
          <NTag type="warning" size="small">{{ mediumRisks }}</NTag>
        </div>
      </template>
      <NCollapse>
        <NCollapseItem
          v-for="(risk, index) in risksByLevel.medium"
          :key="'medium-' + index"
          :title="risk.title || '未命名风险'"
          :name="'medium-' + index"
        >
          <div class="risk-content">
            <NDescriptions bordered size="small">
              <NDescriptionsItem label="风险等级">
                <NTag type="warning" size="small">中风险</NTag>
              </NDescriptionsItem>
              <NDescriptionsItem label="问题位置" v-if="risk.location">
                <span class="location">
                  <NIcon><LocationOutline /></NIcon>
                  {{ risk.location }}
                </span>
              </NDescriptionsItem>
              <NDescriptionsItem label="影响范围" v-if="risk.impact">
                {{ risk.impact }}
              </NDescriptionsItem>
            </NDescriptions>
            <div class="risk-description">
              <MarkdownRenderer :content="risk.description" />
            </div>
            <div class="risk-suggestion" v-if="risk.suggestion">
              <h4>建议</h4>
              <MarkdownRenderer :content="risk.suggestion" />
            </div>
          </div>
        </NCollapseItem>
      </NCollapse>
    </NCard>

    <!-- 低风险问题 -->
    <NCard v-if="lowRisks > 0" class="risk-card low-risk-card">
      <template #header>
        <div class="card-header">
          <NIcon color="#58a6ff"><InformationCircleOutline /></NIcon>
          <span>低风险问题</span>
          <NTag type="info" size="small">{{ lowRisks }}</NTag>
        </div>
      </template>
      <NCollapse>
        <NCollapseItem
          v-for="(risk, index) in risksByLevel.low"
          :key="'low-' + index"
          :title="risk.title || '未命名风险'"
          :name="'low-' + index"
        >
          <div class="risk-content">
            <NDescriptions bordered size="small">
              <NDescriptionsItem label="风险等级">
                <NTag type="info" size="small">低风险</NTag>
              </NDescriptionsItem>
              <NDescriptionsItem label="问题位置" v-if="risk.location">
                <span class="location">
                  <NIcon><LocationOutline /></NIcon>
                  {{ risk.location }}
                </span>
              </NDescriptionsItem>
              <NDescriptionsItem label="影响范围" v-if="risk.impact">
                {{ risk.impact }}
              </NDescriptionsItem>
            </NDescriptions>
            <div class="risk-description">
              <MarkdownRenderer :content="risk.description" />
            </div>
            <div class="risk-suggestion" v-if="risk.suggestion">
              <h4>建议</h4>
              <MarkdownRenderer :content="risk.suggestion" />
            </div>
          </div>
        </NCollapseItem>
      </NCollapse>
    </NCard>

    <!-- 空状态 -->
    <NEmpty v-if="totalRisks === 0" description="未发现风险问题" class="empty-state">
      <template #icon>
        <NIcon size="48" color="#2ea043">
          <ShieldCheckmarkOutline />
        </NIcon>
      </template>
    </NEmpty>
  </div>
</template>

<style lang="scss" scoped>
@use '../styles/variables' as *;

.risk-analysis {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
  padding: $spacing-lg;
  overflow-y: auto;
  height: calc(100vh - 200px);
}

.stats-card {
  background: $bg-tertiary;
  border: 1px solid $border-primary;
}

.risk-stats {
  display: flex;
  gap: $spacing-xl;
  flex-wrap: wrap;
}

.stat-item {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  padding: $spacing-md $spacing-lg;
  background: $bg-overlay;
  border-radius: $radius-md;
  border: 1px solid $border-primary;

  &.high {
    border-color: rgba($color-error, 0.3);
    background: rgba($color-error, 0.1);
  }

  &.medium {
    border-color: rgba($color-warning, 0.3);
    background: rgba($color-warning, 0.1);
  }

  &.low {
    border-color: rgba($color-info, 0.3);
    background: rgba($color-info, 0.1);
  }

  &.total {
    border-color: rgba($color-success, 0.3);
    background: rgba($color-success, 0.1);
  }
}

.stat-count {
  font-size: 20px;
  font-weight: 700;
  color: $text-primary;
  font-family: $font-code;
}

.stat-label {
  font-size: 12px;
  color: $text-secondary;
}

.risk-card {
  background: $bg-tertiary;
  border: 1px solid $border-primary;
}

.high-risk-card {
  border-color: rgba($color-error, 0.3);
}

.medium-risk-card {
  border-color: rgba($color-warning, 0.3);
}

.low-risk-card {
  border-color: rgba($color-info, 0.3);
}

.card-header {
  display: flex;
  align-items: center;
  gap: $spacing-sm;
  font-weight: 600;
}

.risk-content {
  display: flex;
  flex-direction: column;
  gap: $spacing-lg;
}

.location {
  display: flex;
  align-items: center;
  gap: $spacing-xs;
  font-family: $font-code;
  font-size: 12px;
}

.risk-description {
  margin-top: $spacing-md;
}

.risk-suggestion {
  background: $bg-overlay;
  padding: $spacing-lg;
  border-radius: $radius-md;
  border-left: 3px solid $color-primary;

  h4 {
    font-size: 13px;
    font-weight: 600;
    color: $color-primary;
    margin: 0 0 $spacing-sm 0;
  }
}

.empty-state {
  margin-top: $spacing-2xl;
}
</style>
