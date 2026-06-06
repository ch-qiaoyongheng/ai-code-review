import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { getPullRequests, getPRDetails, getPRChanges, startReview, getReviewStatus, getReviewResult, getReviewHistory, getHistoryFromLog, getRepoList, addRepo, deleteRepo, getGitHubFileContent, getWechatConfig, saveWechatConfigToServer } from '@/api'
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

      if (!jsonUrl || !jsonUrl.startsWith('https://github.com/')) {
        console.error('URL 不是有效的 GitHub 地址:', jsonUrl)
        return null
      }

      // 用 URL 对象解析，更健壮
      // 格式: https://github.com/Qiao0019/openAI-code-review-log/blob/main/2026-06-02/xxx.json
      const urlObj = new URL(jsonUrl)
      const pathParts = urlObj.pathname.split('/').filter(Boolean)
      // pathParts = ['Qiao0019', 'openAI-code-review-log', 'blob', 'main', '2026-06-02', 'xxx.json']

      if (pathParts.length < 5) {
        console.error('URL 路径格式不正确:', pathParts)
        return null
      }

      const owner = pathParts[0]
      const repo = pathParts[1]
      const path = pathParts.slice(4).join('/') // 跳过 blob 和 branch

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
      // 先从后端查询历史记录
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

      // 后端没有记录，直接从 GitHub 读取 review-index.json
      console.log('后端没有历史记录，直接从 GitHub 日志仓库查询...')
      const indexData = await getGitHubFileContent('Qiao0019', 'openAI-code-review-log', 'review-index.json')
      console.log('索引数据条数:', indexData?.length)
      console.log('查询条件 - repoUrl:', repoUrl.value, 'prNumber:', prNumber.value, 'prNumber类型:', typeof prNumber.value)

      if (Array.isArray(indexData)) {
        // 找到所有匹配的记录，优先选择有 jsonUrl 的
        const entries = indexData.filter(item =>
          item.repoUrl === repoUrl.value && item.prNumber === Number(prNumber.value)
        )

        // 优先选择有 jsonUrl 的记录
        const entry = entries.find(item => item.jsonUrl) || entries[0]

        console.log('匹配到', entries.length, '条记录，使用:', entry)

        if (entry) {
          // 优先用 jsonUrl，没有则用 logUrl 推导
          const jsonUrl = entry.jsonUrl || (entry.logUrl ? entry.logUrl.replace('.md', '.json') : null)

          if (jsonUrl && jsonUrl.startsWith('https://github.com/')) {
            console.log('从 GitHub 索引找到历史记录，jsonUrl:', jsonUrl)
            const githubData = await loadFromGitHub(jsonUrl)
            if (githubData) {
              reviewResult.value = githubData
              reviewStatus.value = 'completed'
              return true
            }
          } else {
            console.log('索引记录缺少有效的 jsonUrl:', entry)
          }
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

  // 启动进度动画（三段式，匹配实际 API 耗时）
  const startProgressAnimation = () => {
    if (progressTimer) {
      clearInterval(progressTimer)
    }

    // 三段配置：每段 33%，不同速度
    const segments = [
      { end: 33,  duration: 7000,  text: '正在进行变更总结' },
      { end: 66,  duration: 14000, text: '正在进行风险分析' },
      { end: 100, duration: 17000, text: '正在生成改进建议' }
    ]

    let currentSegment = 0
    let segStart = 0
    let segStartTime = Date.now()
    progress.value = 0
    currentStatusText.value = segments[0].text

    progressTimer = setInterval(() => {
      if (currentSegment >= segments.length) {
        clearInterval(progressTimer)
        return
      }

      const seg = segments[currentSegment]
      const elapsed = Date.now() - segStartTime
      const ratio = Math.min(elapsed / seg.duration, 1)
      progress.value = Math.round(segStart + (seg.end - segStart) * ratio)

      if (progress.value >= seg.end) {
        currentSegment++
        if (currentSegment < segments.length) {
          segStart = seg.end
          segStartTime = Date.now()
          currentStatusText.value = segments[currentSegment].text
        }
      }
    }, 100)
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

    let retryCount = 0
    const maxRetries = 10 // 最多重试 10 次（约 20 秒）

    const poll = async () => {
      try {
        const statusResult = await getReviewStatus(taskId.value)

        // 如果返回 404（任务不存在）或 500（服务器错误），可能是任务还在初始化，继续重试
        if (statusResult.code === 404 || statusResult.code === 500) {
          retryCount++
          console.log(`任务状态查询返回 ${statusResult.code}，重试 ${retryCount}/${maxRetries}`)
          if (retryCount < maxRetries) {
            // 继续轮询，等待任务初始化
            setTimeout(poll, 2000)
            return
          } else {
            // 超过最大重试次数，才显示错误
            error.value = statusResult.message || '任务初始化超时，请重试'
            loading.value = false
            stopProgressAnimation()
            return
          }
        }

        const taskData = statusResult.data

        if (!taskData) {
          error.value = statusResult.message || '获取任务状态失败'
          loading.value = false
          stopProgressAnimation()
          return
        }

        // 重置重试计数器
        retryCount = 0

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
  const saveWechatConfig = async (config) => {
    wechatConfig.value = config
    setStorage('wechatConfig', config)
    // 同步到后端
    try {
      await saveWechatConfigToServer(config)
    } catch (err) {
      console.log('同步微信配置到后端失败:', err)
    }
  }

  // 从后端加载微信公众号配置
  const loadWechatConfig = async () => {
    try {
      const result = await getWechatConfig()
      if (result.code === 200 && result.data) {
        wechatConfig.value = result.data
        setStorage('wechatConfig', result.data)
      }
    } catch (err) {
      console.log('加载微信配置失败:', err)
    }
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
    loadWechatConfig,
    loadCodeChanges
  }
})
