<script lang="ts" setup>
import type { ECOption } from '@vben/plugins/echarts';

import type { EchartsUIType } from '@vben/plugins/echarts';

import { onMounted, ref, watch } from 'vue';

import { EchartsUI, useEcharts } from '@vben/plugins/echarts';

const props = withDefaults(
  defineProps<{
    height?: string;
    option: ECOption;
  }>(),
  { height: '300px' },
);

const chartRef = ref<EchartsUIType>();
const { renderEcharts, updateData } = useEcharts(chartRef);
const ready = ref(false);

onMounted(async () => {
  await renderEcharts(props.option);
  ready.value = true;
});

watch(
  () => props.option,
  async (option) => {
    if (!ready.value) {
      return;
    }
    await updateData(option, true);
  },
  { deep: true },
);
</script>

<template>
  <EchartsUI ref="chartRef" :height="height" />
</template>
