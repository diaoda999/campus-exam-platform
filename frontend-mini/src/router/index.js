import { createRouter, createWebHashHistory } from 'vue-router'
import { currentUser } from '../utils/api'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  {
    path: '/',
    component: () => import('../layout/MainLayout.vue'),
    redirect: () => (localStorage.getItem('role') === 'STUDENT' ? '/exam/list' : '/exam/manage'),
    children: [
      { path: 'question', meta: { roles: ['TEACHER', 'ADMIN'], title: '题库管理' }, component: () => import('../views/teacher/QuestionManage.vue') },
      { path: 'paper', meta: { roles: ['TEACHER', 'ADMIN'], title: '试卷与组卷' }, component: () => import('../views/teacher/PaperManage.vue') },
      { path: 'exam/manage', meta: { roles: ['TEACHER', 'ADMIN'], title: '考试管理' }, component: () => import('../views/teacher/ExamManage.vue') },
      { path: 'grade', meta: { roles: ['TEACHER', 'ADMIN'], title: '阅卷批改' }, component: () => import('../views/teacher/GradeCenter.vue') },
      { path: 'stat', meta: { roles: ['TEACHER', 'ADMIN'], title: '成绩统计' }, component: () => import('../views/teacher/StatBoard.vue') },
      { path: 'admin/users', meta: { roles: ['ADMIN'], title: '用户管理' }, component: () => import('../views/admin/UserManage.vue') },
      { path: 'admin/classes', meta: { roles: ['ADMIN'], title: '班级管理' }, component: () => import('../views/admin/ClassManage.vue') },
      { path: 'exam/list', meta: { roles: ['STUDENT'], title: '我的考试' }, component: () => import('../views/student/ExamList.vue') },
      { path: 'exam/room/:examId', meta: { roles: ['STUDENT'], title: '答题中', fullscreen: true }, component: () => import('../views/student/ExamRoom.vue') },
      { path: 'exam/result/:examId', meta: { roles: ['STUDENT'], title: '我的成绩' }, component: () => import('../views/student/MyResult.vue') }
    ]
  }
]

const router = createRouter({ history: createWebHashHistory(), routes })

const homeOf = (role) => (role === 'STUDENT' ? '/exam/list' : '/exam/manage')

router.beforeEach(async (to) => {
  if (to.path === '/login') return true
  if (!localStorage.getItem('token')) return '/login'
  let role
  try {
    const info = await currentUser()
    role = info.role
    localStorage.setItem('role', info.role)
    localStorage.setItem('realName', info.realName || '')
    localStorage.setItem('classId', info.classId ?? '')
  } catch {
    return '/login'
  }
  if (to.meta.roles && !to.meta.roles.includes(role)) return homeOf(role)
  return true
})

export default router
