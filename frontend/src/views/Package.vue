<template>
  <div class="page-container">
    <div class="page-header">
      <div>
        <div class="page-title">
          <el-icon><Box /></el-icon>
          体检套餐
        </div>
        <div class="page-subtitle">
          维护套餐与所含项目，AI 推荐时会从这里的上架套餐中择优选择，不会凭空编造
        </div>
      </div>
      <el-button type="primary" :icon="Plus" @click="handleAdd">新增套餐</el-button>
    </div>

    <el-card shadow="never" class="table-card">
      <div class="filter-bar">
        <el-input
          v-model="query.keyword"
          placeholder="搜索套餐名称"
          clearable
          :prefix-icon="Search"
          style="width: 220px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-select
          v-model="query.gender"
          placeholder="适用性别"
          clearable
          style="width: 140px"
          @change="handleSearch"
        >
          <el-option label="男" value="男" />
          <el-option label="女" value="女" />
          <el-option label="通用" value="通用" />
        </el-select>
        <el-button type="primary" :icon="Search" @click="handleSearch">查询</el-button>
      </div>

      <el-table
        :data="tableData"
        v-loading="loading"
        stripe
        border
        :header-cell-style="{ background: '#fafbfc', color: '#1f2d3d', fontWeight: 600 }"
      >
        <el-table-column prop="packageCode" label="套餐编码" width="130" />
        <el-table-column prop="packageName" label="套餐名称" min-width="180">
          <template #default="{ row }">
            <el-link type="primary" :underline="false" @click="showDetail(row)">
              {{ row.packageName }}
            </el-link>
          </template>
        </el-table-column>
        <el-table-column label="适用性别" width="90" align="center">
          <template #default="{ row }">
            <el-tag size="small" effect="plain">{{ row.suitableGender }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="适用年龄" width="110" align="center">
          <template #default="{ row }">
            {{ row.ageMin }} - {{ row.ageMax }} 岁
          </template>
        </el-table-column>
        <el-table-column label="价格" width="100" align="right">
          <template #default="{ row }">
            <span class="price">¥{{ row.price }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="description" label="套餐说明" min-width="200" show-overflow-tooltip />
        <el-table-column label="状态" width="80" align="center">
          <template #default="{ row }">
            <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">
              {{ row.status === 1 ? '上架' : '下架' }}
            </el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160" fixed="right" align="center">
          <template #default="{ row }">
            <el-button text type="primary" size="small" @click="showDetail(row)">详情</el-button>
            <el-button text type="primary" size="small" @click="handleEdit(row)">编辑</el-button>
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

    <!-- 套餐详情（含项目清单） -->
    <el-dialog v-model="detailVisible" title="套餐详情" width="720px">
      <div v-if="detail.pkg" class="detail-head">
        <div class="detail-title">{{ detail.pkg.packageName }}</div>
        <div class="detail-meta">
          <el-tag size="small" effect="plain">{{ detail.pkg.suitableGender }}</el-tag>
          <span>{{ detail.pkg.ageMin }} - {{ detail.pkg.ageMax }} 岁</span>
          <span class="price">¥{{ detail.pkg.price }}</span>
          <span>共 {{ detail.itemCount }} 项</span>
        </div>
        <div class="detail-desc">{{ detail.pkg.description }}</div>
      </div>

      <el-table
        :data="detail.items"
        size="small"
        border
        max-height="360"
        :header-cell-style="{ background: '#fafbfc' }"
      >
        <el-table-column prop="itemCode" label="项目编码" width="110" />
        <el-table-column prop="itemName" label="项目名称" width="150" />
        <el-table-column prop="category" label="分类" width="110" />
        <el-table-column label="参考区间" width="150">
          <template #default="{ row }">
            <span v-if="row.refMin !== null && row.refMax !== null">
              {{ row.refMin }} - {{ row.refMax }} {{ row.unit }}
            </span>
            <span v-else class="text-muted">定性检查</span>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <!-- 新增/编辑套餐 -->
    <el-dialog
      v-model="dialogVisible"
      :title="form.id ? '编辑套餐' : '新增套餐'"
      width="760px"
      destroy-on-close
      top="4vh"
    >
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="套餐编码" prop="packageCode">
              <el-input v-model="form.packageCode" placeholder="如 PKG009" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="套餐名称" prop="packageName">
              <el-input v-model="form.packageName" placeholder="请输入名称" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="适用性别" prop="suitableGender">
              <el-select v-model="form.suitableGender" style="width: 100%">
                <el-option label="男" value="男" />
                <el-option label="女" value="女" />
                <el-option label="通用" value="通用" />
              </el-select>
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="价格" prop="price">
              <el-input-number v-model="form.price" :min="0" :precision="2" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-row :gutter="12">
          <el-col :span="12">
            <el-form-item label="最小年龄" prop="ageMin">
              <el-input-number v-model="form.ageMin" :min="0" :max="100" style="width: 100%" />
            </el-form-item>
          </el-col>
          <el-col :span="12">
            <el-form-item label="最大年龄" prop="ageMax">
              <el-input-number v-model="form.ageMax" :min="0" :max="100" style="width: 100%" />
            </el-form-item>
          </el-col>
        </el-row>

        <el-form-item label="套餐说明">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="2"
            placeholder="描述这个套餐适合谁、重点查什么"
          />
        </el-form-item>

        <el-form-item label="状态">
          <el-radio-group v-model="form.status">
            <el-radio :value="1">上架</el-radio>
            <el-radio :value="0">下架</el-radio>
          </el-radio-group>
        </el-form-item>

        <!-- 套餐内项目 -->
        <el-form-item label="套餐项目">
          <div class="pkg-items">
            <div class="pkg-items-toolbar">
              <el-button size="small" type="primary" :icon="Plus" @click="openItemPicker">新增项目</el-button>
            </div>
            <el-table :data="formItems" size="small" border max-height="240">
              <el-table-column prop="itemCode" label="项目编码" width="110" />
              <el-table-column prop="itemName" label="项目名称" min-width="140" />
              <el-table-column prop="category" label="分类" width="100" />
              <el-table-column label="参考区间" width="150">
                <template #default="{ row }">
                  <span v-if="row.refMin !== null && row.refMin !== undefined && row.refMax !== null && row.refMax !== undefined">
                    {{ row.refMin }} - {{ row.refMax }} {{ row.unit }}
                  </span>
                  <span v-else class="text-muted">定性检查</span>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="130" align="center">
                <template #default="{ row, $index }">
                  <el-button text type="primary" size="small" @click="openItemEdit($index, row)">编辑</el-button>
                  <el-button text type="danger" size="small" @click="removeItem($index)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </div>
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="handleSave">保存</el-button>
      </template>
    </el-dialog>

    <!-- 选择项目（可多选） -->
    <el-dialog v-model="itemPickerVisible" title="选择项目" width="640px" top="6vh">
      <div class="filter-bar">
        <el-input
          v-model="itemPickerKeyword"
          placeholder="搜索项目名称/编码"
          clearable
          :prefix-icon="Search"
          style="width: 220px"
        />
        <el-select v-model="itemPickerCategory" placeholder="全部分类" clearable style="width: 150px">
          <el-option v-for="c in itemCategories" :key="c" :label="c" :value="c" />
        </el-select>
      </div>
      <el-table
        ref="pickerTableRef"
        :data="availableItems"
        size="small"
        border
        max-height="360"
        @selection-change="onPickerSelection"
      >
        <el-table-column type="selection" width="45" />
        <el-table-column prop="itemCode" label="项目编码" width="110" />
        <el-table-column prop="itemName" label="项目名称" min-width="160" />
        <el-table-column prop="category" label="分类" width="100" />
        <el-table-column prop="unit" label="单位" width="90" />
      </el-table>
      <template #footer>
        <el-button @click="itemPickerVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmAddItems">确定添加</el-button>
      </template>
    </el-dialog>

    <!-- 编辑单个项目（改选） -->
    <el-dialog v-model="itemEditVisible" title="编辑项目" width="480px" top="8vh">
      <el-form label-width="70px">
        <el-form-item label="项目">
          <el-select v-model="editingItemId" filterable placeholder="请选择项目" style="width: 100%">
            <el-option
              v-for="i in editAvailableItems"
              :key="i.id"
              :label="`${i.itemName}（${i.itemCode}）`"
              :value="i.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="itemEditVisible = false">取消</el-button>
        <el-button type="primary" @click="confirmEditItem">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { Plus, Search } from '@element-plus/icons-vue'
import {
  getPackagePage, getPackageDetail, addPackage, updatePackage, deletePackage,
  getItemList, getItemCategories
} from '../api'
import { checkPerm } from '../utils/auth'

const loading = ref(false)
const saving = ref(false)
const tableData = ref([])
const total = ref(0)

const query = reactive({ current: 1, size: 10, keyword: '', gender: '' })

const detailVisible = ref(false)
const detail = ref({ pkg: null, items: [], itemCount: 0 })

const dialogVisible = ref(false)
const formRef = ref(null)
const form = reactive({
  id: null,
  packageCode: '',
  packageName: '',
  suitableGender: '通用',
  ageMin: 18,
  ageMax: 60,
  price: 0,
  description: '',
  status: 1
})

const rules = {
  packageCode: [{ required: true, message: '请输入套餐编码', trigger: 'blur' }],
  packageName: [{ required: true, message: '请输入套餐名称', trigger: 'blur' }]
}

// ---------- 套餐内项目 ----------
const formItems = ref([])            // 当前编辑中的套餐项目列表
const allItems = ref([])             // 全部体检项目字典
const itemCategories = ref([])       // 项目分类

const itemPickerVisible = ref(false)
const itemPickerKeyword = ref('')
const itemPickerCategory = ref('')
const pickerTableRef = ref(null)
const selectedItems = ref([])        // 多选框选中的项目

const itemEditVisible = ref(false)
const editingItemId = ref(null)
const editingIndex = ref(-1)

const loadData = async () => {
  loading.value = true
  try {
    const res = await getPackagePage({
      current: query.current,
      size: query.size,
      keyword: query.keyword || undefined,
      gender: query.gender || undefined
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

const showDetail = async (row) => {
  const res = await getPackageDetail(row.id)
  detail.value = res.tag
  detailVisible.value = true
}

const loadItemDict = async () => {
  if (allItems.value.length) return
  const [items, cats] = await Promise.all([getItemList(), getItemCategories()])
  allItems.value = items.tag || []
  itemCategories.value = cats.tag || []
}

/** 把字典项目/套餐项目转成表单行结构（兼容 itemId 或 id 两种来源） */
const toFormItem = (i) => ({
  itemId: i.itemId ?? i.id,
  itemCode: i.itemCode,
  itemName: i.itemName,
  category: i.category,
  unit: i.unit,
  refMin: i.refMin,
  refMax: i.refMax,
  description: i.description
})

/** 新增套餐 */
const handleAdd = () => {
  if (!checkPerm('package:add')) return
  openDialog()
}

/** 编辑套餐 */
const handleEdit = (row) => {
  if (!checkPerm('package:edit')) return
  openDialog(row)
}

const openDialog = async (row) => {
  if (row) {
    Object.assign(form, {
      id: row.id,
      packageCode: row.packageCode,
      packageName: row.packageName,
      suitableGender: row.suitableGender,
      ageMin: row.ageMin,
      ageMax: row.ageMax,
      price: row.price,
      description: row.description,
      status: row.status
    })
    // 编辑时拉取已有项目，供增删改
    const res = await getPackageDetail(row.id)
    formItems.value = (res.tag.items || []).map(toFormItem)
  } else {
    Object.assign(form, {
      id: null,
      packageCode: '',
      packageName: '',
      suitableGender: '通用',
      ageMin: 18,
      ageMax: 60,
      price: 0,
      description: '',
      status: 1
    })
    formItems.value = []
  }
  dialogVisible.value = true
}

// ---------- 新增项目（多选） ----------
const availableItems = computed(() => {
  const kw = itemPickerKeyword.value.trim().toLowerCase()
  const cat = itemPickerCategory.value
  const existIds = formItems.value.map((i) => i.itemId)
  return allItems.value.filter((i) => {
    if (existIds.includes(i.id)) return false
    if (cat && i.category !== cat) return false
    if (kw && !i.itemName.toLowerCase().includes(kw) && !i.itemCode.toLowerCase().includes(kw)) return false
    return true
  })
})

const openItemPicker = async () => {
  await loadItemDict()
  itemPickerKeyword.value = ''
  itemPickerCategory.value = ''
  selectedItems.value = []
  itemPickerVisible.value = true
}

const onPickerSelection = (selection) => {
  selectedItems.value = selection
}

const confirmAddItems = () => {
  if (!selectedItems.value.length) {
    ElMessage.warning('请至少选择一个项目')
    return
  }
  const existIds = formItems.value.map((i) => i.itemId)
  let added = 0
  for (const it of selectedItems.value) {
    if (existIds.includes(it.id)) continue
    formItems.value.push(toFormItem(it))
    added++
  }
  ElMessage.success(`已添加 ${added} 个项目`)
  itemPickerVisible.value = false
}

// ---------- 编辑/删除单个项目 ----------
const editAvailableItems = computed(() => {
  // 除当前行外已选项目不可重复选
  const otherIds = formItems.value
    .filter((_, idx) => idx !== editingIndex.value)
    .map((i) => i.itemId)
  return allItems.value.filter((i) => !otherIds.includes(i.id))
})

const openItemEdit = async (index, row) => {
  await loadItemDict()
  editingIndex.value = index
  editingItemId.value = row.itemId
  itemEditVisible.value = true
}

const confirmEditItem = () => {
  const target = allItems.value.find((i) => i.id === editingItemId.value)
  if (!target) {
    ElMessage.warning('请选择项目')
    return
  }
  formItems.value.splice(editingIndex.value, 1, toFormItem(target))
  itemEditVisible.value = false
  ElMessage.success('已更新项目')
}

const removeItem = (index) => {
  formItems.value.splice(index, 1)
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
    const payload = {
      ...form,
      itemIds: formItems.value.map((i) => i.itemId)
    }
    if (form.id) {
      await updatePackage(payload)
      ElMessage.success('修改成功')
    } else {
      await addPackage(payload)
      ElMessage.success('新增成功')
    }
    dialogVisible.value = false
    loadData()
  } finally {
    saving.value = false
  }
}

const handleDelete = async (row) => {
  if (!checkPerm('package:delete')) return
  try {
    await ElMessageBox.confirm(`确定删除套餐「${row.packageName}」吗？`, '删除确认', {
      type: 'warning',
      confirmButtonText: '确定删除',
      cancelButtonText: '取消'
    })
    await deletePackage(row.id)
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

.price {
  color: #f56c6c;
  font-weight: 700;
  font-family: 'SF Mono', Menlo, monospace;
}

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}

.detail-head {
  padding-bottom: 16px;
  border-bottom: 1px solid #ebeef5;
  margin-bottom: 16px;
}

.detail-title {
  font-size: 18px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 10px;
}

.detail-meta {
  display: flex;
  gap: 16px;
  align-items: center;
  font-size: 13px;
  color: #606266;
  margin-bottom: 10px;
}

.detail-desc {
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}

.text-muted {
  color: #c0c4cc;
}

.pkg-items {
  width: 100%;
}

.pkg-items-toolbar {
  margin-bottom: 8px;
  text-align: right;
}
</style>
