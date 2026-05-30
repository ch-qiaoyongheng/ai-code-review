import request from '@/utils/request'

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
 * 开始代码审查
 * @param {object} data - 审查参数
 * @param {string} data.repoUrl - 仓库地址
 * @param {number} data.prNumber - PR 编号
 * @returns {Promise} 审查任务 ID
 */
export const startReview = (data) => {
  return request({
    url: '/review/start',
    method: 'post',
    data
  })
}

/**
 * 获取审查状态
 * @param {string} taskId - 任务 ID
 * @returns {Promise} 审查状态
 */
export const getReviewStatus = (taskId) => {
  return request({
    url: '/review/status',
    method: 'post',
    data: { taskId }
  })
}

/**
 * 获取审查结果
 * @param {string} taskId - 任务 ID
 * @returns {Promise} 审查结果
 */
export const getReviewResult = (taskId) => {
  return request({
    url: '/review/result',
    method: 'post',
    data: { taskId }
  })
}

/**
 * 查询 PR 的审查历史记录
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
