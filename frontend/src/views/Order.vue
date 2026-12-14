<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><Calendar /></el-icon>
          体检预约
        </div>
        <div class="page-subtitle">管理员工体检预约单，支持新建、改期与取消</div>
      </div>
      <el-button type="primary" :icon="Plus" @click="handleAdd">新建预约</el-button>
    </div>

    <el-card shadow="never" class="table-card">
      <div class="filter-bar">
        <el-select
          v-model="query.status"
          placeholder="全部状态"
          clearable
          style="width: 150px"
          @change="handleSearch"
        >
          <el-option label="待体检" value="待体检" />
          <el-option label="已完成" value="已完成" />
          <el-option label="已取消" value="已取消" />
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
        <el-table-column prop="orderNo" label="预约单号" width="180" />
        <el-table-column label="员工" width="130">
          <template #default="{ row }">
            <div class="emp-cell">
              <span>{{ empName(row.empId) }}</span>
              <em>{{ empMeta(row.empId) }}</em>
            </div>
          </template>
        </el-table-column>
        <el-table-column label="套餐" min-width="180">
          <template #default="{ row }">
            {{ pkgName(row.packageId) }}
          </template>
        </el-table-column>
        <el-table-column prop="hospital" label="体检机构" width="150" show-overflow-tooltip />
        <el-table-column label="体检日期" width="120" align="center">
          <template #default="{ row }">
            {{ row.checkupDate }}
          </template>
        </el-table-column>
        <el-table-column label="状态" width="100" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTag(row.status)" size="small">{{ row.status }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column prop="remark" label="备注" min-width="140" show-overflow-tooltip />
        <el-table-column label="操作" width="230" fixed="right" align="center">
          <template #default="{ row }">
            <el-button
              v-if="row.status !== '已取消'"
              text
              type="success"
              size="small"
              @click="handleToggleStatus(row)"
            >
              {{ row.status === '待体检' ? '完成体检' : '恢复待体检' }}
            </el-button>
            <el-button
              v-if="row.status === '待体检'"
              text
              type="warning"
              size="small"
              @click="handleCancel(row)"
            >取消</el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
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

    <el-dialog v-model="dialogVisible" title="新建体检预约" width="520px" destroy-on-close>
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-form-item label="员工" prop="empId">
          <!-- 员工角色只能为本人预约，直接锁定显示，不给选择 -->
          <el-input v-if="isEmployee()" :model-value="selfLabel" disabled />
          <el-select v-else v-model="form.empId" placeholder="请选择员工" filterable style="width: 100%">
            <el-option
              v-for="e in employees"
              :key="e.id"
              :label="`${e.name}（${e.empNo}，${e.age}岁）`"
              :value="e.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="体检套餐" prop="packageId">
          <el-select v-model="form.packageId" placeholder="请选择套餐" style="width: 100%">
            <el-option
              v-for="p in packages"
              :key="p.id"
              :label="`${p.packageName}（¥${p.price}）`"
              :value="p.id"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="体检日期" prop="checkupDate">
          <el-date-picker
            v-model="form.checkupDate"
            type="date"
            placeholder="选择日期"
            value-format="YYYY-MM-DD"
            :disabled-date="disabledDate"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item label="体检机构">
          <el-input v-model="form.hospital" placeholder="默认：智康云体检中心" />
        </el-form-item>

        <el-form-item label="备注">
          <el-input v-model="form.remark" type="textarea" :rows="2" placeholder="选填" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">提交预约</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import {
  getOrderPage, addOrder, cancelOrder, deleteOrder, updateOrderStatus,
  getEmployeeList, getPackageList
} from '../api'
import { checkPerm, canOperateOrder, isEmployee, getEmpId, getUserInfo } from '../utils/auth'

const loading = ref(false)
const saving = ref(false)
const tableData = ref([])
const total = ref(0)
const employees = ref([])
const packages = ref([])

const query = reactive({ current: 1, size: 10, status: '' })

const dialogVisible = ref(false)
const formRef = ref(null)
const form = reactive({
  empId: null,
  packageId: null,
  checkupDate: '',
  hospital: '智康云体检中心',
  remark: ''
})

const rules = {
  empId: [{ required: true, message: '请选择员工', trigger: 'change' }],
  packageId: [{ required: true, message: '请选择套餐', trigger: 'change' }],
  checkupDate: [{ required: true, message: '请选择体检日期', trigger: 'change' }]
}

const empName = (id) => employees.value.find((e) => e.id === id)?.name || '-'
const empMeta = (id) => {
  const e = employees.value.find((x) => x.id === id)
  return e ? `${e.age}岁 ${e.gender}` : ''
}
const pkgName = (id) => packages.value.find((p) => p.id === id)?.packageName || '-'

/** 员工角色时，预约对话框里锁定的"本人"标签 */
const selfLabel = computed(() => {
  const u = getUserInfo()
  return `本人（${u.realName || u.username || '员工'}）`
})

const statusTag = (s) => {
  const map = { 待体检: 'warning', 已完成: 'success', 已取消: 'info' }
  return map[s] || 'info'
}

/** 不能选过去的日期 */
const disabledDate = (date) => date.getTime() < Date.now() - 86400000

const loadData = async () => {
  loading.value = true
  try {
    const res = await getOrderPage({
      current: query.current,
      size: query.size,
      status: query.status || undefined
    })
    tableData.value = res.tag.records || []
    total.value = Number(res.tag.total) || 0
  } finally {
    loading.value = false
  }
}

const loadOptions = async () => {
  const [e, p] = await Promise.all([getEmployeeList(), getPackageList()])
  employees.value = e.tag || []
  packages.value = p.tag || []
}

const handleSearch = () => {
  query.current = 1
  loadData()
}

const handleReset = () => {
  query.status = ''
  handleSearch()
}

const openDialog = async () => {
  await loadOptions()
  Object.assign(form, {
    // 员工角色强制锁定为本人；管理员默认空，手动选择
    empId: isEmployee() ? getEmpId() : null,
    packageId: null,
    checkupDate: '',
    hospital: '智康云体检中心',
    remark: ''
  })
  dialogVisible.value = true
}

/** 新建预约：无权限只提示，不打开弹窗 */
const handleAdd = () => {
  if (!checkPerm('order:add')) return
  openDialog()
}

const handleSave = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }
  saving.value = true
  try {
    await addOrder(form)
    ElMessage.success('预约成功')
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

const handleCancel = async (row) => {
  if (!canOperateOrder(row)) {
    ElMessage.warning('权限不足')
    return
  }
  try {
    await ElMessageBox.confirm(`确定取消预约单「${row.orderNo}」吗？`, '取消预约', {
      type: 'warning',
      confirmButtonText: '确定取消',
      cancelButtonText: '再想想'
    })
    await cancelOrder(row.id)
    ElMessage.success('已取消')
    loadData()
  } catch (e) {
    // 取消
  }
}

/** 切换体检状态：医生/管理员可在「待体检」「已完成」之间自由切换 */
const handleToggleStatus = async (row) => {
  if (!checkPerm('order:status')) return
  const next = row.status === '待体检' ? '已完成' : '待体检'
  try {
    await ElMessageBox.confirm(
      `确定将预约单「${row.orderNo}」状态切换为「${next}」吗？`,
      '切换体检状态',
      { type: 'warning', confirmButtonText: '确定', cancelButtonText: '取消' }
    )
    await updateOrderStatus(row.id, next)
    ElMessage.success('状态已更新')
    loadData()
  } catch (e) {
    // 取消
  }
}

const handleDelete = async (row) => {
  if (!canOperateOrder(row)) {
    ElMessage.warning('权限不足')
    return
  }
  try {
    await ElMessageBox.confirm(`确定删除预约单「${row.orderNo}」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确定删除',
      cancelButtonText: '取消'
    })
    await deleteOrder(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
    // 取消
  }
}

onMounted(async () => {
  await loadOptions()
  loadData()
})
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

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
