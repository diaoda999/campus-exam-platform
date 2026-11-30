<template>
  <div>
    <el-card>
      <el-form inline>
        <el-button type="primary" @click="openCreate">新增班级</el-button>
        <el-button @click="load">刷新</el-button>
      </el-form>
      <el-table :data="classes" border stripe>
        <el-table-column prop="id" label="ID" width="70"/>
        <el-table-column prop="className" label="班级名称"/>
        <el-table-column label="班主任">
          <template #default="{row}">{{ teacherName(row.teacherId) }}</template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{row}">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-popconfirm title="删除该班级？" @confirm="remove(row.id)">
              <template #reference><el-button link type="danger">删除</el-button></template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
    </el-card>

    <el-dialog v-model="dialog" :title="form.id ? '编辑班级' : '新增班级'" width="420px">
      <el-form label-width="90px">
        <el-form-item label="班级名称"><el-input v-model="form.className"/></el-form-item>
        <el-form-item label="班主任">
          <el-select v-model="form.teacherId" clearable style="width:100%">
            <el-option v-for="t in teachers" :key="t.id" :label="t.realName || t.username" :value="t.id"/>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog=false">取消</el-button>
        <el-button type="primary" @click="save">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { classList, saveClass, deleteClass, userPage } from '../../utils/api'

const classes = ref([])
const teachers = ref([])
const dialog = ref(false)
const form = reactive({ id: null, className: '', teacherId: null })

const load = async () => { classes.value = await classList() }
onMounted(async () => {
  load()
  teachers.value = (await userPage({ pageNum: 1, pageSize: 100, role: 'TEACHER' })).records
})

const teacherName = (id) => {
  const t = teachers.value.find(x => x.id === id)
  return t ? (t.realName || t.username) : ''
}
const openCreate = () => {
  Object.assign(form, { id: null, className: '', teacherId: null })
  dialog.value = true
}
const openEdit = (row) => {
  Object.assign(form, { id: row.id, className: row.className, teacherId: row.teacherId })
  dialog.value = true
}
const save = async () => {
  await saveClass({ ...form })
  ElMessage.success('保存成功')
  dialog.value = false
  load()
}
const remove = async (id) => { await deleteClass(id); load() }
</script>
