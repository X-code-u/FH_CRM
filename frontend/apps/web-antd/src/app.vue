<script lang="ts" setup>
import { computed } from 'vue';

import { useAntdDesignTokens } from '@vben/hooks';
import { preferences, usePreferences } from '@vben/preferences';

import { App, ConfigProvider, theme } from 'ant-design-vue';

import { antdLocale } from '#/locales';

defineOptions({ name: 'App' });

const { isDark } = usePreferences();
const { tokens } = useAntdDesignTokens();

const tokenTheme = computed(() => {
  const algorithm = isDark.value
    ? [theme.darkAlgorithm]
    : [theme.defaultAlgorithm];

  // antd 紧凑模式算法
  if (preferences.app.compact) {
    algorithm.push(theme.compactAlgorithm);
  }

  return {
    algorithm,
    token: tokens,
  };
});
</script>

<template>
  <ConfigProvider :locale="antdLocale" :theme="tokenTheme">
    <App>
      <RouterView />
    </App>
  </ConfigProvider>
</template>

<style>
/* 列表页筛选区与表格之间留出间距，避免连在一起 */
.ant-form-inline {
  margin-bottom: 20px !important;
}

/* 表格单元格上下留白，行与行之间更舒展 */
.ant-table-wrapper .ant-table-tbody > tr > td {
  padding-top: 14px;
  padding-bottom: 14px;
}

/* 弹窗内的紧凑表格保持原密度 */
.ant-modal .ant-table-small .ant-table-tbody > tr > td {
  padding-top: 8px;
  padding-bottom: 8px;
}
</style>
