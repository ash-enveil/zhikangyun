/**
 * 前端权限工具。
 *
 * 后端在登录时把角色（role）与关联员工 ID（empId）写进 userInfo（localStorage），
 * 这里统一从这里读取，供路由守卫、菜单过滤、按钮级显隐使用。
 *
 * 角色约定（与后端 Roles 保持一致）：
 *   ADMIN    系统管理员 —— 保留全部权限
 *   DOCTOR   医生       —— 只读预约、可维护套餐/报告，但不能动员工与预约
 *   EMPLOYEE 员工       —— 权限最低，只能围绕本人做预约相关操作
 */
import { ElMessage } from 'element-plus'

/** 读取当前登录用户信息 */
export function getUserInfo() {
  try {
    return JSON.parse(localStorage.getItem('userInfo') || '{}')
  } catch (e) {
    return {}
  }
}

/** 当前角色，未登录返回空串 */
export function getRole() {
  return getUserInfo().role || ''
}

/** 当前登录用户关联的员工 ID（管理员/医生可能没有） */
export function getEmpId() {
  const v = getUserInfo().empId
  return v === null || v === undefined || v === '' ? null : Number(v)
}

/** 是否拥有这些角色中的任意一个 */
export function hasRole(...roles) {
  return roles.includes(getRole())
}

export const isAdmin = () => hasRole('ADMIN')
export const isDoctor = () => hasRole('DOCTOR')
export const isEmployee = () => hasRole('EMPLOYEE')

/**
 * 按钮级权限点 -> 允许角色 映射表。
 * 权限点命名按「模块:动作」，例如 employee:add / order:delete / package:edit。
 */
const PERMISSIONS = {
  // 员工管理
  'employee:add': ['ADMIN'],
  'employee:edit': ['ADMIN'],
  'employee:delete': ['ADMIN'],
  // 体检套餐（员工禁止增删改，医生/管理员可维护）
  'package:add': ['ADMIN', 'DOCTOR'],
  'package:edit': ['ADMIN', 'DOCTOR'],
  'package:delete': ['ADMIN', 'DOCTOR'],
  // 体检预约（医生只读；员工仅本人）
  'order:add': ['ADMIN', 'EMPLOYEE'],
  'order:edit': ['ADMIN', 'EMPLOYEE'],
  'order:cancel': ['ADMIN', 'EMPLOYEE'],
  'order:delete': ['ADMIN', 'EMPLOYEE'],
  'order:status': ['ADMIN', 'DOCTOR'],
  // 体检报告录入
  'report:create': ['ADMIN', 'DOCTOR']
}

/** 判断当前角色是否拥有某权限点 */
export function can(permission) {
  const roles = PERMISSIONS[permission] || []
  return roles.includes(getRole())
}

/**
 * 按钮点击前的权限校验：无权限时弹出"权限不足"并返回 false（调用方据此中止操作）。
 * 有权限时返回 true，正常继续。
 */
export function checkPerm(permission) {
  if (can(permission)) return true
  ElMessage.warning('权限不足')
  return false
}

/**
 * 判断当前用户能否取消/删除某条预约单。
 *
 * 规则：管理员可操作任意单；员工仅能操作本人（empId 等于自己）的单；
 * 医生一律不能（走 can('order:cancel') 拦在前面）。
 */
export function canOperateOrder(row) {
  if (isAdmin()) return true
  if (isEmployee()) {
    const self = getEmpId()
    return self !== null && row && Number(row.empId) === self
  }
  return false
}
