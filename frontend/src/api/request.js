import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

/**
 * 模块名称：Axios HTTP 请求封装
 * 模块功能：统一附加 JWT 令牌、处理响应状态码及错误提示
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('med_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res.code !== 200) {
      ElMessage.error(res.message || '请求失败')
      return Promise.reject(new Error(res.message || 'Error'))
    }
    return res
  },
  (error) => {
    if (error.response && error.response.status === 401) {
      localStorage.removeItem('med_token')
      localStorage.removeItem('med_user')
      if (router.currentRoute.value.path !== '/login') {
        router.push('/login')
      }
      ElMessage.warning(error.response?.data?.message || '登录状态已失效，请重新登录')
    } else {
      ElMessage.error(error.response?.data?.message || error.message || '网络异常')
    }
    return Promise.reject(error)
  }
)

export default request
