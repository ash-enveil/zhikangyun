<template>
  <div class="layout">
    <!-- 左侧菜单 -->
    <aside class="sidebar" :class="{ collapsed: isCollapsed }">
      <div class="logo">
        <div class="logo-icon">
          <el-icon :size="22"><FirstAidKit /></el-icon>
        </div>
        <div v-show="!isCollapsed" class="logo-text">
          <div class="logo-title">智康云</div>
          <div class="logo-sub">企业健康管理平台</div>
        </div>
      </div>

      <el-menu
        :default-active="activeMenu"
        :collapse="isCollapsed"
        :collapse-transition="false"
        background-color="transparent"
        text-color="#bfcbd9"
        active-text-color="#ffffff"
        router
      >
        <el-menu-item
          v-for="item in menus"
          :key="item.path"
          :index="'/' + item.path"
        >
          <el-icon><component :is="item.meta.icon" /></el-icon>
          <template #title>
            <span>{{ item.meta.title }}</span>
            <el-tag
              v-if="item.meta.highlight"
              size="small"
              type="danger"
              effect="dark"
              class="ai-badge"
            >AI</el-tag>
          </template>
        </el-menu-item>
      </el-menu>

      <!-- 底部 AI 状态灯：答辩演示的关键细节 -->
      <div v-show="!isCollapsed" class="ai-status">
        <div class="status-dot" :class="aiOnline ? 'on' : 'off'"></div>
        <div class="status-text">
          <div class="status-title">{{ aiMode }}</div>
          <div class="status-hint">{{ aiOnline ? 'AI 微服务 8000' : '后端规则兜底' }}</div>
        </div>
      </div>
    </aside>

    <!-- 右侧主体 -->
    <div class="main-wrap">
      <header class="topbar">
        <div class="topbar-left">
          <el-button text @click="isCollapsed = !isCollapsed">
            <el-icon :size="18">
              <component :is="isCollapsed ? 'Expand' : 'Fold'" />
            </el-icon>
          </el-button>
          <el-breadcrumb separator="/">
            <el-breadcrumb-item :to="{ path: '/dashboard' }">首页</el-breadcrumb-item>
            <el-breadcrumb-item>{{ currentTitle }}</el-breadcrumb-item>
          </el-breadcrumb>
        </div>

        <div class="topbar-right">
          <el-dropdown @command="handleCommand">
            <span class="user-info">
              <el-avatar :size="30" class="avatar">
                {{ (userInfo.realName || 'U').charAt(0) }}
              </el-avatar>
              <span class="username">{{ userInfo.realName || userInfo.username }}</span>
              <el-tag size="small" :type="roleTagType" effect="plain">{{ roleLabel }}</el-tag>
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item disabled>
                  当前账号：{{ userInfo.username }}
                </el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </header>

      <main class="content">
        <router-view v-slot="{ Component }">
          <transition name="fade" mode="out-in">
            <component :is="Component" />
          </transition>
        </router-view>
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getHealth } from '../api'

const route = useRoute()
const router = useRouter()

const isCollapsed = ref(false)
const userInfo = ref({})
const aiOnline = ref(false)
const aiMode = ref('AI 服务检测中')

/** 从路由表里筛出要显示的菜单项（隐藏项 + 角色白名单过滤） */
const menus = computed(() => {
  const main = router.options.routes.find((r) => r.path === '/')
  return (main?.children || []).filter((c) => {
    if (c.meta?.hidden) return false
    if (c.meta?.roles && !c.meta.roles.includes(userInfo.value.role)) return false
    return true
  })
})

const activeMenu = computed(() => route.path)
const currentTitle = computed(() => route.meta?.title || '')

const roleLabel = computed(() => {
  const map = { ADMIN: '管理员', DOCTOR: '医生', EMPLOYEE: '员工' }
  return map[userInfo.value.role] || userInfo.value.role || '未知'
})

const roleTagType = computed(() => {
  const map = { ADMIN: 'danger', DOCTOR: 'warning', EMPLOYEE: 'info' }
  return map[userInfo.value.role] || 'info'
})

onMounted(async () => {
  const raw = localStorage.getItem('userInfo')
  userInfo.value = raw ? JSON.parse(raw) : {}

  // 探活 AI 服务，把真实状态显示在侧边栏
  try {
    const res = await getHealth()
    aiOnline.value = res.tag.aiServiceOnline === true
    aiMode.value = res.tag.mode || (aiOnline.value ? 'AI 服务在线' : '本地规则兜底')
  } catch (e) {
    aiOnline.value = false
    aiMode.value = 'AI 服务离线'
  }
})

const handleCommand = async (cmd) => {
  if (cmd !== 'logout') return
  try {
    await ElMessageBox.confirm('确定要退出登录吗？', '提示', {
      confirmButtonText: '退出',
      cancelButtonText: '取消',
      type: 'warning'
    })
    localStorage.removeItem('token')
    localStorage.removeItem('userInfo')
    ElMessage.success('已退出登录')
    router.push('/login')
  } catch (e) {
    // 用户点了取消，什么都不做
  }
}
</script>

<style scoped>
.layout {
  display: flex;
  height: 100vh;
  overflow: hidden;
}

/* ---------- 侧边栏 ---------- */
.sidebar {
  width: 220px;
  background: linear-gradient(180deg, #1f2d3d 0%, #16222e 100%);
  display: flex;
  flex-direction: column;
  transition: width 0.25s;
  flex-shrink: 0;
}

.sidebar.collapsed {
  width: 64px;
}

.logo {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 16px;
  border-bottom: 1px solid rgba(255, 255, 255, 0.08);
  flex-shrink: 0;
}

.logo-icon {
  width: 36px;
  height: 36px;
  border-radius: 10px;
  background: linear-gradient(135deg, #2b7de9, #56ccf2);
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  flex-shrink: 0;
}

.logo-title {
  color: #fff;
  font-size: 17px;
  font-weight: 700;
  letter-spacing: 1px;
  line-height: 1.2;
}

.logo-sub {
  color: #7a8b9e;
  font-size: 11px;
  white-space: nowrap;
}

.sidebar :deep(.el-menu) {
  border-right: none;
  flex: 1;
  overflow-y: auto;
  padding-top: 8px;
}

.sidebar :deep(.el-menu-item) {
  margin: 2px 8px;
  border-radius: 8px;
  height: 46px;
}

.sidebar :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.06) !important;
}

.sidebar :deep(.el-menu-item.is-active) {
  background: linear-gradient(90deg, #2b7de9, #4a9bff) !important;
  box-shadow: 0 4px 12px rgba(43, 125, 233, 0.35);
}

.ai-badge {
  margin-left: 6px;
  transform: scale(0.85);
}

/* AI 状态灯 */
.ai-status {
  margin: 12px;
  padding: 10px 12px;
  border-radius: 10px;
  background: rgba(255, 255, 255, 0.05);
  display: flex;
  align-items: center;
  gap: 10px;
}

.status-dot {
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.status-dot.on {
  background: #52c41a;
  box-shadow: 0 0 8px #52c41a;
  animation: pulse 2s infinite;
}

.status-dot.off {
  background: #faad14;
  box-shadow: 0 0 8px #faad14;
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.4; }
}

.status-title {
  color: #dfe6ee;
  font-size: 12px;
  font-weight: 600;
}

.status-hint {
  color: #7a8b9e;
  font-size: 10px;
  margin-top: 2px;
}

/* ---------- 主体 ---------- */
.main-wrap {
  flex: 1;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.topbar {
  height: 60px;
  background: #fff;
  border-bottom: 1px solid #e8eaec;
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 20px 0 8px;
  flex-shrink: 0;
  box-shadow: 0 1px 4px rgba(0, 21, 41, 0.06);
}

.topbar-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.user-info {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  outline: none;
}

.avatar {
  background: linear-gradient(135deg, #2b7de9, #56ccf2);
  font-weight: 600;
}

.username {
  font-size: 14px;
  color: #303133;
  font-weight: 500;
}

.content {
  flex: 1;
  overflow-y: auto;
  padding: 16px;
}

/* 路由切换动画 */
.fade-enter-active,
.fade-leave-active {
  transition: opacity 0.18s ease;
}
.fade-enter-from,
.fade-leave-to {
  opacity: 0;
}
</style>
