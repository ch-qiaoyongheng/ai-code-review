import request from '@/utils/request'

/**
 * 从 GitHub 仓库读取 JSON 文件
 * @param {string} owner - 仓库所有者
 * @param {string} repo - 仓库名称
 * @param {string} path - 文件路径
 * @returns {Promise} 文件内容
 */
export const getGitHubFileContent = async (owner, repo, path) => {
  try {
    const url = `https://api.github.com/repos/${owner}/${repo}/contents/${path}`
    console.log('请求 GitHub API:', url)

    const response = await fetch(url, {
      headers: {
        'Accept': 'application/vnd.github.v3+json'
      }
    })

    console.log('GitHub API 响应状态:', response.status)

    if (!response.ok) {
      const errorText = await response.text()
      console.error('GitHub API 错误响应:', errorText)
      throw new Error(`GitHub API error: ${response.status} - ${errorText}`)
    }

    const data = await response.json()
    console.log('GitHub API 返回数据:', data)

    // GitHub API 返回 base64 编码的内容
    const content = atob(data.content)
    console.log('解码后的内容长度:', content.length)

    return JSON.parse(content)
  } catch (error) {
    console.error('读取 GitHub 文件失败:', error.message)
    throw error
  }
}

/**
 * 获取仓库的 PR 列表
 * @param {string} repoUrl - 仓库地址
 * @returns {Promise} PR 列表
 */
export const getPullRequests = (repoUrl) => {
  return request({
    url: '/prs',
    method: 'get',
    params: { repoUrl }
  })
}

/**
 * 获取 PR 详情
 * @param {string} repoUrl - 仓库地址
 * @param {number} prNumber - PR 编号
 * @returns {Promise} PR 详情
 */
export const getPRDetails = (repoUrl, prNumber) => {
  return request({
    url: '/pr/details',
    method: 'get',
    params: { repoUrl, prNumber }
  })
}

/**
 * 获取 PR 的代码变更
 * @param {string} repoUrl - 仓库地址
 * @param {number} prNumber - PR 编号
 * @returns {Promise} 代码变更数据
 */
export const getPRChanges = (repoUrl, prNumber) => {
  return request({
    url: '/pr/changes',
    method: 'get',
    params: { repoUrl, prNumber }
  })
}

/**
 * 开始代码评审
 * @param {object} data - 评审参数
 * @param {string} data.repoUrl - 仓库地址
 * @param {number} data.prNumber - PR 编号
 * @returns {Promise} 评审任务 ID
 */
export const startReview = (data) => {
  return request({
    url: '/review/start',
    method: 'post',
    data
  })
}

/**
 * 获取评审状态
 * @param {string} taskId - 任务 ID
 * @returns {Promise} 评审状态
 */
export const getReviewStatus = (taskId) => {
  return request({
    url: '/review/status',
    method: 'post',
    data: { taskId }
  })
}

/**
 * 获取评审结果
 * @param {string} taskId - 任务 ID
 * @returns {Promise} 评审结果
 */
export const getReviewResult = (taskId) => {
  return request({
    url: '/review/result',
    method: 'post',
    data: { taskId }
  })
}

/**
 * 查询 PR 的评审历史记录
 * @param {string} repoUrl - 仓库地址
 * @param {number} prNumber - PR 编号
 * @returns {Promise} 历史记录
 */
export const getReviewHistory = (repoUrl, prNumber) => {
  return request({
    url: '/review/history',
    method: 'post',
    data: { repoUrl, prNumber }
  })
}

/**
 * 从日志仓库查询 PR 的评审历史记录
 * @param {string} repoUrl - 仓库地址
 * @param {number} prNumber - PR 编号
 * @returns {Promise} 历史记录
 */
export const getHistoryFromLog = (repoUrl, prNumber) => {
  return request({
    url: '/review/history-from-log',
    method: 'post',
    data: { repoUrl, prNumber }
  })
}

/**
 * 获取服务状态
 * @returns {Promise} 服务状态
 */
export const getServerStatus = () => {
  return request({
    url: '/status',
    method: 'get'
  })
}

/**
 * 获取所有任务
 * @returns {Promise} 任务列表
 */
export const getAllTasks = () => {
  return request({
    url: '/tasks',
    method: 'get'
  })
}

/**
 * 查询仓库列表
 * @returns {Promise} 仓库列表
 */
export const getRepoList = () => {
  return request({
    url: '/repo/list',
    method: 'get'
  })
}

/**
 * 添加仓库
 * @param {string} repoUrl - 仓库地址
 * @returns {Promise} 添加结果
 */
export const addRepo = (repoUrl) => {
  return request({
    url: '/repo/add',
    method: 'post',
    data: { repoUrl }
  })
}

/**
 * 删除仓库
 * @param {number} id - 仓库 ID
 * @returns {Promise} 删除结果
 */
export const deleteRepo = (id) => {
  return request({
    url: `/repo/delete/${id}`,
    method: 'delete'
  })
}
