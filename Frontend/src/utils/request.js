import axios from 'axios'
import { useMessage } from 'naive-ui'

// 创建 axios 实例
const request = axios.create({
  baseURL: '/api',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json'
  }
})

// 请求拦截器
request.interceptors.request.use(
  (config) => {
    // 在发送请求之前做些什么
    return config
  },
  (error) => {
    // 对请求错误做些什么
    return Promise.reject(error)
  }
)

// 响应拦截器
request.interceptors.response.use(
  (response) => {
    // 对响应数据做点什么
    const { data } = response
    return data
  },
  (error) => {
    // 对响应错误做点什么
    const message = useMessage()

    if (error.response) {
      switch (error.response.status) {
        case 400:
          message.error('请求参数错误')
          break
        case 401:
          message.error('未授权，请重新登录')
          break
        case 403:
          message.error('拒绝访问')
          break
        case 404:
          message.error('请求地址不存在')
          break
        case 500:
          message.error('服务器内部错误')
          break
        default:
          message.error(`连接错误 ${error.response.status}`)
      }
    } else if (error.code === 'ECONNABORTED') {
      message.error('请求超时，请重试')
    } else if (error.message.includes('Network Error')) {
      message.error('网络连接异常')
    } else {
      message.error('未知错误')
    }

    return Promise.reject(error)
  }
)

export default request
