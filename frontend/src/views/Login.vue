<template>
  <div class="login-page">
    <!-- 左侧品牌区：录视频时这里是最上镜的一块 -->
    <div class="brand-side">
      <div class="brand-inner">
        <div class="brand-logo">
          <el-icon :size="30"><FirstAidKit /></el-icon>
        </div>
        <h1 class="brand-title">智康云</h1>
        <p class="brand-sub">企业员工健康管理与体检服务平台</p>
        <div class="brand-divider"></div>
        <ul class="brand-points">
          <li>
            <el-icon><MagicStick /></el-icon>
            <span>国产大模型驱动，把体检报告翻译成大白话</span>
          </li>
          <li>
            <el-icon><DataAnalysis /></el-icon>
            <span>按年龄、岗位、职业危害智能推荐体检套餐</span>
          </li>
          <li>
            <el-icon><Lock /></el-icon>
            <span>JWT 鉴权 + 图形验证码，数据全程可追溯</span>
          </li>
        </ul>
        <div class="brand-footer">打破传统医疗数据壁垒，用国产大模型赋予健康报告"温度"</div>
      </div>
    </div>

    <!-- 右侧登录表单 -->
    <div class="form-side">
      <div class="form-box">
        <h2 class="form-title">欢迎登录</h2>
        <p class="form-sub">请使用企业分配的账号登录系统</p>

        <el-form :model="form" :rules="rules" ref="formRef" @keyup.enter="handleLogin">
          <el-form-item prop="username">
            <el-input
              v-model="form.username"
              placeholder="请输入用户名"
              size="large"
              :prefix-icon="User"
              clearable
            />
          </el-form-item>

          <el-form-item prop="password">
            <el-input
              v-model="form.password"
              type="password"
              placeholder="请输入密码"
              size="large"
              :prefix-icon="Lock"
              show-password
              clearable
            />
          </el-form-item>

          <el-form-item prop="code">
            <div class="captcha-row">
              <el-input
                v-model="form.code"
                placeholder="请输入验证码"
                size="large"
                :prefix-icon="Key"
                clearable
                @keyup.enter="handleLogin"
              />
              <div class="captcha-img" @click="loadCaptcha" title="点击刷新验证码">
                <img v-if="captchaImg" :src="captchaImg" alt="验证码" />
                <div v-else class="captcha-loading">
                  <el-icon class="is-loading"><Loading /></el-icon>
                </div>
              </div>
            </div>
          </el-form-item>

          <el-button
            type="primary"
            size="large"
            class="login-btn"
            :loading="loading"
            @click="handleLogin"
          >
            {{ loading ? '登录中...' : '登 录' }}
          </el-button>
        </el-form>

        <!-- 演示账号提示：录视频前自己方便，也不影响观感 -->
        <div class="demo-tip">
          <div class="tip-title">
            <el-icon><InfoFilled /></el-icon>
            演示账号
          </div>
          <div class="tip-accounts">
            <span
              v-for="acc in demoAccounts"
              :key="acc.username"
              class="tip-account"
              @click="fillAccount(acc)"
            >
              {{ acc.username }} / {{ acc.password }}
              <em>{{ acc.label }}</em>
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { User, Lock, Key } from '@element-plus/icons-vue'
import { getCaptcha, login } from '../api'

const router = useRouter()
const route = useRoute()

const formRef = ref(null)
const loading = ref(false)
const captchaImg = ref('')
// 验证码临时 Token，登录时要一起提交给后端
const captchaToken = ref('')

const demoAccounts = [
  { username: 'admin', password: '123456', label: '管理员' },
  { username: 'doctor', password: '123456', label: '医生' },
  { username: 'employee', password: '123456', label: '员工' }
]

const form = reactive({
  username: 'admin',
  password: '123456',
  code: ''
})

const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }],
  code: [{ required: true, message: '请输入验证码', trigger: 'blur' }]
}

/** 拉验证码图片。注意后端返回的 code 字段其实是临时 Token，不是明文验证码 */
const loadCaptcha = async () => {
  try {
    captchaImg.value = ''
    const res = await getCaptcha()
    captchaImg.value = res.tag.tiger.base64
    captchaToken.value = res.tag.tiger.code
    form.code = ''
  } catch (e) {
    ElMessage.error('验证码加载失败，请检查后端是否启动')
  }
}

const fillAccount = (acc) => {
  form.username = acc.username
  form.password = acc.password
}

const handleLogin = async () => {
  if (!formRef.value) return
  try {
    await formRef.value.validate()
  } catch (e) {
    return
  }

  loading.value = true
  try {
    const res = await login({
      username: form.username.trim(),
      password: form.password,
      code: form.code.trim(),
      captchaToken: captchaToken.value
    })

    // 课程 10-23 规定：localStorage 的键名必须是 token
    localStorage.setItem('token', res.tag.token)
    localStorage.setItem('userInfo', JSON.stringify({
      username: res.tag.username,
      realName: res.tag.realName,
      role: res.tag.role,
      empId: res.tag.empId
    }))

    ElMessage.success(`欢迎回来，${res.tag.realName || res.tag.username}`)
    const redirect = route.query.redirect || '/dashboard'
    router.push(redirect)
  } catch (e) {
    // 登录失败要刷新验证码，因为临时 Token 里的是旧答案
    loadCaptcha()
  } finally {
    loading.value = false
  }
}

onMounted(loadCaptcha)
</script>

<style scoped>
.login-page {
  display: flex;
  height: 100vh;
  background: #f0f2f5;
}

/* ---------- 左侧品牌区 ---------- */
.brand-side {
  flex: 1.1;
  background: linear-gradient(135deg, #1a4a8a 0%, #2b7de9 55%, #56ccf2 100%);
  display: flex;
  align-items: center;
  justify-content: center;
  position: relative;
  overflow: hidden;
}

/* 背景装饰光斑，纯 CSS 不用图片 */
.brand-side::before,
.brand-side::after {
  content: '';
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.08);
}
.brand-side::before {
  width: 420px;
  height: 420px;
  top: -120px;
  right: -100px;
}
.brand-side::after {
  width: 300px;
  height: 300px;
  bottom: -100px;
  left: -80px;
}

.brand-inner {
  position: relative;
  z-index: 1;
  color: #fff;
  max-width: 460px;
  padding: 0 40px;
}

.brand-logo {
  width: 62px;
  height: 62px;
  border-radius: 18px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(10px);
  display: flex;
  align-items: center;
  justify-content: center;
  margin-bottom: 22px;
}

.brand-title {
  font-size: 40px;
  font-weight: 700;
  letter-spacing: 4px;
  margin-bottom: 10px;
}

.brand-sub {
  font-size: 16px;
  opacity: 0.88;
  letter-spacing: 1px;
}

.brand-divider {
  width: 56px;
  height: 3px;
  background: rgba(255, 255, 255, 0.6);
  border-radius: 2px;
  margin: 30px 0;
}

.brand-points {
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 18px;
}

.brand-points li {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  font-size: 14.5px;
  line-height: 1.6;
  opacity: 0.95;
}

.brand-points li .el-icon {
  margin-top: 2px;
  font-size: 18px;
  flex-shrink: 0;
}

.brand-footer {
  margin-top: 46px;
  font-size: 13px;
  opacity: 0.75;
  font-style: italic;
  border-left: 3px solid rgba(255, 255, 255, 0.4);
  padding-left: 14px;
  line-height: 1.7;
}

/* ---------- 右侧表单区 ---------- */
.form-side {
  flex: 0.9;
  display: flex;
  align-items: center;
  justify-content: center;
  background: #fff;
}

.form-box {
  width: 380px;
}

.form-title {
  font-size: 26px;
  font-weight: 600;
  color: #1f2d3d;
  margin-bottom: 8px;
}

.form-sub {
  font-size: 13px;
  color: #909399;
  margin-bottom: 30px;
}

.captcha-row {
  display: flex;
  gap: 10px;
  width: 100%;
}

.captcha-img {
  width: 130px;
  height: 40px;
  flex-shrink: 0;
  border-radius: 6px;
  overflow: hidden;
  cursor: pointer;
  border: 1px solid #dcdfe6;
  background: #f5f7fa;
  display: flex;
  align-items: center;
  justify-content: center;
}

.captcha-img img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}

.captcha-loading {
  color: #c0c4cc;
}

.login-btn {
  width: 100%;
  height: 44px;
  font-size: 16px;
  letter-spacing: 4px;
  background: linear-gradient(90deg, #2b7de9, #4a9bff);
  border: none;
  margin-top: 6px;
}

.login-btn:hover {
  background: linear-gradient(90deg, #1f6fd4, #3d8ff5);
}

.demo-tip {
  margin-top: 28px;
  padding: 14px 16px;
  background: #f7f9fc;
  border: 1px dashed #d5dde8;
  border-radius: 10px;
}

.tip-title {
  font-size: 12px;
  color: #909399;
  display: flex;
  align-items: center;
  gap: 5px;
  margin-bottom: 10px;
}

.tip-accounts {
  display: flex;
  flex-direction: column;
  gap: 6px;
}

.tip-account {
  font-size: 12.5px;
  color: #2b7de9;
  cursor: pointer;
  font-family: 'SF Mono', Menlo, Consolas, monospace;
}

.tip-account:hover {
  text-decoration: underline;
}

.tip-account em {
  font-style: normal;
  color: #909399;
  margin-left: 6px;
  font-family: inherit;
}

/* 小屏适配：录视频用电脑，但答辩现场可能有投影 */
@media (max-width: 980px) {
  .brand-side {
    display: none;
  }
  .form-side {
    flex: 1;
  }
}
</style>
