<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><Document /></el-icon>
          体检报告
        </div>
        <div class="page-subtitle">
          查看、新建、导入与导出体检报告，并可对异常指标发起 AI 白话解读
        </div>
      </div>
      <div class="header-actions">
        <el-button :icon="Plus" @click="handleAddReport">新建报告</el-button>
        <el-button :icon="UploadFilled" @click="openImport">导入</el-button>
        <el-button :icon="Download" @click="handleExport">导出</el-button>
      </div>
    </div>

    <el-card shadow="never" class="table-card">
      <div class="filter-bar">
        <el-select
          v-model="query.totalStatus"
          placeholder="全部状态"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option label="正常" value="正常" />
          <el-option label="异常" value="异常" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <el-table
        :data="tableData"
        v-loading="loading"
        stripe
        border
        :header-cell-style="{ background: '#fafbfc', color: '#1f2d3d', fontWeight: 600 }"
      >
        <el-table-column prop="reportNo" label="报告编号" width="180" />
        <el-table-column label="员工" width="150">
          <template #default="{ row }">
            <div class="emp-cell">
              <span>{{ row.empName || '-' }}</span>
              <em>{{ row.empNo || '-' }}</em>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="packageName" label="体检套餐" min-width="170" show-overflow-tooltip />
        <el-table-column prop="doctor" label="总检医生" width="100" />
        <el-table-column label="异常项" width="100" align="center">
          <template #default="{ row }">
            <el-tag
              :type="row.abnormalCount > 0 ? 'danger' : 'success'"
              effect="light"
              size="small"
            >
              {{ row.abnormalCount }} 项
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="结论" width="90" align="center">
          <template #default="{ row }">
            <el-tag :type="row.totalStatus === '异常' ? 'danger' : 'success'" size="small">
              {{ row.totalStatus }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="AI 解读" width="110" align="center">
          <template #default="{ row }">
            <el-tag v-if="row.aiSource === 'llm'" type="primary" size="small" effect="dark">
              大模型
            </el-tag>
            <el-tag v-else-if="row.aiSource === 'rule'" type="warning" size="small" effect="plain">
              规则生成
            </el-tag>
            <span v-else class="text-muted">未解读</span>
          </template>
        </el-table-column>
        <el-table-column label="报告日期" width="120" align="center">
          <template #default="{ row }">
            {{ (row.createTime || '').slice(0, 10) }}
          </template>
        </el-table-column>
        <el-table-column label="操作" width="200" fixed="right" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="$router.push(`/report/${row.id}`)">
              查看明细
            </el-button>
            <el-button
              text
              type="success"
              size="small"
              :loading="interpretingId === row.id"
              @click="handleInterpret(row)"
            >
              AI 解读
            </el-button>
          </template>
        </el-table-column>
      </el-table>

      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.current"
          v-model:page-size="query.size"
          :page-sizes="[5, 10, 20]"
          :total="total"
          layout="total, sizes, prev, pager, next"
          background
          @current-change="loadData"
          @size-change="handleSearch"
        />
      </div>
    </el-card>

    <!-- 新建报告 -->
    <el-dialog v-model="createVisible" title="新建报告" width="760px" top="4vh" destroy-on-close>
      <el-form label-width="90px">
        <el-row :gutter="12">
          <el-col :span="8">
            <el-form-item label="员工" required>
              <el-select v-model="createForm.empId" placeholder="选择员工" filterable style="width: 100%">
                <el-option
                  v-for="e in employees"
                  :key="e.id"
                  :label="`${e.name}（${e.empNo}）`"
                  :value="e.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="体检套餐" required>
              <el-select v-model="createForm.packageId" placeholder="选择套餐" @change="onPackageChange" style="width: 100%">
                <el-option v-for="p in packages" :key="p.id" :label="p.packageName" :value="p.id" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="8">
            <el-form-item label="总检医生">
              <el-input v-model="createForm.doctor" placeholder="默认 王医生" />
            </el-form-item>
          </el-col>
        </el-row>

        <div v-if="createForm.items.length" class="report-items">
          <div class="items-title">填写检查结果（不填的项目会自动跳过）</div>
          <el-table :data="createForm.items" size="small" border max-height="360">
            <el-table-column prop="itemName" label="检查项目" min-width="160" />
            <el-table-column label="参考区间" width="160">
              <template #default="{ row }">
                <span v-if="row.refMin !== null && row.refMax !== null">
                  {{ row.refMin }} - {{ row.refMax }} {{ row.unit }}
                </span>
                <span v-else class="text-muted">定性检查</span>
              </template>
            </el-table-column>
            <el-table-column label="结果" min-width="200">
              <template #default="{ row }">
                <el-input-number
                  v-if="isNumericItem(row)"
                  v-model="row.resultValue"
                  :controls="false"
                  :precision="2"
                  placeholder="数值结果"
                  style="width: 100%"
                />
                <el-input v-else v-model="row.resultText" placeholder="如 阴性 / 未见异常" />
              </template>
            </el-table-column>
          </el-table>
        </div>
        <el-empty v-else description="请先选择体检套餐" :image-size="60" />
      </el-form>

      <template #footer>
        <el-button @click="createVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="submitCreate">保存</el-button>
      </template>
    </el-dialog>

    <!-- 导入报告 -->
    <el-dialog v-model="importVisible" title="导入报告" width="520px" top="8vh" destroy-on-close>
      <el-upload
        ref="uploadRef"
        drag
        :auto-upload="false"
        :limit="1"
        accept=".csv,text/csv"
        :file-list="importFileList"
        :on-change="onImportFileChange"
        :on-exceed="onImportExceed"
      >
        <el-icon class="el-icon--upload"><UploadFilled /></el-icon>
        <div class="el-upload__text">拖拽 CSV 文件到此处，或 <em>点击选择</em></div>
        <template #tip>
          <div class="el-upload__tip">
            每行一个项目结果，格式：<b>工号,套餐编码,医生,项目编码,结果值,结果文本</b>；
            相同「工号+套餐编码+医生」的多行会自动合并为一份报告，首行表头可省略。
            <a class="tpl-link" @click="downloadTemplate">下载导入模板</a>
          </div>
        </template>
      </el-upload>

      <template #footer>
        <el-button @click="importVisible = false">取消</el-button>
        <el-button type="primary" :loading="importing" @click="submitImport">开始导入</el-button>
      </template>
    </el-dialog>

    <!-- AI 解读结果弹窗：录视频时这块是核心看点 -->
    <el-dialog
      v-model="aiVisible"
      title="AI 报告白话解读"
      width="820px"
      top="6vh"
      destroy-on-close
    >
      <div v-if="aiResult" class="ai-result">
        <!-- 来源标识 -->
        <div class="source-bar" :class="aiResult.source">
          <el-icon><MagicStick /></el-icon>
          <span v-if="aiResult.source === 'llm'">
            由国产大模型 {{ aiResult.model }} 生成，耗时 {{ aiResult.costMs }}ms
          </span>
          <span v-else>
            当前由本地规则引擎生成（未配置 API Key 或 AI 服务不可用），耗时 {{ aiResult.costMs }}ms
          </span>
        </div>

        <!-- 总体结论 -->
        <div class="block summary-block">
          <div class="block-title">
            <el-icon><ChatLineSquare /></el-icon>
            总体结论
          </div>
          <div class="summary-text">{{ aiResult.summary }}</div>
        </div>

        <!-- 逐项解读 -->
        <div v-if="aiResult.details && aiResult.details.length" class="block">
          <div class="block-title">
            <el-icon><List /></el-icon>
            异常项逐条解读（{{ aiResult.details.length }} 项）
          </div>
          <div class="detail-list">
            <div
              v-for="(d, idx) in aiResult.details"
              :key="idx"
              class="detail-item"
            >
              <div class="detail-head">
                <span class="detail-name">{{ d.itemName }}</span>
                <el-tag
                  :type="d.status === '偏高' ? 'danger' : d.status === '偏低' ? 'warning' : 'info'"
                  size="small"
                >
                  {{ d.status }}
                </el-tag>
              </div>
              <div class="detail-row">
                <span class="row-label">是什么</span>
                <span class="row-text">{{ d.what }}</span>
              </div>
              <div class="detail-row">
                <span class="row-label">说明什么</span>
                <span class="row-text">{{ d.meaning }}</span>
              </div>
              <div class="detail-row action">
                <span class="row-label">怎么办</span>
                <span class="row-text">{{ d.action }}</span>
              </div>
            </div>
          </div>
        </div>

        <!-- 生活建议 -->
        <div v-if="aiResult.suggestions && aiResult.suggestions.length" class="block">
          <div class="block-title">
            <el-icon><Sunny /></el-icon>
            生活方式建议
          </div>
          <ul class="suggestion-list">
            <li v-for="(s, idx) in aiResult.suggestions" :key="idx">{{ s }}</li>
          </ul>
        </div>

        <!-- 就医提示 -->
        <div v-if="aiResult.medicalTip" class="medical-tip">
          <el-icon><Warning /></el-icon>
          <span>{{ aiResult.medicalTip }}</span>
        </div>
      </div>

      <template #footer>
        <el-button @click="aiVisible = false">关闭</el-button>
        <el-button type="primary" :loading="refreshing" @click="handleForceRefresh">
          重新生成
        </el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Plus, Download, UploadFilled, Search, Refresh } from '@element-plus/icons-vue'
import {
  getReportPage, createReport, importReports, reportExportUrl, aiInterpret,
  getEmployeeList, getPackageList, getPackageDetail
} from '../api'
import { checkPerm } from '../utils/auth'

const loading = ref(false)
const tableData = ref([])
const total = ref(0)
const query = reactive({ current: 1, size: 10, totalStatus: '' })

const aiVisible = ref(false)
const aiResult = ref(null)
const interpretingId = ref(null)
const refreshing = ref(false)
const currentReportId = ref(null)

// ---------- 新建报告 ----------
const createVisible = ref(false)
const saving = ref(false)
const employees = ref([])
const packages = ref([])
const createForm = reactive({
  empId: null,
  packageId: null,
  doctor: '王医生',
  items: []
})

// ---------- 导入 ----------
const importVisible = ref(false)
const importing = ref(false)
const importFileList = ref([])
const uploadRef = ref(null)

const loadData = async () => {
  loading.value = true
  try {
    const res = await getReportPage({
      current: query.current,
      size: query.size,
      totalStatus: query.totalStatus || undefined
    })
    tableData.value = res.tag.records || []
    total.value = Number(res.tag.total) || 0
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  query.current = 1
  loadData()
}

const handleReset = () => {
  query.totalStatus = ''
  handleSearch()
}

/** 数值型项目：有参考上下限就填数值，否则填文字 */
const isNumericItem = (row) => row.refMin !== null && row.refMin !== undefined
  && row.refMax !== null && row.refMax !== undefined

/** 新建报告：无权限只提示 */
const handleAddReport = async () => {
  if (!checkPerm('report:create')) return
  if (!employees.value.length) {
    const [e, p] = await Promise.all([getEmployeeList(), getPackageList()])
    employees.value = e.tag || []
    packages.value = p.tag || []
  }
  Object.assign(createForm, { empId: null, packageId: null, doctor: '王医生', items: [] })
  createVisible.value = true
}

/** 选择套餐后带出该套餐包含的项目，用户只需填结果 */
const onPackageChange = async (id) => {
  createForm.items = []
  if (!id) return
  const res = await getPackageDetail(id)
  createForm.items = (res.tag.items || []).map((i) => ({
    itemId: i.itemId,
    itemName: i.itemName,
    category: i.category,
    unit: i.unit,
    refMin: i.refMin,
    refMax: i.refMax,
    resultValue: null,
    resultText: ''
  }))
}

const submitCreate = async () => {
  if (!createForm.empId || !createForm.packageId) {
    ElMessage.warning('请选择员工和体检套餐')
    return
  }
  const items = []
  for (const i of createForm.items) {
    const hasNum = i.resultValue !== null && i.resultValue !== undefined && i.resultValue !== ''
    const hasText = i.resultText && String(i.resultText).trim() !== ''
    if (!hasNum && !hasText) continue
    const row = { itemId: i.itemId }
    if (hasNum) row.resultValue = i.resultValue
    if (hasText) row.resultText = i.resultText
    items.push(row)
  }
  saving.value = true
  try {
    await createReport({
      empId: createForm.empId,
      packageId: createForm.packageId,
      doctor: createForm.doctor,
      items
    })
    ElMessage.success('报告录入成功')
    createVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

// ---------- 导入 ----------
const openImport = () => {
  if (!checkPerm('report:create')) return
  importFileList.value = []
  importVisible.value = true
}

const onImportFileChange = (uploadFile) => {
  importFileList.value = [uploadFile]
}

const onImportExceed = () => {
  ElMessage.warning('一次只能导入一个文件')
}

const submitImport = async () => {
  const file = importFileList.value[0]?.raw
  if (!file) {
    ElMessage.warning('请先选择 CSV 文件')
    return
  }
  importing.value = true
  try {
    const fd = new FormData()
    fd.append('file', file)
    const res = await importReports(fd)
    const r = res.tag || {}
    ElMessage.success(`导入完成：成功 ${r.imported || 0} 份，跳过 ${r.skipped || 0} 条`)
    importVisible.value = false
    importFileList.value = []
    loadData()
  } finally {
    importing.value = false
  }
}

const downloadTemplate = () => {
  const rows = [
    '工号,套餐编码,医生,项目编码,结果值,结果文本',
    'E1001,PKG_MIDDLE,王医生,BMI,26.94,',
    'E1001,PKG_MIDDLE,王医生,BP_SYS,142,',
    'E1001,PKG_MIDDLE,王医生,GLU,7.2,',
    'E1002,PKG_SEDENTARY,李医生,BMI,22.1,',
    'E1002,PKG_SEDENTARY,李医生,ALT,22,'
  ]
  const content = '\uFEFF' + rows.join('\n')
  const blob = new Blob([content], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = '报告导入模板.csv'
  a.click()
  URL.revokeObjectURL(url)
}

// ---------- 导出 ----------
const handleExport = () => {
  const url = reportExportUrl({ totalStatus: query.totalStatus || undefined })
  const a = document.createElement('a')
  a.href = url
  a.style.display = 'none'
  document.body.appendChild(a)
  a.click()
  document.body.removeChild(a)
}

/**
 * 发起 AI 解读。
 *
 * 注意：forceRefresh 传 false，后端会先看数据库里有没有缓存过的解读，
 * 有就直接返回，省一次大模型调用（省钱也是工程能力）。
 */
const handleInterpret = async (row, force) => {
  currentReportId.value = row.id
  if (force) {
    refreshing.value = true
  } else {
    interpretingId.value = row.id
  }

  try {
    const res = await aiInterpret({ reportId: row.id, forceRefresh: !!force })
    aiResult.value = res.tag
    aiVisible.value = true
    // 刷新列表，让"AI 解读"列显示最新来源
    loadData()
  } finally {
    interpretingId.value = null
    refreshing.value = false
  }
}

const handleForceRefresh = async () => {
  if (!currentReportId.value) return
  await handleInterpret({ id: currentReportId.value }, true)
  ElMessage.success('已重新生成')
}

onMounted(loadData)
</script>

<style scoped>
.table-card {
  border-radius: 12px;
  border: 1px solid #ebeef5;
}

.filter-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 16px;
  flex-wrap: wrap;
}

.header-actions {
  display: flex;
  gap: 10px;
}

.emp-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.emp-cell em {
  font-style: normal;
  font-size: 11.5px;
  color: #909399;
}

.text-muted {
  color: #c0c4cc;
  font-size: 12.5px;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.report-items {
  margin-top: 4px;
}

.items-title {
  font-size: 13px;
  color: #606266;
  margin-bottom: 10px;
}

.tpl-link {
  color: #2b7de9;
  cursor: pointer;
  margin-left: 6px;
}

.tpl-link:hover {
  text-decoration: underline;
}

/* ---------- AI 结果弹窗 ---------- */
.ai-result {
  max-height: 66vh;
  overflow-y: auto;
  padding-right: 6px;
}

.source-bar {
  display: flex;
  align-items: center;
  gap: 8px;
  padding: 10px 14px;
  border-radius: 8px;
  font-size: 12.5px;
  margin-bottom: 16px;
}

.source-bar.llm {
  background: rgba(43, 125, 233, 0.08);
  color: #2b7de9;
  border: 1px solid rgba(43, 125, 233, 0.2);
}

.source-bar.rule {
  background: rgba(230, 162, 60, 0.08);
  color: #b88230;
  border: 1px solid rgba(230, 162, 60, 0.24);
}

.block {
  margin-bottom: 18px;
}

.block-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 10px;
  display: flex;
  align-items: center;
  gap: 6px;
}

.summary-block {
  background: #f7f9fc;
  border-left: 3px solid #2b7de9;
  border-radius: 8px;
  padding: 14px 16px;
}

.summary-text {
  font-size: 14px;
  line-height: 1.85;
  color: #303133;
}

.detail-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.detail-item {
  border: 1px solid #ebeef5;
  border-radius: 10px;
  padding: 12px 14px;
  background: #fff;
}

.detail-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}

.detail-name {
  font-size: 14px;
  font-weight: 600;
  color: #1f2d3d;
}

.detail-row {
  display: flex;
  gap: 10px;
  font-size: 13px;
  line-height: 1.75;
  margin-bottom: 6px;
}

.row-label {
  width: 62px;
  flex-shrink: 0;
  color: #909399;
  font-weight: 500;
}

.row-text {
  color: #303133;
  flex: 1;
}

.detail-row.action .row-text {
  color: #2b7de9;
  font-weight: 500;
}

.suggestion-list {
  padding-left: 20px;
  display: flex;
  flex-direction: column;
  gap: 7px;
}

.suggestion-list li {
  font-size: 13.5px;
  line-height: 1.7;
  color: #303133;
}

.medical-tip {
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

.medical-tip .el-icon {
  margin-top: 3px;
  flex-shrink: 0;
}
</style>
