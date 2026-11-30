<template>
  <div>
    <el-card>
      <el-form inline>
        <el-form-item label="角色">
          <el-select v-model="query.role" clearable style="width:130px" @change="load">
            <el-option label="管理员" value="ADMIN"/>
            <el-option label="教师" value="TEACHER"/>
            <el-option label="学生" value="STUDENT"/>
          </el-select>
        </el-form-item>
        <el-form-item label="班级">
          <el-select v-model="query.classId" clearable style="width:170px" @change="load">
            <el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id"/>
          </el-select>
        </el-form-item>
        <el-button type="primary" @click="openCreate">新增用户</el-button>
        <el-button @click="load">刷新</el-button>
      </el-form>
      <el-table :data="page.records" border stripe>
        <el-table-column prop="id" label="ID" width="70"/>
        <el-table-column prop="username" label="账号"/>
        <el-table-column prop="realName" label="姓名"/>
        <el-table-column label="角色" width="100">
          <template #default="{row}">{{ roleText[row.role] }}</template>
        </el-table-column>
        <el-table-column prop="className" label="班级"/>
        <el-table-column label="状态" width="90">
          <template #default="{row}">
            <el-tag :type="row.status===1?'success':'info'">{{ row.status===1?'启用':'停用' }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="150">
          <template #default="{row}">
            <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
            <el-popconfirm title="删除该用户？" @confirm="remove(row.id)">
              <template #reference><el-button link type="danger">删除</el-button></template>
            </el-popconfirm>
          </template>
        </el-table-column>
      </el-table>
      <el-pagination style="margin-top:12px" layout="total,prev,pager,next"
                     :total="page.total" :current-page="pageNum" :page-size="10"
                     @current-change="p => { pageNum = p; load() }"/>
    </el-card>

    <el-dialog v-model="dialog" :title="form.id ? '编辑用户' : '新增用户'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="账号"><el-input v-model="form.username"/></el-form-item>
        <el-form-item label="姓名"><el-input v-model="form.realName"/></el-form-item>
        <el-form-item label="密码">
          <el-input v-model="form.password" type="password"
                    :placeholder="form.id ? '留空表示不修改' : '至少6位'"/>
        </el-form-item>
        <el-form-item label="角色">
          <el-select v-model="form.role" style="width:100%">
            <el-option label="管理员" value="ADMIN"/>
            <el-option label="教师" value="TEACHER"/>
            <el-option label="学生" value="STUDENT"/>
          </el-select>
        </el-form-item>
        <el-form-item label="班级">
          <el-select v-model="form.classId" clearable style="width:100%">
            <el-option v-for="c in classes" :key="c.id" :label="c.className" :value="c.id"/>
          </el-select>
        </el-form-item>
        <el-form-item label="状态">
          <el-switch v-model="form.status" :active-value="1" :inactive-value="0"/>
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
import { userPage, createUser, updateUser, deleteUser, classList } from '../../utils/api'

const roleText = { ADMIN: '管理员', TEACHER: '教师', STUDENT: '学生' }
const pageNum = ref(1)
const page = ref({ records: [], total: 0 })
const query = reactive({ role: null, classId: null })
const classes = ref([])
const dialog = ref(false)
const form = reactive({ id: null, username: '', realName: '', password: '', role: 'STUDENT', classId: null, status: 1 })

const load = async () => {
  page.value = await userPage({ pageNum: pageNum.value, pageSize: 10, role: query.role, classId: query.classId })
}
onMounted(async () => {
  classes.value = await classList()
  load()
})

const openCreate = () => {
  Object.assign(form, { id: null, username: '', realName: '', password: '', role: 'STUDENT', classId: null, status: 1 })
  dialog.value = true
}
const openEdit = (row) => {
  Object.assign(form, { id: row.id, username: row.username, realName: row.realName, password: '', role: row.role, classId: row.classId, status: row.status })
  dialog.value = true
}
const save = async () => {
  if (form.id) await updateUser({ ...form })
  else await createUser({ ...form })
  ElMessage.success('保存成功')
  dialog.value = false
  load()
}
const remove = async (id) => { await deleteUser(id); load() }
</script>
