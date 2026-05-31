import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getPullRequests, getPRDetails, getPRChanges, startReview, getReviewStatus, getReviewResult, getReviewHistory, getRepoList, addRepo, deleteRepo, getGitHubFileContent } from '@/api'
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
  const currentStatusText = ref('')
  const repoList = ref([])
  const codeChanges = ref(null)
  const codeChangesLoading = ref(false)
  const codeChangesError = ref(null)

  // 三阶段进度状态
  const changeSummaryProgress = ref(0)
  const riskAnalysisProgress = ref(0)
  const improvementSuggestionsProgress = ref(0)
  const changeSummaryText = ref('')
  const riskAnalysisText = ref('')
  const improvementSuggestionsText = ref('')

  let progressTimer = null
  const wechatConfig = ref(getStorage('wechatConfig', {
    appId: 'wx57683ec896c40e71',
    secret: '975acfc460a96eaaabaf03b45ba2c3da',
    templateId: 'RRK7Jh1jF5iN5dlVfk-WqXQORVsbqumsQEabQhGaIws',
    openId: 'oia6s2BIDhd78JioVHzCNwzMspl0'
  }))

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

  // 从 GitHub 仓库读取 JSON 结果
  const loadFromGitHub = async (jsonUrl) => {
    try {
      console.log('尝试从 GitHub 读取 JSON:', jsonUrl)

      // 解析 GitHub URL
      // 格式: https://github.com/Qiao0019/openAI-code-review-log/blob/main/2026-05-31/h04TrGvdm71x.json
      const urlParts = jsonUrl.replace('https://github.com/', '').split('/')
      if (urlParts.length < 5) {
        console.error('URL 格式不正确，parts 数量不足:', urlParts.length)
        throw new Error('Invalid GitHub URL')
      }

      const owner = urlParts[0]
      const repo = urlParts[1]
      const path = urlParts.slice(4).join('/') // 去掉 blob/main 部分

      console.log('解析结果:', { owner, repo, path })

      const jsonData = await getGitHubFileContent(owner, repo, path)
      console.log('从 GitHub 读取 JSON 成功:', jsonData)
      return jsonData
    } catch (err) {
      console.error('从 GitHub 读取 JSON 失败:', err.message)
      return null
    }
  }

  // 检查 PR 是否有历史评审记录
  const checkAndLoadHistory = async () => {
    if (!repoUrl.value || !prNumber.value) return false

    try {
      // 从后端查询历史记录
      const historyResult = await getReviewHistory(repoUrl.value, prNumber.value)
      const historyData = historyResult.data

      if (historyData.hasHistory && historyData.taskId) {
        // 有历史记录，加载结果
        taskId.value = historyData.taskId
        const resultData = await getReviewResult(historyData.taskId)
        if (resultData.code === 200) {
          reviewResult.value = resultData.data
          reviewStatus.value = 'completed'

          // 如果有 jsonUrl，尝试从 GitHub 读取最新结果
          if (resultData.data.jsonUrl) {
            const githubData = await loadFromGitHub(resultData.data.jsonUrl)
            if (githubData) {
              reviewResult.value = githubData
            }
          }

          return true
        }
      }
    } catch (err) {
      console.log('查询历史记录失败:', err)
    }

    // 没有历史记录，清除当前结果
    taskId.value = null
    reviewResult.value = null
    reviewStatus.value = null
    error.value = null

    return false
  }

  // 启动进度动画（三阶段独立进度）
  const startProgressAnimation = () => {
    // 清除之前的定时器
    if (progressTimer) {
      clearInterval(progressTimer)
    }

    // 重置三阶段进度
    changeSummaryProgress.value = 0
    riskAnalysisProgress.value = 0
    improvementSuggestionsProgress.value = 0
    changeSummaryText.value = '正在进行变更总结...'
    riskAnalysisText.value = '等待中'
    improvementSuggestionsText.value = '等待中'

    // 当前阶段：0=变更总结，1=风险分析，2=改进建议
    let currentStage = 0
    let stageProgress = 0

    // 每个阶段时长 80 秒，总共 240 秒（4 分钟）
    // 每个阶段 33 步，每步间隔约 2424ms
    const stageDuration = 80000 // 80 秒
    const stepsPerStage = 33
    const interval = stageDuration / stepsPerStage

    progressTimer = setInterval(() => {
      stageProgress++

      if (currentStage === 0) {
        // 变更总结阶段
        changeSummaryProgress.value = Math.min(stageProgress * 3, 99)
        if (stageProgress >= stepsPerStage) {
          currentStage = 1
          stageProgress = 0
          changeSummaryProgress.value = 100
          changeSummaryText.value = '已完成'
          riskAnalysisText.value = '正在进行风险分析...'
        }
      } else if (currentStage === 1) {
        // 风险分析阶段
        riskAnalysisProgress.value = Math.min(stageProgress * 3, 99)
        if (stageProgress >= stepsPerStage) {
          currentStage = 2
          stageProgress = 0
          riskAnalysisProgress.value = 100
          riskAnalysisText.value = '已完成'
          improvementSuggestionsText.value = '正在生成改进建议...'
        }
      } else if (currentStage === 2) {
        // 改进建议阶段
        improvementSuggestionsProgress.value = Math.min(stageProgress * 3, 99)
        if (stageProgress >= stepsPerStage) {
          improvementSuggestionsProgress.value = 100
          improvementSuggestionsText.value = '已完成'
          clearInterval(progressTimer)
        }
      }
    }, interval)
  }

  // 停止进度动画
  const stopProgressAnimation = () => {
    if (progressTimer) {
      clearInterval(progressTimer)
      progressTimer = null
    }
  }

  // 开始评审
  const startReviewProcess = async () => {
    if (!repoUrl.value || !prNumber.value) {
      error.value = '请填写仓库地址和选择 PR'
      return
    }

    // 先检查是否有历史记录
    const hasHistory = await checkAndLoadHistory()
    if (hasHistory) return

    // 没有历史记录，开始新的评审
    loading.value = true
    error.value = null
    reviewStatus.value = 'pending'
    reviewResult.value = null
    progress.value = 0
    currentFile.value = ''
    currentStatusText.value = ''

    // 启动进度动画
    startProgressAnimation()

    // 同时加载代码变更（不阻塞 AI 评审）
    loadCodeChanges()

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
      error.value = err.message || '启动评审失败'
      loading.value = false
      reviewStatus.value = 'failed'
    }
  }

  // 轮询评审状态
  const pollReviewStatus = async () => {
    if (!taskId.value) return

    const poll = async () => {
      try {
        const statusResult = await getReviewStatus(taskId.value)
        const taskData = statusResult.data

        if (!taskData) {
          error.value = statusResult.message || '任务不存在'
          loading.value = false
          stopProgressAnimation()
          return
        }

        reviewStatus.value = taskData.status?.toLowerCase() || 'running'

        if (taskData.status === 'COMPLETED') {
          // 停止进度动画，设置为 100%
          stopProgressAnimation()
          progress.value = 100
          currentStatusText.value = '分析完成'

          // 获取评审结果
          const resultData = await getReviewResult(taskId.value)
          reviewResult.value = resultData.data
          loading.value = false

          // 更新历史记录状态
          updateHistoryStatus(taskId.value, 'completed')
        } else if (taskData.status === 'FAILED') {
          // 停止进度动画
          stopProgressAnimation()
          error.value = taskData.error || '评审失败'
          loading.value = false

          // 更新历史记录状态
          updateHistoryStatus(taskId.value, 'failed')
        } else {
          // 继续轮询
          setTimeout(poll, 2000)
        }
      } catch (err) {
        error.value = err.message || '获取状态失败'
        loading.value = false
        stopProgressAnimation()
      }
    }

    poll()
  }

  // 更新历史记录状态
  const updateHistoryStatus = (taskId, status) => {
    const historyList = getHistory('reviewHistory')
    const updatedHistory = historyList.map((item) => {
      if (item.id === taskId) {
        return { ...item, status, endTime: Date.now() }
      }
      return item
    })
    setStorage('reviewHistory', updatedHistory)
    history.value = updatedHistory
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

        // 如果有 jsonUrl，尝试从 GitHub 读取最新结果
        if (resultData.data.jsonUrl) {
          const githubData = await loadFromGitHub(resultData.data.jsonUrl)
          if (githubData) {
            reviewResult.value = githubData
          }
        }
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
    currentStatusText.value = ''
    codeChanges.value = null
    codeChangesLoading.value = false
    codeChangesError.value = null
    changeSummaryProgress.value = 0
    riskAnalysisProgress.value = 0
    improvementSuggestionsProgress.value = 0
    changeSummaryText.value = ''
    riskAnalysisText.value = ''
    improvementSuggestionsText.value = ''
    stopProgressAnimation()
  }

  // 清除历史记录
  const clearHistory = () => {
    setStorage('reviewHistory', [])
    history.value = []
  }

  // 加载仓库列表
  const loadRepoList = async () => {
    try {
      const result = await getRepoList()
      if (result.code === 200) {
        repoList.value = result.data || []
      }
    } catch (err) {
      console.log('加载仓库列表失败:', err)
    }
  }

  // 添加仓库
  const addNewRepo = async (url) => {
    try {
      const result = await addRepo(url)
      if (result.code === 200) {
        // 重新加载仓库列表
        await loadRepoList()
        return result.data
      }
      throw new Error(result.message || '添加失败')
    } catch (err) {
      throw err
    }
  }

  // 保存微信公众号配置
  const saveWechatConfig = (config) => {
    wechatConfig.value = config
    setStorage('wechatConfig', config)
  }

  // 加载代码变更
  const loadCodeChanges = async () => {
    if (!repoUrl.value || !prNumber.value) return

    codeChangesLoading.value = true
    codeChangesError.value = null

    try {
      const result = await getPRChanges(repoUrl.value, prNumber.value)
      if (result.code === 200) {
        codeChanges.value = result.data
      } else {
        codeChangesError.value = result.message || '获取代码变更失败'
      }
    } catch (err) {
      codeChangesError.value = err.message || '获取代码变更失败'
    } finally {
      codeChangesLoading.value = false
    }
  }

  // 删除仓库
  const removeRepo = async (id) => {
    try {
      const result = await deleteRepo(id)
      if (result.code === 200) {
        // 重新加载仓库列表
        await loadRepoList()
        return true
      }
      throw new Error(result.message || '删除失败')
    } catch (err) {
      throw err
    }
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
    currentStatusText,
    repoList,
    wechatConfig,
    codeChanges,
    codeChangesLoading,
    codeChangesError,

    // 三阶段进度状态
    changeSummaryProgress,
    riskAnalysisProgress,
    improvementSuggestionsProgress,
    changeSummaryText,
    riskAnalysisText,
    improvementSuggestionsText,

    // 计算属性
    isAnalyzing,
    hasResult,
    selectedPR,

    // 方法
    saveConfig,
    loadPullRequests,
    startReviewProcess,
    checkAndLoadHistory,
    loadFromHistory,
    loadFromGitHub,
    reset,
    clearHistory,
    loadRepoList,
    addNewRepo,
    removeRepo,
    saveWechatConfig,
    loadCodeChanges
  }
})
