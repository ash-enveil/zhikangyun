<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><User /></el-icon>
          员工管理
        </div>
        <div class="page-subtitle">
          维护企业员工基础档案，档案中的年龄、性别、岗位、工作性质是 AI 推荐体检套餐的依据
        </div>
      </div>
      <el-button type="primary" :icon="Plus" @click="handleAdd">新增员工</el-button>
    </div>

    <el-card shadow="never" class="table-card">
      <!-- 搜索栏 -->
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索姓名或工号"
          clearable
          :prefix-icon="Search"
          style="width: 220px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-model="query.deptId"
          placeholder="全部部门"
          clearable
          style="width: 160px"
          @change="handleSearch"
        >
          <el-option
            v-for="d in deptOptions"
            :key="d.id"
            :label="d.name"
            :value="d.id"
          />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
        <el-button :icon="Refresh" @click="handleReset">重置</el-button>
      </div>

      <!-- 表格 -->
      <el-table
        :data="tableData"
        v-loading="loading"
        stripe
        border
        style="width: 100%"
        :header-cell-style="{ background: '#fafbfc', color: '#1f2d3d', fontWeight: 600 }"
      >
        <el-table-column prop="empNo" label="工号" width="110" />
        <el-table-column prop="name" label="姓名" width="100">
          <template #default="{ row }">
            <div class="name-cell">
              <el-avatar :size="26" class="mini-avatar">
                {{ row.name?.charAt(0) }}
              </el-avatar>
              <span>{{ row.name }}</span>
            </div>
          </template>
        </el-table-column>
        <el-table-column prop="gender" label="性别" width="70" align="center" />
        <el-table-column prop="age" label="年龄" width="70" align="center" />
        <el-table-column prop="phone" label="联系电话" width="130" />
        <el-table-column label="部门" width="110">
          <template #default="{ row }">
            {{ deptName(row.deptId) }}
          </template>
        </el-table-column>
        <el-table-column prop="position" label="岗位" width="130" show-overflow-tooltip />
        <el-table-column label="工作性质" width="110" align="center">
          <template #default="{ row }">
            <el-tag size="small" :type="workTypeTag(row.workType)" effect="light">
              {{ row.workType || '未填写' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '在职' : '离职' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="190" fixed="right" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="$router.push({ path: '/ai-recommend', query: { empId: row.id } })">
              智能推荐
            </el-button>
            <el-button text type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
            <el-button text type="danger" size="small" @click="handleDelete(row)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>

      <!-- 分页 -->
      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="query.current"
          v-model:page-size="query.size"
          :page-sizes="[5, 10, 20, 50]"
          :total="total"
          layout="total, sizes, prev, pager, next, jumper"
          background
          @current-change="loadData"
          @size-change="handleSearch"
        />
      </div>
    </el-card>

    <!-- 新增/编辑弹窗 -->
    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑员工' : '新增员工'"
      width="560px"
      destroy-on-close
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="工号" prop="empNo">
              <el-input v-model="form.empNo" placeholder="如 EMP013" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="姓名" prop="name">
              <el-input v-model="form.name" placeholder="请输入姓名" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="性别" prop="gender">
              <el-radio-group v-model="form.gender">
                <el-radio value="男">男</el-radio>
                <el-radio value="女">女</el-radio>
              </el-radio-group>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="年龄" prop="age">
              <el-input-number v-model="form.age" :min="18" :max="70" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="部门" prop="deptId">
              <el-select v-model="form.deptId" placeholder="请选择部门" style="width: 100%">
                <el-option
                  v-for="d in deptOptions"
                  :key="d.id"
                  :label="d.name"
                  :value="d.id"
                />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="联系电话" prop="phone">
              <el-input v-model="form.phone" placeholder="手机号" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="岗位" prop="position">
          <el-input v-model="form.position" placeholder="如 研发工程师" />
        </el-form-item>

        <el-form-item label="工作性质" prop="workType">
          <el-select v-model="form.workType" placeholder="请选择（影响 AI 推荐结果）" style="width: 100%">
            <el-option label="久坐" value="久坐" />
            <el-option label="倒班" value="倒班" />
            <el-option label="外勤" value="外勤" />
            <el-option label="高温作业" value="高温作业" />
            <el-option label="粉尘作业" value="粉尘作业" />
            <el-option label="常规" value="常规" />
          </el-select>
        </el-form-item>

        <el-form-item label="状态">
          <el-switch
            v-model="form.status"
            :active-value="1"
            :inactive-value="0"
            active-text="在职"
            inactive-text="离职"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { Plus, Search, Refresh } from '@element-plus/icons-vue'
import {
  getEmployeePage, addEmployee, updateEmployee, deleteEmployee
} from '../api'
import { checkPerm } from '../utils/auth'

// 部门表没有单独接口，从员工数据里归纳不靠谱，这里直接按 schema 里的种子数据硬编码
// （真实项目应该有 /api/department/list，为了精简就没做，指南里会说明这是可扩展点）
const deptOptions = [
  { id: 1, name: '研发部' },
  { id: 2, name: '市场部' },
  { id: 3, name: '生产部' },
  { id: 4, name: '行政部' },
  { id: 5, name: '财务部' }
]

const loading = ref(false)
const saving = ref(false)
const tableData = ref([])
const total = ref(0)

const query = reactive({
  current: 1,
  size: 10,
  keyword: '',
  deptId: null
})

const dialogVisible = ref(false)
const formRef = ref(null)
const form = reactive({
  id: null,
  empNo: '',
  name: '',
  gender: '男',
  age: 30,
  deptId: null,
  position: '',
  phone: '',
  workType: '常规',
  status: 1
})

const rules = {
  empNo: [{ required: true, message: '请输入工号', trigger: 'blur' }],
  name: [{ required: true, message: '请输入姓名', trigger: 'blur' }],
  age: [{ required: true, message: '请输入年龄', trigger: 'blur' }],
  deptId: [{ required: true, message: '请选择部门', trigger: 'change' }]
}

const deptName = (id) => deptOptions.find((d) => d.id === id)?.name || '-'

const workTypeTag = (t) => {
  if (!t) return 'info'
  if (t.includes('高温') || t.includes('粉尘')) return 'danger'
  if (t.includes('倒班')) return 'warning'
  if (t.includes('久坐')) return 'primary'
  return 'info'
}

const loadData = async () => {
  loading.value = true
  try {
    const res = await getEmployeePage({
      current: query.current,
      size: query.size,
      keyword: query.keyword || undefined,
      deptId: query.deptId || undefined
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
  query.keyword = ''
  query.deptId = null
  handleSearch()
}

const openDialog = (row) => {
  if (row) {
    Object.assign(form, row)
  } else {
    Object.assign(form, {
      id: null,
      empNo: '',
      name: '',
      gender: '男',
      age: 30,
      deptId: null,
      position: '',
      phone: '',
      workType: '常规',
      status: 1
    })
  }
  dialogVisible.value = true
}

/** 新增：无权限只提示，不打开弹窗 */
const handleAdd = () => {
  if (!checkPerm('employee:add')) return
  openDialog()
}

/** 编辑：无权限只提示，不打开弹窗 */
const handleEdit = (row) => {
  if (!checkPerm('employee:edit')) return
  openDialog(row)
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
    if (form.id) {
      await updateEmployee(form)
      ElMessage.success('修改成功')
    } else {
      await addEmployee(form)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

const handleDelete = async (row) => {
  if (!checkPerm('employee:delete')) return
  try {
    await ElMessageBox.confirm(
      `确定删除员工「${row.name}」吗？删除后其体检记录将无法关联。`,
      '删除确认',
      { type: 'warning', confirmButtonText: '确定删除', cancelButtonText: '取消' }
    )
    await deleteEmployee(row.id)
    ElMessage.success('删除成功')
    loadData()
  } catch (e) {
    // 取消
  }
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

.name-cell {
  display: flex;
  align-items: center;
  gap: 8px;
}

.mini-avatar {
  background: linear-gradient(135deg, #2b7de9, #56ccf2);
  font-size: 12px;
  flex-shrink: 0;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>
