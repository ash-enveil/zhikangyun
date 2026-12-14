<template>
  <div class="page-container" v-loading="loading">
    <!-- 顶部欢迎条 -->
    <div class="welcome-card">
      <div class="welcome-left">
        <h2>{{ greeting }}，{{ userInfo.realName || '管理员' }}</h2>
        <p>今天是 {{ today }}，智康云已为您管理 {{ stats.empTotal || 0 }} 名员工的健康档案</p>
      </div>
      <div class="welcome-right">
        <div class="ai-chip" :class="aiOnline ? 'on' : 'off'">
          <el-icon><MagicStick /></el-icon>
          <span>{{ aiMode }}</span>
        </div>
      </div>
    </div>

    <!-- 四个统计卡片 -->
    <el-row :gutter="16" class="stat-row">
      <el-col :xs="12" :sm="12" :md="6" v-for="card in cards" :key="card.label">
        <div class="stat-card" :style="{ borderTopColor: card.color }">
          <div class="stat-icon" :style="{ background: card.bg, color: card.color }">
            <el-icon :size="22"><component :is="card.icon" /></el-icon>
          </div>
          <div class="stat-body">
            <div class="stat-value">{{ card.value }}</div>
            <div class="stat-label">{{ card.label }}</div>
          </div>
        </div>
      </el-col>
    </el-row>

    <!-- 图表区 -->
    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span class="card-title">各部门人数分布</span>
              <el-tag size="small" effect="plain" type="info">按在职员工统计</el-tag>
            </div>
          </template>
          <div ref="deptChartRef" class="chart"></div>
        </el-card>
      </el-col>

      <el-col :xs="24" :md="12">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span class="card-title">工作性质分布</span>
              <el-tag size="small" effect="plain" type="warning">AI 推荐的重要依据</el-tag>
            </div>
          </template>
          <div ref="workChartRef" class="chart"></div>
        </el-card>
      </el-col>
    </el-row>

    <el-row :gutter="16" class="chart-row">
      <el-col :xs="24" :md="14">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span class="card-title">近 6 个月体检预约趋势</span>
            </div>
          </template>
          <div ref="monthChartRef" class="chart"></div>
        </el-card>
      </el-col>

      <el-col :xs="24" :md="10">
        <el-card shadow="never" class="chart-card">
          <template #header>
            <div class="card-head">
              <span class="card-title">高频异常项目 TOP5</span>
              <el-tag size="small" effect="plain" type="danger">企业健康风险画像</el-tag>
            </div>
          </template>
          <div v-if="topItems.length" class="top-list">
            <div v-for="(item, idx) in topItems" :key="idx" class="top-item">
              <span class="top-rank" :class="'rank-' + (idx + 1)">{{ idx + 1 }}</span>
              <span class="top-name">{{ item.itemName }}</span>
              <div class="top-bar-wrap">
                <div
                  class="top-bar"
                  :style="{ width: barWidth(item.total) }"
                ></div>
              </div>
              <span class="top-count">{{ item.total }} 次</span>
            </div>
          </div>
          <el-empty v-else description="暂无异常数据" :image-size="70" />
        </el-card>
      </el-col>
    </el-row>

    <!-- AI 使用统计 -->
    <el-card shadow="never" class="ai-card">
      <template #header>
        <div class="card-head">
          <span class="card-title">
            <el-icon><MagicStick /></el-icon>
            AI 能力使用统计
          </span>
          <el-button text type="primary" @click="$router.push('/ai-recommend')">
            去体验智能推荐 →
          </el-button>
        </div>
      </template>
      <el-row :gutter="16">
        <el-col :xs="8" :sm="8">
          <div class="ai-stat">
            <div class="ai-num">{{ stats.aiCallTotal || 0 }}</div>
            <div class="ai-label">累计调用次数</div>
          </div>
        </el-col>
        <el-col :xs="8" :sm="8">
          <div class="ai-stat">
            <div class="ai-num llm">{{ stats.aiLlmTotal || 0 }}</div>
            <div class="ai-label">大模型生成</div>
          </div>
        </el-col>
        <el-col :xs="8" :sm="8">
          <div class="ai-stat">
            <div class="ai-num rule">{{ stats.aiRuleTotal || 0 }}</div>
            <div class="ai-label">规则兜底</div>
          </div>
        </el-col>
      </el-row>
      <div class="ai-note">
        <el-icon><InfoFilled /></el-icon>
        每次 AI 调用都会记入 ai_log 表，区分 llm / rule 来源，便于追溯与成本核算。
        未配置 API Key 或断网时自动降级为本地规则引擎，业务不中断。
      </div>
    </el-card>
  </div>
</template>

<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref, shallowRef } from 'vue'
// ECharts 按需引入：只打包用到的柱状图/饼图/折线图与相关组件，避免全量引入
import * as echarts from 'echarts/core'
import { BarChart, LineChart, PieChart } from 'echarts/charts'
import { GridComponent, TooltipComponent, LegendComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { getDashboard, getHealth } from '../api'

echarts.use([
  BarChart,
  LineChart,
  PieChart,
  GridComponent,
  TooltipComponent,
  LegendComponent,
  CanvasRenderer
])

const loading = ref(false)
const stats = ref({})
const userInfo = ref({})
const aiOnline = ref(false)
const aiMode = ref('AI 服务检测中')

const deptChartRef = ref(null)
const workChartRef = ref(null)
const monthChartRef = ref(null)
// 用 shallowRef 存实例：ECharts 实例内部结构复杂，不需要响应式追踪
const charts = shallowRef([])

const today = new Date().toLocaleDateString('zh-CN', {
  year: 'numeric', month: 'long', day: 'numeric', weekday: 'long'
})

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '上午好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const cards = computed(() => [
  {
    label: '在职员工',
    value: stats.value.empTotal || 0,
    icon: 'User',
    color: '#2b7de9',
    bg: 'rgba(43,125,233,0.1)'
  },
  {
    label: '体检预约单',
    value: stats.value.orderTotal || 0,
    icon: 'Calendar',
    color: '#67c23a',
    bg: 'rgba(103,194,58,0.1)'
  },
  {
    label: '体检报告',
    value: stats.value.reportTotal || 0,
    icon: 'Document',
    color: '#e6a23c',
    bg: 'rgba(230,162,60,0.1)'
  },
  {
    label: '异常报告',
    value: stats.value.abnormalReportTotal || 0,
    icon: 'Warning',
    color: '#f56c6c',
    bg: 'rgba(245,108,108,0.1)'
  }
])

const topItems = computed(() => stats.value.topAbnormalItems || [])
const maxTop = computed(() =>
  Math.max(1, ...topItems.value.map((i) => Number(i.total) || 0))
)
const barWidth = (val) => `${(Number(val) / maxTop.value) * 100}%`

const initCharts = () => {
  charts.value.forEach((c) => c.dispose())
  charts.value = []

  // ① 部门人数柱状图
  if (deptChartRef.value) {
    const c = echarts.init(deptChartRef.value)
    const data = stats.value.deptDistribution || []
    c.setOption({
      grid: { left: 12, right: 20, top: 30, bottom: 10, containLabel: true },
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      xAxis: {
        type: 'category',
        data: data.map((d) => d.deptName),
        axisLine: { lineStyle: { color: '#dcdfe6' } },
        axisLabel: { color: '#606266', interval: 0, rotate: data.length > 6 ? 30 : 0 }
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#f0f2f5' } },
        axisLabel: { color: '#909399' }
      },
      series: [{
        type: 'bar',
        data: data.map((d) => Number(d.total)),
        barMaxWidth: 38,
        itemStyle: {
          borderRadius: [6, 6, 0, 0],
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: '#56ccf2' },
            { offset: 1, color: '#2b7de9' }
          ])
        },
        label: { show: true, position: 'top', color: '#606266', fontSize: 12 }
      }]
    })
    charts.value.push(c)
  }

  // ② 工作性质饼图
  if (workChartRef.value) {
    const c = echarts.init(workChartRef.value)
    const data = stats.value.workTypeDistribution || []
    c.setOption({
      tooltip: { trigger: 'item', formatter: '{b}: {c} 人 ({d}%)' },
      legend: {
        orient: 'vertical',
        right: 8,
        top: 'center',
        itemWidth: 10,
        itemHeight: 10,
        textStyle: { color: '#606266', fontSize: 12 }
      },
      color: ['#2b7de9', '#67c23a', '#e6a23c', '#f56c6c', '#56ccf2', '#9b59b6'],
      series: [{
        type: 'pie',
        radius: ['46%', '70%'],
        center: ['36%', '52%'],
        avoidLabelOverlap: true,
        itemStyle: { borderColor: '#fff', borderWidth: 2, borderRadius: 6 },
        label: { show: false },
        emphasis: {
          label: { show: true, fontSize: 14, fontWeight: 600, formatter: '{b}\n{c} 人' }
        },
        data: data.map((d) => ({ name: d.workType || '未填写', value: Number(d.total) }))
      }]
    })
    charts.value.push(c)
  }

  // ③ 月度趋势折线图（后端按倒序返回，画图要正序）
  if (monthChartRef.value) {
    const c = echarts.init(monthChartRef.value)
    const raw = [...(stats.value.monthlyOrders || [])].reverse()
    c.setOption({
      grid: { left: 12, right: 24, top: 30, bottom: 10, containLabel: true },
      tooltip: { trigger: 'axis' },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: raw.map((d) => d.month),
        axisLine: { lineStyle: { color: '#dcdfe6' } },
        axisLabel: { color: '#606266' }
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: '#f0f2f5' } },
        axisLabel: { color: '#909399' }
      },
      series: [{
        type: 'line',
        smooth: true,
        symbolSize: 8,
        data: raw.map((d) => Number(d.total)),
        itemStyle: { color: '#2b7de9' },
        lineStyle: { width: 3, color: '#2b7de9' },
        areaStyle: {
          color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
            { offset: 0, color: 'rgba(43,125,233,0.28)' },
            { offset: 1, color: 'rgba(43,125,233,0.02)' }
          ])
        }
      }]
    })
    charts.value.push(c)
  }
}

const handleResize = () => charts.value.forEach((c) => c.resize())

const loadData = async () => {
  loading.value = true
  try {
    const [dash, health] = await Promise.all([
      getDashboard(),
      getHealth().catch(() => null)
    ])
    stats.value = dash.tag || {}
    if (health) {
      aiOnline.value = health.tag.aiServiceOnline === true
      aiMode.value = health.tag.mode || '未知'
    }
    await nextTick()
    initCharts()
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  const raw = localStorage.getItem('userInfo')
  userInfo.value = raw ? JSON.parse(raw) : {}
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  charts.value.forEach((c) => c.dispose())
})
</script>

<style scoped>
.welcome-card {
  background: linear-gradient(120deg, #1a4a8a 0%, #2b7de9 60%, #56ccf2 100%);
  border-radius: 14px;
  padding: 22px 26px;
  color: #fff;
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
  box-shadow: 0 6px 20px rgba(43, 125, 233, 0.24);
}

.welcome-left h2 {
  font-size: 20px;
  font-weight: 600;
  margin-bottom: 8px;
}

.welcome-left p {
  font-size: 13px;
  opacity: 0.86;
}

.ai-chip {
  display: flex;
  align-items: center;
  gap: 7px;
  padding: 8px 16px;
  border-radius: 20px;
  font-size: 13px;
  font-weight: 500;
  background: rgba(255, 255, 255, 0.18);
  backdrop-filter: blur(6px);
  white-space: nowrap;
}

.ai-chip.on {
  border: 1px solid rgba(255, 255, 255, 0.5);
}

.ai-chip.off {
  border: 1px dashed rgba(255, 255, 255, 0.45);
}

.stat-row {
  margin-bottom: 16px;
}

.stat-card {
  background: #fff;
  border-radius: 12px;
  padding: 18px;
  display: flex;
  align-items: center;
  gap: 14px;
  border-top: 3px solid #2b7de9;
  box-shadow: 0 2px 10px rgba(0, 21, 41, 0.06);
  transition: transform 0.2s, box-shadow 0.2s;
  margin-bottom: 12px;
}

.stat-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 8px 20px rgba(0, 21, 41, 0.1);
}

.stat-icon {
  width: 46px;
  height: 46px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #1f2d3d;
  line-height: 1.1;
}

.stat-label {
  font-size: 13px;
  color: #909399;
  margin-top: 4px;
}

.chart-row {
  margin-bottom: 16px;
}

.chart-card {
  border-radius: 12px;
  border: 1px solid #ebeef5;
  margin-bottom: 12px;
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}

.card-title {
  font-size: 15px;
  font-weight: 600;
  color: #1f2d3d;
  display: flex;
  align-items: center;
  gap: 6px;
}

.chart {
  height: 240px;
  width: 100%;
}

/* 异常项 TOP5 横条 */
.top-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
  padding: 4px 0 8px;
}

.top-item {
  display: flex;
  align-items: center;
  gap: 10px;
}

.top-rank {
  width: 20px;
  height: 20px;
  border-radius: 6px;
  font-size: 11px;
  font-weight: 700;
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #c0c4cc;
  flex-shrink: 0;
}

.rank-1 { background: #f56c6c; }
.rank-2 { background: #e6a23c; }
.rank-3 { background: #f0a020; }

.top-name {
  width: 88px;
  font-size: 13px;
  color: #303133;
  flex-shrink: 0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.top-bar-wrap {
  flex: 1;
  height: 8px;
  background: #f0f2f5;
  border-radius: 4px;
  overflow: hidden;
}

.top-bar {
  height: 100%;
  border-radius: 4px;
  background: linear-gradient(90deg, #f56c6c, #ff9c9c);
  transition: width 0.5s ease;
}

.top-count {
  font-size: 12px;
  color: #909399;
  width: 44px;
  text-align: right;
  flex-shrink: 0;
}

/* AI 统计卡 */
.ai-card {
  border-radius: 12px;
  border: 1px solid #ebeef5;
}

.ai-stat {
  text-align: center;
  padding: 12px 0;
}

.ai-num {
  font-size: 30px;
  font-weight: 700;
  color: #1f2d3d;
}

.ai-num.llm {
  color: #2b7de9;
}

.ai-num.rule {
  color: #e6a23c;
}

.ai-label {
  font-size: 12.5px;
  color: #909399;
  margin-top: 6px;
}

.ai-note {
  margin-top: 14px;
  padding: 12px 14px;
  background: #f7f9fc;
  border-radius: 8px;
  font-size: 12.5px;
  color: #606266;
  line-height: 1.7;
  display: flex;
  align-items: flex-start;
  gap: 8px;
}

.ai-note .el-icon {
  margin-top: 3px;
  color: #2b7de9;
  flex-shrink: 0;
}
</style>
