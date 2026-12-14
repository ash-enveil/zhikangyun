import service from './service'

/**
 * 所有接口集中在这里定义。
 *
 * 好处：接口路径变了只改这一个文件，不用满项目搜；
 * 而且页面里写 api.getEmployees() 比写 service.get('/api/employee/page') 可读性好得多。
 */

// ============ 公共 ============

/** 获取验证码：返回 {tiger: {base64, code}}，code 是临时 Token */
export const getCaptcha = () => service.get('/api/common/captcha')

/** 登录 */
export const login = (data) => service.post('/api/common/login', data)

/** 系统健康检查（含 AI 服务状态） */
export const getHealth = () => service.get('/api/common/health')

// ============ 首页看板 ============

export const getDashboard = () => service.get('/api/dashboard/overview')

// ============ 员工 ============

export const getEmployeePage = (params) => service.get('/api/employee/page', { params })
export const getEmployeeList = () => service.get('/api/employee/list')
export const getEmployeeDetail = (id) => service.get(`/api/employee/${id}`)
export const addEmployee = (data) => service.post('/api/employee', data)
export const updateEmployee = (data) => service.put('/api/employee', data)
export const deleteEmployee = (id) => service.delete(`/api/employee/${id}`)

// ============ 套餐 ============

export const getPackagePage = (params) => service.get('/api/package/page', { params })
export const getPackageList = () => service.get('/api/package/list')
export const getPackageDetail = (id) => service.get(`/api/package/${id}`)
export const addPackage = (data) => service.post('/api/package', data)
export const updatePackage = (data) => service.put('/api/package', data)
export const deletePackage = (id) => service.delete(`/api/package/${id}`)

// ============ 体检项目字典 ============

export const getItemList = (params) => service.get('/api/item/list', { params })
export const getItemCategories = () => service.get('/api/item/categories')

// ============ 预约 ============

export const getOrderPage = (params) => service.get('/api/order/page', { params })
export const getOrderList = () => service.get('/api/order/list')
export const addOrder = (data) => service.post('/api/order', data)
export const updateOrder = (data) => service.put('/api/order', data)
export const cancelOrder = (id) => service.put(`/api/order/cancel/${id}`)
export const deleteOrder = (id) => service.delete(`/api/order/${id}`)
export const updateOrderStatus = (id, status) => service.put(`/api/order/${id}/status`, { status })

// ============ 报告 ============

export const getReportPage = (params) => service.get('/api/report/page', { params })
export const getReportList = () => service.get('/api/report/list')
export const getReportDetail = (id) => service.get(`/api/report/${id}`)
export const getReportAbnormal = (id) => service.get(`/api/report/${id}/abnormal`)
export const createReport = (data) => service.post('/api/report', data)

/** 从 CSV 文件批量导入报告（FormData 上传） */
export const importReports = (formData) => service.post('/api/report/import', formData)

/** 导出报告 CSV（带 token 直接下载，返回带 token 的下载地址） */
export const reportExportUrl = (params = {}) => {
  const token = localStorage.getItem('token') || ''
  const qs = new URLSearchParams({ token })
  if (params.totalStatus) qs.set('totalStatus', params.totalStatus)
  return `/api/report/export?${qs.toString()}`
}

// ============ AI 能力（核心亮点） ============

/** 智能套餐推荐：传 {empId} 或 {age, gender, workType, remark} */
export const aiRecommend = (data) => service.post('/api/ai/recommend', data)

/** 报告白话解读：传 {reportId, forceRefresh} */
export const aiInterpret = (data) => service.post('/api/ai/interpret', data)

/** AI 服务状态 */
export const aiHealth = () => service.get('/api/ai/health')
