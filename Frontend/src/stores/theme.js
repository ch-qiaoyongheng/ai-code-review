import { defineStore } from 'pinia'
import { ref, watch } from 'vue'
import { getStorage, setStorage } from '@/utils/storage'

export const useThemeStore = defineStore('theme', () => {
  // 主题状态：dark 或 light
  const isDark = ref(getStorage('theme', 'dark') === 'dark')

  // 切换主题
  const toggleTheme = () => {
    isDark.value = !isDark.value
  }

  // 设置主题
  const setTheme = (theme) => {
    isDark.value = theme === 'dark'
  }

  // 监听主题变化，保存到本地存储
  watch(isDark, (newValue) => {
    setStorage('theme', newValue ? 'dark' : 'light')
    // 更新 HTML 类名
    document.documentElement.classList.toggle('dark', newValue)
    document.documentElement.classList.toggle('light', !newValue)
  })

  // 初始化主题
  const initTheme = () => {
    document.documentElement.classList.toggle('dark', isDark.value)
    document.documentElement.classList.toggle('light', !isDark.value)
  }

  return {
    isDark,
    toggleTheme,
    setTheme,
    initTheme
  }
})
