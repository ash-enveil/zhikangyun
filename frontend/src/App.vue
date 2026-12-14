<template>
  <el-config-provider :locale="zhCn">
    <router-view />
  </el-config-provider>
</template>

<script setup>
// 中文语言包：分页组件的"条/页"、日期选择器的月份都要它。
// 原来是 app.use(ElementPlus, { locale: zhCn })，改成按需引入后统一由这里提供。
import zhCn from 'element-plus/es/locale/lang/zh-cn'
</script>

<style>
/* 全局样式统一放在 assets/main.css，这里保持空 */
</style>
