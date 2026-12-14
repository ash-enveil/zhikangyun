<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><MagicStick /></el-icon>
          智能套餐推荐
          <el-tag type="danger" effect="dark" size="small">国产大模型</el-tag>
        </div>
        <div class="page-subtitle">
          结合年龄、性别、岗位与职业危害因素，从系统已上架的套餐中推荐最合适的一个
        </div>
      </div>
    </div>

    <el-row :gutter="16">
      <!-- 左侧：输入区 -->
      <el-col :xs="24" :md="9">
        <el-card shadow="never" class="input-card">
          <template #header>
            <div class="card-head">
              <span class="card-title">
                <el-icon><EditPen /></el-icon>
                员工信息
              </span>
            </div>
          </template>

          <el-form :model="form" :rules="rules" ref="formRef" label-position="top">
            <el-form-item label="选择员工档案（推荐）">
              <el-select
                v-model="form.empId"
                placeholder="选择员工后自动带出档案"
                filterable
                clearable
                :disabled="isEmployee()"
                style="width: 100%"
                @change="handleEmpChange"
              >
                <el-option
                  v-for="e in employees"
                  :key="e.id"
                  :label="`${e.name}（${e.age}岁 ${e.gender}，${e.position || '未填岗位'}）`"
                  :value="e.id"
                />
              </el-select>
            </el-form-item>

            <el-divider content-position="left">
              <span class="divider-text">或手动填写</span>
            </el-divider>

            <el-row :gutter="12">
              <el-col :span="12">
                <el-form-item label="年龄" prop="age">
                  <el-input-number
                    v-model="form.age"
                    :min="18"
                    :max="70"
                    :disabled="!!form.empId"
                    style="width: 100%"
                  />
                </el-form-item>
              </el-col>
              <el-col :span="12">
                <el-form-item label="性别">
                  <el-select v-model="form.gender" :disabled="!!form.empId" style="width: 100%">
                    <el-option label="男" value="男" />
                    <el-option label="女" value="女" />
                  </el-select>
                </el-form-item>
              </el-col>
            </el-row>

            <el-form-item label="岗位">
              <el-input
                v-model="form.position"
                placeholder="如 研发部经理"
                :disabled="!!form.empId"
              />
            </el-form-item>

            <el-form-item label="工作性质（影响推荐权重）">
              <el-select v-model="form.workType" :disabled="!!form.empId" style="width: 100%">
                <el-option label="久坐" value="久坐" />
                <el-option label="倒班" value="倒班" />
                <el-option label="外勤" value="外勤" />
                <el-option label="高温作业" value="高温作业" />
                <el-option label="粉尘作业" value="粉尘作业" />
                <el-option label="常规" value="常规" />
              </el-select>
            </el-form-item>

            <el-form-item label="补充说明（选填）">
              <el-input
                v-model="form.remark"
                type="textarea"
                :rows="3"
                placeholder="比如：最近经常头晕、家族有高血压史"
              />
            </el-form-item>

            <el-button
              type="primary"
              size="large"
              class="submit-btn"
              :loading="loading"
              @click="handleRecommend"
            >
              <el-icon v-if="!loading"><MagicStick /></el-icon>
              {{ loading ? 'AI 分析中...' : '开始智能推荐' }}
            </el-button>
          </el-form>
        </el-card>
      </el-col>

      <!-- 右侧：结果区 -->
      <el-col :xs="24" :md="15">
        <!-- 空状态 -->
        <el-card v-if="!result" shadow="never" class="result-empty">
          <el-empty description="填写左侧信息后点击开始推荐">
            <div class="empty-hint">
              <div class="hint-item">
                <el-icon><Cpu /></el-icon>
                <span>后端组装员工档案 → Python AI 微服务 → DeepSeek 大模型</span>
              </div>
              <div class="hint-item">
                <el-icon><CircleCheck /></el-icon>
                <span>AI 不可用时自动降级为本地规则引擎，业务不中断</span>
              </div>
              <div class="hint-item">
                <el-icon><DocumentChecked /></el-icon>
                <span>推荐结果只从系统已上架套餐中选择，不会编造不存在的套餐</span>
              </div>
            </div>
          </el-empty>
        </el-card>

        <!-- 推荐结果 -->
        <div v-else class="result-wrap">
          <el-card shadow="never" class="result-card">
            <template #header>
              <div class="card-head">
                <span class="card-title">
                  <el-icon><Trophy /></el-icon>
                  推荐结果
                </span>
                <el-tag
                  :type="result.source === 'llm' ? 'primary' : 'warning'"
                  :effect="result.source === 'llm' ? 'dark' : 'plain'"
                  size="small"
                >
                  {{ result.source === 'llm' ? `大模型 · ${result.model}` : '本地规则引擎' }}
                </el-tag>
              </div>
            </template>

            <!-- 推荐套餐卡片 -->
            <div class="pkg-highlight">
              <div class="pkg-icon">
                <el-icon :size="26"><Box /></el-icon>
              </div>
              <div class="pkg-info">
                <div class="pkg-code">{{ result.packageCode }}</div>
                <div class="pkg-name">{{ result.packageName }}</div>
                <div class="pkg-conclusion">{{ result.conclusion }}</div>
              </div>
              <div class="pkg-time">
                <div class="time-num">{{ result.costMs }}</div>
                <div class="time-label">ms 耗时</div>
              </div>
            </div>

            <!-- 推荐理由 -->
            <div class="section">
              <div class="section-title">
                <el-icon><ChatDotRound /></el-icon>
                推荐理由
              </div>
              <div class="section-body">{{ result.reason }}</div>
            </div>

            <!-- 重点关注项 -->
            <div class="section">
              <div class="section-title">
                <el-icon><Aim /></el-icon>
                重点关注项目
              </div>
              <div class="tags-wrap">
                <el-tag
                  v-for="(t, idx) in focusList"
                  :key="idx"
                  type="danger"
                  effect="light"
                  size="default"
                  class="focus-tag"
                >
                  {{ t }}
                </el-tag>
              </div>
            </div>

            <!-- 生活建议 -->
            <div class="section">
              <div class="section-title">
                <el-icon><Sunny /></el-icon>
                健康生活建议
              </div>
              <div class="section-body advice">{{ result.advice }}</div>
            </div>

            <!-- 操作 -->
            <div class="result-actions">
              <el-button :icon="Refresh" @click="handleRecommend">重新生成</el-button>
              <el-button type="primary" :icon="Calendar" @click="$router.push('/order')">
                去预约体检
              </el-button>
            </div>
          </el-card>

          <!-- 技术链路说明：答辩加分项 -->
          <el-card shadow="never" class="trace-card">
            <template #header>
              <span class="card-title">
                <el-icon><Connection /></el-icon>
                本次调用的技术链路
              </span>
            </template>
            <div class="trace-flow">
              <div class="trace-node">
                <el-icon><Monitor /></el-icon>
                <span>Vue 前端</span>
                <em>5173</em>
              </div>
              <el-icon class="arrow"><Right /></el-icon>
              <div class="trace-node">
                <el-icon><Coin /></el-icon>
                <span>Java 后端</span>
                <em>8080</em>
              </div>
              <el-icon class="arrow"><Right /></el-icon>
              <div class="trace-node">
                <el-icon><Cpu /></el-icon>
                <span>Python AI 服务</span>
                <em>8000</em>
              </div>
              <el-icon class="arrow"><Right /></el-icon>
              <div class="trace-node highlight">
                <el-icon><MagicStick /></el-icon>
                <span>DeepSeek</span>
                <em>{{ result.source === 'llm' ? '已调用' : '未调用' }}</em>
              </div>
            </div>
            <div class="trace-note">
              后端先查库拿到真实的员工档案与全部上架套餐，组装成结构化 JSON 后调用 AI 微服务；
              AI 微服务再决定是否调用大模型。<b>API Key 只存在于 Python 服务端，前端与浏览器完全接触不到</b>，
              这是安全设计上的关键一环。
            </div>
          </el-card>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { Refresh, Calendar } from '@element-plus/icons-vue'
import { aiRecommend, getEmployeeList } from '../api'
import { isEmployee, getEmpId } from '../utils/auth'

const route = useRoute()

const loading = ref(false)
const employees = ref([])
const result = ref(null)
const formRef = ref(null)

const form = reactive({
  empId: null,
  age: 45,
  gender: '男',
  position: '',
  workType: '常规',
  remark: ''
})

const rules = {
  age: [{ required: true, message: '请输入年龄', trigger: 'blur' }]
}

/** 把 "血压、血脂四项、心电图" 拆成标签数组 */
const focusList = computed(() => {
  const s = result.value?.focusItems || ''
  return s.split(/[、,，]/).map((x) => x.trim()).filter(Boolean)
})

const handleEmpChange = (id) => {
  const emp = employees.value.find((e) => e.id === id)
  if (emp) {
    form.age = emp.age
    form.gender = emp.gender
    form.position = emp.position
    form.workType = emp.workType || '常规'
    ElMessage.success(`已带入 ${emp.name} 的档案`)
  }
}

const handleRecommend = async () => {
  if (formRef.value) {
    try {
      await formRef.value.validate()
    } catch (e) {
      return
    }
  }

  loading.value = true
  try {
    const res = await aiRecommend({
      empId: form.empId || undefined,
      age: form.empId ? undefined : form.age,
      gender: form.empId ? undefined : form.gender,
      position: form.empId ? undefined : form.position,
      workType: form.empId ? undefined : form.workType,
      remark: form.remark || undefined
    })
    result.value = res.tag
    ElMessage.success(
      res.tag.source === 'llm' ? '大模型推荐完成' : '推荐完成（本地规则引擎）'
    )
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  const res = await getEmployeeList()
  employees.value = res.tag || []

  // 员工角色：锁定为本人档案，避免推荐时越权查看他人信息
  if (isEmployee()) {
    const self = getEmpId()
    if (self) {
      form.empId = self
      handleEmpChange(self)
    }
  }

  // 从员工列表页点"智能推荐"带过来的 empId，直接预填
  const qEmpId = Number(route.query.empId)
  if (qEmpId && !isEmployee()) {
    form.empId = qEmpId
    handleEmpChange(qEmpId)
    handleRecommend()
  }
})
</script>

<style scoped>
.input-card,
.result-card,
.trace-card,
.result-empty {
  border-radius: 12px;
  border: 1px solid #ebeef5;
  margin-bottom: 16px;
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

.divider-text {
  font-size: 12px;
  color: #c0c4cc;
}

.submit-btn {
  width: 100%;
  height: 44px;
  font-size: 15px;
  letter-spacing: 1px;
  background: linear-gradient(90deg, #2b7de9, #4a9bff);
  border: none;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

/* 空状态提示 */
.empty-hint {
  display: flex;
  flex-direction: column;
  gap: 12px;
  margin-top: 10px;
  text-align: left;
  max-width: 380px;
}

.hint-item {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 12.5px;
  color: #909399;
  line-height: 1.6;
}

.hint-item .el-icon {
  color: #2b7de9;
  flex-shrink: 0;
}

/* 推荐结果 */
.pkg-highlight {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 20px;
  border-radius: 12px;
  background: linear-gradient(120deg, #1a4a8a 0%, #2b7de9 60%, #56ccf2 100%);
  color: #fff;
  margin-bottom: 20px;
  box-shadow: 0 6px 18px rgba(43, 125, 233, 0.26);
}

.pkg-icon {
  width: 54px;
  height: 54px;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.2);
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.pkg-info {
  flex: 1;
  min-width: 0;
}

.pkg-code {
  font-size: 11.5px;
  opacity: 0.8;
  font-family: 'SF Mono', Menlo, monospace;
  letter-spacing: 0.5px;
}

.pkg-name {
  font-size: 21px;
  font-weight: 700;
  margin: 4px 0 6px;
}

.pkg-conclusion {
  font-size: 13px;
  opacity: 0.92;
}

.pkg-time {
  text-align: center;
  flex-shrink: 0;
  padding-left: 16px;
  border-left: 1px solid rgba(255, 255, 255, 0.25);
}

.time-num {
  font-size: 26px;
  font-weight: 700;
  line-height: 1.1;
}

.time-label {
  font-size: 11px;
  opacity: 0.8;
  margin-top: 2px;
}

.section {
  margin-bottom: 18px;
}

.section-title {
  font-size: 13.5px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 10px;
  display: flex;
  align-items: center;
  gap: 6px;
}

.section-body {
  font-size: 13.5px;
  line-height: 1.85;
  color: #303133;
  background: #f7f9fc;
  border-radius: 8px;
  padding: 12px 14px;
}

.section-body.advice {
  border-left: 3px solid #67c23a;
  background: rgba(103, 194, 58, 0.06);
}

.tags-wrap {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}

.focus-tag {
  border-radius: 6px;
}

.result-actions {
  display: flex;
  gap: 10px;
  justify-content: flex-end;
  padding-top: 4px;
}

/* 技术链路 */
.trace-flow {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
  padding: 6px 0 16px;
}

.trace-node {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 4px;
  padding: 12px 16px;
  border-radius: 10px;
  background: #f7f9fc;
  border: 1px solid #e4e8ee;
  min-width: 96px;
}

.trace-node .el-icon {
  font-size: 20px;
  color: #2b7de9;
}

.trace-node span {
  font-size: 12.5px;
  font-weight: 500;
  color: #303133;
}

.trace-node em {
  font-style: normal;
  font-size: 10.5px;
  color: #909399;
}

.trace-node.highlight {
  background: rgba(43, 125, 233, 0.08);
  border-color: rgba(43, 125, 233, 0.3);
}

.arrow {
  color: #c0c4cc;
  font-size: 14px;
}

.trace-note {
  font-size: 12.5px;
  line-height: 1.8;
  color: #606266;
  background: #fafbfc;
  border-radius: 8px;
  padding: 12px 14px;
}

.trace-note b {
  color: #2b7de9;
}
</style>
