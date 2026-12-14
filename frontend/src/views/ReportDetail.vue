<template>
  <div class="page-container" v-loading="loading">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><Document /></el-icon>
          报告详情
        </div>
        <div class="page-subtitle">体检明细与 AI 白话解读</div>
      </div>
      <div class="header-actions">
        <el-button :icon="Back" @click="$router.back()">返回列表</el-button>
        <el-button
          type="success"
          :icon="MagicStick"
          :loading="interpreting"
          @click="handleInterpret"
        >
          {{ report.aiSummary ? '重新生成 AI 解读' : 'AI 白话解读' }}
        </el-button>
      </div>
    </div>

    <!-- 员工与报告信息 -->
    <el-card shadow="never" class="info-card">
      <div class="info-head">
        <div class="emp-block">
          <el-avatar :size="52" class="big-avatar">
            {{ (report.empName || '?').charAt(0) }}
          </el-avatar>
          <div class="emp-info">
            <div class="emp-name">
              {{ report.empName }}
              <el-tag size="small" effect="plain">{{ report.gender }}</el-tag>
              <el-tag size="small" effect="plain" type="info">{{ report.age }} 岁</el-tag>
            </div>
            <div class="emp-meta">
              {{ report.empNo }} · {{ report.position || '未填写岗位' }} · {{ report.packageName }}
            </div>
          </div>
        </div>

        <div class="report-block">
          <div class="report-line">
            <span class="label">报告编号</span>
            <span class="value mono">{{ report.reportNo }}</span>
          </div>
          <div class="report-line">
            <span class="label">总检医生</span>
            <span class="value">{{ report.doctor }}</span>
          </div>
          <div class="report-line">
            <span class="label">报告日期</span>
            <span class="value">{{ report.createTime }}</span>
          </div>
          <div class="report-line">
            <span class="label">总体结论</span>
            <el-tag :type="report.totalStatus === '异常' ? 'danger' : 'success'" size="small">
              {{ report.totalStatus }}（{{ report.abnormalCount }} 项异常）
            </el-tag>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 明细表格 -->
    <el-card shadow="never" class="detail-card">
      <template #header>
        <div class="card-head">
          <span class="card-title">
            <el-icon><Grid /></el-icon>
            体检明细（共 {{ items.length }} 项）
          </span>
          <el-switch
            v-model="onlyAbnormal"
            active-text="只看异常"
            inline-prompt
            style="--el-switch-on-color: #f56c6c"
          />
        </div>
      </template>

      <el-table
        :data="displayItems"
        stripe
        border
        size="default"
        :header-cell-style="{ background: '#fafbfc', color: '#1f2d3d', fontWeight: 600 }"
        :row-class-name="rowClass"
      >
        <el-table-column prop="itemCode" label="编码" width="100" />
        <el-table-column prop="itemName" label="检查项目" width="150" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="检查结果" width="150" align="center">
          <template #default="{ row }">
            <span v-if="row.resultValue !== null" :class="statusClass(row.status)">
              {{ row.resultValue }} {{ row.unit }}
            </span>
            <span v-else :class="statusClass(row.status)">
              {{ row.resultText || '-' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column label="参考区间" width="160" align="center">
          <template #default="{ row }">
            <span v-if="row.refMin !== null && row.refMax !== null">
              {{ row.refMin }} - {{ row.refMax }} {{ row.unit }}
            </span>
            <span v-else class="text-muted">定性检查</span>
          </template>
        </el-table-column>
        <el-table-column label="判定" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small" effect="light">
              {{ row.status }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="项目说明" min-width="220" show-overflow-tooltip />
      </el-table>
    </el-card>

    <!-- AI 解读结果 -->
    <el-card v-if="report.aiSummary" shadow="never" class="ai-panel">
      <template #header>
        <div class="card-head">
          <span class="card-title">
            <el-icon><MagicStick /></el-icon>
            AI 白话解读
          </span>
          <el-tag
            :type="report.aiSummary.source === 'llm' ? 'primary' : 'warning'"
            size="small"
            :effect="report.aiSummary.source === 'llm' ? 'dark' : 'plain'"
          >
            {{ report.aiSummary.source === 'llm' ? `大模型 ${report.aiSummary.model}` : '本地规则生成' }}
          </el-tag>
        </div>
      </template>

      <div class="ai-summary">
        <div class="summary-label">
          <el-icon><ChatLineSquare /></el-icon>
          总体结论
        </div>
        <p class="summary-content">{{ report.aiSummary.summary }}</p>
      </div>

      <div v-if="report.aiSummary.details?.length" class="ai-details">
        <div class="section-label">异常项解读</div>
        <div
          v-for="(d, idx) in report.aiSummary.details"
          :key="idx"
          class="ai-detail-item"
        >
          <div class="ai-detail-head">
            <span class="ai-detail-name">{{ d.itemName }}</span>
            <el-tag
              :type="d.status === '偏高' ? 'danger' : 'warning'"
              size="small"
            >{{ d.status }}</el-tag>
          </div>
          <div class="ai-detail-body">
            <div><span class="tag-label">是什么</span>{{ d.what }}</div>
            <div><span class="tag-label">说明什么</span>{{ d.meaning }}</div>
            <div class="action-line"><span class="tag-label">怎么办</span>{{ d.action }}</div>
          </div>
        </div>
      </div>

      <div v-if="report.aiSummary.suggestions?.length" class="ai-suggestions">
        <div class="section-label">
          <el-icon><Sunny /></el-icon>
          生活方式建议
        </div>
        <ul>
          <li v-for="(s, i) in report.aiSummary.suggestions" :key="i">{{ s }}</li>
        </ul>
      </div>

      <div v-if="report.aiSummary.medicalTip" class="ai-medical">
        <el-icon><Warning /></el-icon>
        <span>{{ report.aiSummary.medicalTip }}</span>
      </div>
    </el-card>

    <!-- 还没解读过时的引导 -->
    <el-card v-else shadow="never" class="ai-empty">
      <el-empty description="这份报告还没有 AI 解读">
        <el-button type="success" :icon="MagicStick" :loading="interpreting" @click="handleInterpret">
          立即生成白话解读
        </el-button>
      </el-empty>
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Back, MagicStick } from '@element-plus/icons-vue'
import { getReportDetail, aiInterpret } from '../api'

const route = useRoute()
const loading = ref(false)
const interpreting = ref(false)
const onlyAbnormal = ref(false)
const report = ref({ items: [] })

const items = computed(() => report.value.items || [])

const displayItems = computed(() =>
  onlyAbnormal.value ? items.value.filter((i) => i.status !== '正常') : items.value
)

const statusClass = (s) => {
  if (s === '偏高') return 'status-high'
  if (s === '偏低') return 'status-low'
  if (s === '正常') return 'status-normal'
  return 'status-high'
}

const statusTagType = (s) => {
  if (s === '偏高') return 'danger'
  if (s === '偏低') return 'warning'
  if (s === '正常') return 'success'
  return 'danger'
}

/** 异常行加浅红背景，一眼就能扫出来 */
const rowClass = ({ row }) => (row.status !== '正常' ? 'abnormal-row' : '')

const loadDetail = async () => {
  loading.value = true
  try {
    const res = await getReportDetail(route.params.id)
    report.value = res.tag || { items: [] }
  } finally {
    loading.value = false
  }
}

const handleInterpret = async () => {
  interpreting.value = true
  try {
    // 已经有解读的时候，用户点的其实是"重新生成"，那就强制刷新；
    // 第一次生成时传 false，让后端走"缓存优先"的正常流程（没有缓存自然会生成）。
    const res = await aiInterpret({
      reportId: Number(route.params.id),
      forceRefresh: !!report.value.aiSummary
    })
    // 把新结果写回 report，页面立刻刷新，不用重新请求详情
    report.value.aiSummary = res.tag
    ElMessage.success(
      res.tag.source === 'llm' ? '大模型解读生成成功' : '已生成解读（本地规则引擎）'
    )
  } finally {
    interpreting.value = false
  }
}

onMounted(loadDetail)
</script>

<style scoped>
.header-actions {
  display: flex;
  gap: 10px;
}

.info-card,
.detail-card,
.ai-panel,
.ai-empty {
  border-radius: 12px;
  border: 1px solid #ebeef5;
  margin-bottom: 16px;
}

.info-head {
  display: flex;
  justify-content: space-between;
  gap: 30px;
  flex-wrap: wrap;
}

.emp-block {
  display: flex;
  align-items: center;
  gap: 16px;
}

.big-avatar {
  background: linear-gradient(135deg, #2b7de9, #56ccf2);
  font-size: 22px;
  font-weight: 600;
  flex-shrink: 0;
}

.emp-name {
  font-size: 18px;
  font-weight: 600;
  color: #1f2d3d;
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}

.emp-meta {
  font-size: 13px;
  color: #909399;
}

.report-block {
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 300px;
}

.report-line {
  display: flex;
  align-items: center;
  gap: 12px;
  font-size: 13px;
}

.report-line .label {
  width: 68px;
  color: #909399;
  flex-shrink: 0;
}

.report-line .value {
  color: #303133;
}

.mono {
  font-family: 'SF Mono', Menlo, Consolas, monospace;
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

.text-muted {
  color: #c0c4cc;
}

/* 异常行浅红底 */
.detail-card :deep(.abnormal-row) {
  background: rgba(245, 108, 108, 0.045) !important;
}

/* AI 面板 */
.ai-summary {
  background: #f7f9fc;
  border-left: 3px solid #2b7de9;
  border-radius: 8px;
  padding: 14px 16px;
  margin-bottom: 20px;
}

.summary-label {
  font-size: 13px;
  font-weight: 600;
  color: #2b7de9;
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
}

.summary-content {
  font-size: 14px;
  line-height: 1.85;
  color: #303133;
}

.section-label {
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 12px;
  display: flex;
  align-items: center;
  gap: 6px;
}

.ai-details {
  margin-bottom: 20px;
}

.ai-detail-item {
  border: 1px solid #ebeef5;
  border-radius: 10px;
  padding: 12px 14px;
  margin-bottom: 10px;
}

.ai-detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.ai-detail-name {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.ai-detail-body {
  display: flex;
  flex-direction: column;
  gap: 7px;
  font-size: 13px;
  line-height: 1.75;
  color: #303133;
}

.tag-label {
  display: inline-block;
  width: 62px;
  color: #909399;
  font-weight: 500;
}

.action-line {
  color: #2b7de9;
  font-weight: 500;
}

.ai-suggestions {
  margin-bottom: 18px;
}

.ai-suggestions ul {
  padding-left: 20px;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.ai-suggestions li {
  font-size: 13.5px;
  line-height: 1.7;
  color: #303133;
}

.ai-medical {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  padding: 12px 14px;
  background: rgba(245, 108, 108, 0.07);
  border: 1px solid rgba(245, 108, 108, 0.22);
  border-radius: 8px;
  font-size: 12.5px;
  line-height: 1.75;
  color: #c45656;
}

.ai-medical .el-icon {
  margin-top: 3px;
  flex-shrink: 0;
}
</style>
