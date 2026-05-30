/**
 * 本地存储工具类
 * 用于保存和读取配置信息
 */

const STORAGE_PREFIX = 'ai_code_review_'

/**
 * 设置本地存储
 * @param {string} key - 存储键名
 * @param {*} value - 存储值
 */
export const setStorage = (key, value) => {
  try {
    const serializedValue = JSON.stringify(value)
    localStorage.setItem(`${STORAGE_PREFIX}${key}`, serializedValue)
  } catch (error) {
    console.error('Error setting localStorage:', error)
  }
}

/**
 * 获取本地存储
 * @param {string} key - 存储键名
 * @param {*} defaultValue - 默认值
 * @returns {*} 存储的值
 */
export const getStorage = (key, defaultValue = null) => {
  try {
    const serializedValue = localStorage.getItem(`${STORAGE_PREFIX}${key}`)
    if (serializedValue === null) {
      return defaultValue
    }
    return JSON.parse(serializedValue)
  } catch (error) {
    console.error('Error getting localStorage:', error)
    return defaultValue
  }
}

/**
 * 删除本地存储
 * @param {string} key - 存储键名
 */
export const removeStorage = (key) => {
  try {
    localStorage.removeItem(`${STORAGE_PREFIX}${key}`)
  } catch (error) {
    console.error('Error removing localStorage:', error)
  }
}

/**
 * 清空所有本地存储
 */
export const clearStorage = () => {
  try {
    const keys = Object.keys(localStorage)
    keys.forEach((key) => {
      if (key.startsWith(STORAGE_PREFIX)) {
        localStorage.removeItem(key)
      }
    })
  } catch (error) {
    console.error('Error clearing localStorage:', error)
  }
}

/**
 * 保存历史记录
 * @param {string} key - 存储键名
 * @param {*} record - 记录
 * @param {number} maxCount - 最大记录数
 */
export const saveHistory = (key, record, maxCount = 10) => {
  const history = getStorage(key, [])
  const newHistory = [record, ...history.filter((item) => item.id !== record.id)]
  if (newHistory.length > maxCount) {
    newHistory.pop()
  }
  setStorage(key, newHistory)
}

/**
 * 获取历史记录
 * @param {string} key - 存储键名
 * @returns {Array} 历史记录
 */
export const getHistory = (key) => {
  return getStorage(key, [])
}
