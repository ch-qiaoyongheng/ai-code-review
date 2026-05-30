import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getPullRequests, startReview, getReviewStatus, getReviewResult } from '@/api'
import { setStorage, getStorage, saveHistory, getHistory } from '@/utils/storage'

export const useReviewStore = defineStore('review', () => {
  // 状态
  const repoUrl = ref(getStorage('repoUrl', ''))
  const prNumber = ref(getStorage('prNumber', null))
  const pullRequests = ref([])
  const loading = ref(false)
  const error = ref(null)
  const taskId = ref(null)
  const reviewStatus = ref(null)
  const reviewResult = ref(null)
  const history = ref(getHistory('reviewHistory'))
  const progress = ref(0)
  const currentFile = ref('')

  // 计算属性
  const isAnalyzing = computed(() => loading.value && reviewStatus.value !== 'completed')
  const hasResult = computed(() => reviewResult.value !== null)
  const selectedPR = computed(() => {
    if (!prNumber.value) return null
    return pullRequests.value.find((pr) => pr.number === prNumber.value)
  })

  // 保存配置
  const saveConfig = () => {
    setStorage('repoUrl', repoUrl.value)
    setStorage('prNumber', prNumber.value)
  }

  // 加载 PR 列表
  const loadPullRequests = async () => {
    if (!repoUrl.value) return

    loading.value = true
    error.value = null

    try {
      const result = await getPullRequests(repoUrl.value)
      pullRequests.value = result.data || []
    } catch (err) {
      error.value = err.message || '加载 PR 列表失败'
      pullRequests.value = []
    } finally {
      loading.value = false
    }
  }

  // 开始审查
  const startReviewProcess = async () => {
    if (!repoUrl.value || !prNumber.value) {
      error.value = '请填写仓库地址和选择 PR'
      return
    }

    loading.value = true
    error.value = null
    reviewStatus.value = 'pending'
    reviewResult.value = null
    progress.value = 0
    currentFile.value = ''

    try {
      const result = await startReview({
        repoUrl: repoUrl.value,
        prNumber: prNumber.value
      })

      taskId.value = result.data.taskId
      saveConfig()

      // 保存到历史记录
      const historyRecord = {
        id: taskId.value,
        repoUrl: repoUrl.value,
        prNumber: prNumber.value,
        prTitle: selectedPR.value?.title || '',
        startTime: Date.now(),
        status: 'pending'
      }
      saveHistory('reviewHistory', historyRecord)
      history.value = getHistory('reviewHistory')

      // 开始轮询状态
      pollReviewStatus()
    } catch (err) {
      error.value = err.message || '启动审查失败'
      loading.value = false
      reviewStatus.value = 'failed'
    }
  }

  // 轮询审查状态
  const pollReviewStatus = async () => {
    if (!taskId.value) return

    const poll = async () => {
      try {
        const statusResult = await getReviewStatus(taskId.value)
        reviewStatus.value = statusResult.data.status
        progress.value = statusResult.data.progress || 0
        currentFile.value = statusResult.data.currentFile || ''

        if (statusResult.data.status === 'completed') {
          // 获取审查结果
          const resultData = await getReviewResult(taskId.value)
          reviewResult.value = resultData.data
          loading.value = false

          // 更新历史记录状态
          const historyList = getHistory('reviewHistory')
          const updatedHistory = historyList.map((item) => {
            if (item.id === taskId.value) {
              return { ...item, status: 'completed', endTime: Date.now() }
            }
            return item
          })
          setStorage('reviewHistory', updatedHistory)
          history.value = updatedHistory
        } else if (statusResult.data.status === 'failed') {
          error.value = statusResult.data.error || '审查失败'
          loading.value = false

          // 更新历史记录状态
          const historyList = getHistory('reviewHistory')
          const updatedHistory = historyList.map((item) => {
            if (item.id === taskId.value) {
              return { ...item, status: 'failed', endTime: Date.now() }
            }
            return item
          })
          setStorage('reviewHistory', updatedHistory)
          history.value = updatedHistory
        } else {
          // 继续轮询
          setTimeout(poll, 2000)
        }
      } catch (err) {
        error.value = err.message || '获取状态失败'
        loading.value = false
      }
    }

    poll()
  }

  // 从历史记录加载结果
  const loadFromHistory = async (historyItem) => {
    if (historyItem.status === 'completed') {
      repoUrl.value = historyItem.repoUrl
      prNumber.value = historyItem.prNumber
      taskId.value = historyItem.id

      try {
        const resultData = await getReviewResult(historyItem.id)
        reviewResult.value = resultData.data
      } catch (err) {
        error.value = '加载历史结果失败'
      }
    }
  }

  // 重置状态
  const reset = () => {
    loading.value = false
    error.value = null
    taskId.value = null
    reviewStatus.value = null
    reviewResult.value = null
    progress.value = 0
    currentFile.value = ''
  }

  // 清除历史记录
  const clearHistory = () => {
    setStorage('reviewHistory', [])
    history.value = []
  }

  return {
    // 状态
    repoUrl,
    prNumber,
    pullRequests,
    loading,
    error,
    taskId,
    reviewStatus,
    reviewResult,
    history,
    progress,
    currentFile,

    // 计算属性
    isAnalyzing,
    hasResult,
    selectedPR,

    // 方法
    saveConfig,
    loadPullRequests,
    startReviewProcess,
    loadFromHistory,
    reset,
    clearHistory
  }
})
