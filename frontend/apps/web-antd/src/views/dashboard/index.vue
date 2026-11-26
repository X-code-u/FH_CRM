<script lang="ts" setup>
import type { ECOption } from '@vben/plugins/echarts';
import type { Dayjs } from 'dayjs';

import { computed, onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { useUserStore } from '@vben/stores';

import dayjs from 'dayjs';

import {
  getSupplyDashboardApi,
  getWriteoffDashboardApi,
  type DashboardParams,
  type DashboardRange,
  type SupplyDashboard,
  type SupplyWarningMaterial,
  type WriteoffDashboard,
} from '#/api/report';
import { formatAmount } from '#/utils/format';

import PanelChart from './components/PanelChart.vue';
import StatCard from './components/StatCard.vue';
import StorePanel from './components/StorePanel.vue';

defineOptions({ name: 'DashboardIndex' });

const activeTab = ref('supply');
/** 门店面板：全屏工作台 */
const panelOpen = ref(false);

const userStore = useUserStore();
/** 仅门店侧账号展示可操作的门店面板 */
const canOperatePanel = computed(() =>
  userStore.userInfo?.roles?.some((r: string) =>
    ['FRANCHISEE_ADMIN', 'STORE_OP'].includes(r),
  ),
);

/* ---------------- 图表通用配置 ---------------- */
/** 横向渐变，用于条形图 */
function lineGradient(from: string, to: string) {
  return {
    type: 'linear' as const,
    x: 0,
    x2: 1,
    y: 0,
    y2: 0,
    colorStops: [
      { offset: 0, color: from },
      { offset: 1, color: to },
    ],
  };
}

/** 纵向渐变，用于柱状图 */
function columnGradient(from: string, to: string) {
  return {
    type: 'linear' as const,
    x: 0,
    x2: 0,
    y: 0,
    y2: 1,
    colorStops: [
      { offset: 0, color: from },
      { offset: 1, color: to },
    ],
  };
}

const axisLabelStyle = { color: '#6b7280', fontSize: 12 };
const splitLineStyle = {
  lineStyle: { type: 'dashed' as const, color: '#eef2f0' },
};

/* ---------------- 供货大盘（需求文档 4.9） ---------------- */
const supplyLoading = ref(false);
const supplyRange = ref<[Dayjs, Dayjs]>([dayjs().startOf('month'), dayjs()]);
const supplyData = ref<null | SupplyDashboard>(null);

const isHq = computed(() => supplyData.value?.viewType === 'HQ');
const isStoreView = computed(() => supplyData.value?.viewType === 'STORE');

const supplyDescription = computed(() => {
  if (isHq.value) {
    return '总部视图：加盟商与门店规模、本期供货、物料排行与库存预警';
  }
  return isStoreView.value
    ? '门店视图：本店进货、待确认待办与库存预警'
    : '加盟商视图：名下门店、本期进货、待确认待办与库存预警';
});

/** 总部：物料供货金额排行（横向条形图） */
const supplyRankOption = computed<ECOption>(() => {
  const rows = (supplyData.value?.materialRank ?? []).slice(0, 10);
  return {
    grid: { left: 8, right: 82, top: 8, bottom: 8, containLabel: true },
    tooltip: {
      trigger: 'axis',
      axisPointer: { type: 'shadow' },
      valueFormatter: (value) => `¥${Number(value ?? 0).toFixed(2)}`,
    },
    xAxis: {
      type: 'value',
      axisLabel: { ...axisLabelStyle, formatter: (v: number) => `¥${v}` },
      splitLine: splitLineStyle,
    },
    yAxis: {
      type: 'category',
      inverse: true,
      data: rows.map((r) => r.materialName ?? '-'),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { ...axisLabelStyle, width: 108, overflow: 'truncate' },
    },
    series: [
      {
        barWidth: 14,
        data: rows.map((r) => Number(r.totalAmount ?? 0)),
        itemStyle: {
          borderRadius: [0, 7, 7, 0],
          color: lineGradient('#34d399', '#0d9488'),
        },
        label: {
          show: true,
          position: 'right',
          color: '#0f766e',
          fontSize: 12,
          formatter: ({ value }) => `¥${Number(value ?? 0).toFixed(0)}`,
        },
        showBackground: true,
        backgroundStyle: { color: '#f6f8f7', borderRadius: 7 },
        type: 'bar',
      },
    ],
  };
});

/** 总部：组织规模构成（环形图） */
const supplyOrgOption = computed<ECOption>(() => {
  const d = supplyData.value;
  const data = [
    { name: '加盟商 · 正常', value: Number(d?.franchiseeNormal ?? 0) },
    { name: '加盟商 · 冻结', value: Number(d?.franchiseeFrozen ?? 0) },
    { name: '加盟门店', value: Number(d?.storeJoin ?? 0) },
    { name: '直营门店', value: Number(d?.storeDirect ?? 0) },
  ];
  const total = data.reduce((sum, item) => sum + item.value, 0);
  return {
    color: ['#10b981', '#f59e0b', '#0ea5e9', '#8b5cf6'],
    tooltip: { trigger: 'item', valueFormatter: (v) => `${Number(v ?? 0)} 个` },
    legend: {
      bottom: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#6b7280', fontSize: 12 },
    },
    title: {
      text: String(total),
      subtext: '组织单位总数',
      left: 'center',
      top: '34%',
      textStyle: { fontSize: 26, fontWeight: 600, color: '#1f2937' },
      subtextStyle: { fontSize: 12, color: '#9ca3af' },
    },
    series: [
      {
        type: 'pie',
        radius: ['52%', '72%'],
        center: ['50%', '43%'],
        itemStyle: { borderColor: '#fff', borderWidth: 3, borderRadius: 6 },
        label: { show: false },
        emphasis: { scale: true, scaleSize: 6, label: { show: false } },
        data,
      },
    ],
  };
});

/** 加盟商 / 门店：库存预警对比（当前库存 vs 预警下限） */
const warningChartOption = computed<ECOption>(() => {
  const rows = (supplyData.value?.warningMaterials ?? []).slice(0, 8);
  return {
    grid: { left: 8, right: 16, top: 8, bottom: 36, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: {
      bottom: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#6b7280', fontSize: 12 },
    },
    xAxis: { type: 'value', axisLabel: axisLabelStyle, splitLine: splitLineStyle },
    yAxis: {
      type: 'category',
      inverse: true,
      data: rows.map((r) => r.materialName ?? '-'),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { ...axisLabelStyle, width: 108, overflow: 'truncate' },
    },
    series: [
      {
        name: '当前库存',
        barWidth: 10,
        data: rows.map((r) => Number(r.currentQty ?? 0)),
        itemStyle: {
          borderRadius: [0, 5, 5, 0],
          color: lineGradient('#fb923c', '#ef4444'),
        },
        type: 'bar',
      },
      {
        name: '预警下限',
        barWidth: 10,
        data: rows.map((r) => Number(r.warnMinQty ?? 0)),
        itemStyle: { borderRadius: [0, 5, 5, 0], color: '#e2e8f0' },
        type: 'bar',
      },
    ],
  };
});

const warningStoreColumns = [
  { title: '门店编码', dataIndex: 'storeCode', width: 130 },
  { title: '门店名称', dataIndex: 'storeName' },
  { title: '预警物料数', dataIndex: 'warningCount', width: 120, align: 'right' as const },
  { title: '预警物料', dataIndex: 'materialNames' },
];

const warningMaterialColumns = computed(() => {
  const base = [
    { title: '物料名称', dataIndex: 'materialName' },
    { title: '规格', dataIndex: 'spec', width: 130 },
    { title: '单位', dataIndex: 'unit', width: 90 },
    { title: '当前库存', dataIndex: 'currentQty', width: 110, align: 'right' as const },
    { title: '预警下限', dataIndex: 'warnMinQty', width: 110, align: 'right' as const },
  ];
  if (isStoreView.value) {
    return base;
  }
  return [
    { title: '门店编码', dataIndex: 'storeCode', width: 130 },
    { title: '门店名称', dataIndex: 'storeName' },
    ...base,
  ];
});

function warningRowKey(record: SupplyWarningMaterial) {
  return `${record.storeCode ?? ''}-${record.materialName ?? ''}`;
}

async function loadSupply() {
  if (!supplyRange.value) {
    return;
  }
  supplyLoading.value = true;
  try {
    supplyData.value = await getSupplyDashboardApi({
      startDate: supplyRange.value[0]?.format('YYYY-MM-DD'),
      endDate: supplyRange.value[1]?.format('YYYY-MM-DD'),
    });
  } finally {
    supplyLoading.value = false;
  }
}

/* ---------------- 核销大盘 ---------------- */
const loading = ref(false);
const range = ref<DashboardRange>('today');
const customRange = ref<[Dayjs, Dayjs] | null>(null);
const data = ref<null | WriteoffDashboard>(null);

const rangeOptions = [
  { label: '今日', value: 'today' },
  { label: '本周', value: 'week' },
  { label: '本月', value: 'month' },
  { label: '本年', value: 'year' },
];

const maxProductQty = computed(() =>
  Math.max(1, ...(data.value?.products ?? []).map((p) => Number(p.qty))),
);

/** 套餐核销：次数柱状 + 业绩折线 */
const packageOption = computed<ECOption>(() => {
  const rows = (data.value?.packages ?? []).slice(0, 8);
  return {
    grid: { left: 8, right: 8, top: 40, bottom: rows.length > 4 ? 58 : 40, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    legend: {
      top: 0,
      right: 0,
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#6b7280', fontSize: 12 },
    },
    xAxis: {
      type: 'category',
      data: rows.map((r) => r.packageName),
      axisTick: { show: false },
      axisLine: { lineStyle: { color: '#e5e7eb' } },
      axisLabel: {
        ...axisLabelStyle,
        interval: 0,
        rotate: rows.length > 4 ? 22 : 0,
        width: 96,
        overflow: 'truncate',
      },
    },
    yAxis: [
      {
        type: 'value',
        axisLabel: axisLabelStyle,
        splitLine: splitLineStyle,
      },
      {
        type: 'value',
        axisLabel: {
          ...axisLabelStyle,
          formatter: (v: number) => (v >= 10_000 ? `${v / 10_000}万` : `${v}`),
        },
        splitLine: { show: false },
      },
    ],
    series: [
      {
        name: '核销次数',
        type: 'bar',
        barWidth: rows.length > 5 ? 16 : 26,
        data: rows.map((r) => Number(r.writeoffCount ?? 0)),
        itemStyle: {
          borderRadius: [7, 7, 0, 0],
          color: columnGradient('#34d399', '#0d9488'),
        },
      },
      {
        name: '核销业绩(元)',
        type: 'line',
        yAxisIndex: 1,
        smooth: true,
        symbol: 'circle',
        symbolSize: 7,
        data: rows.map((r) => Number(r.revenue ?? 0)),
        itemStyle: { color: '#f59e0b' },
        lineStyle: { width: 3, color: '#f59e0b' },
        areaStyle: { color: 'rgba(245, 158, 11, 0.12)' },
      },
    ],
  };
});

/** 套餐业绩占比（玫瑰/环形图） */
const revenuePieOption = computed<ECOption>(() => {
  const rows = (data.value?.packages ?? []).slice(0, 6);
  return {
    color: ['#10b981', '#14b8a6', '#38bdf8', '#818cf8', '#f59e0b', '#fb7185'],
    tooltip: {
      trigger: 'item',
      valueFormatter: (v) => `¥${Number(v ?? 0).toFixed(2)}`,
    },
    legend: {
      bottom: 0,
      type: 'scroll',
      icon: 'circle',
      itemWidth: 8,
      itemHeight: 8,
      textStyle: { color: '#6b7280', fontSize: 12 },
    },
    series: [
      {
        type: 'pie',
        radius: ['46%', '68%'],
        center: ['50%', '44%'],
        itemStyle: { borderColor: '#fff', borderWidth: 3, borderRadius: 6 },
        label: { color: '#6b7280', fontSize: 11, formatter: '{d}%' },
        labelLine: { length: 8, length2: 6 },
        data: rows.map((r) => ({
          name: r.packageName,
          value: Number(r.revenue ?? 0),
        })),
      },
    ],
  };
});

/** 美容师核销单数排行（横向条形图） */
const beauticianOption = computed<ECOption>(() => {
  const rows = (data.value?.beauticians ?? []).slice(0, 8);
  return {
    grid: { left: 8, right: 74, top: 8, bottom: 8, containLabel: true },
    tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
    xAxis: { type: 'value', axisLabel: axisLabelStyle, splitLine: splitLineStyle },
    yAxis: {
      type: 'category',
      inverse: true,
      data: rows.map((r) => r.beautician),
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { ...axisLabelStyle, width: 90, overflow: 'truncate' },
    },
    series: [
      {
        barWidth: 14,
        data: rows.map((r) => Number(r.writeoffCount ?? 0)),
        itemStyle: {
          borderRadius: [0, 7, 7, 0],
          color: lineGradient('#2dd4bf', '#0f766e'),
        },
        label: {
          show: true,
          position: 'right',
          color: '#0f766e',
          fontSize: 12,
          formatter: ({ value }) => `${Number(value ?? 0)} 单`,
        },
        showBackground: true,
        backgroundStyle: { color: '#f6f8f7', borderRadius: 7 },
        type: 'bar',
      },
    ],
  };
});

function money(value?: number | string) {
  return `¥${Number(value ?? 0).toFixed(2)}`;
}

function qty(value?: number | string) {
  return Number(value ?? 0);
}

async function load() {
  const params: DashboardParams = { range: range.value };
  if (range.value === 'custom') {
    if (!customRange.value) {
      return;
    }
    params.startDate = customRange.value[0].format('YYYY-MM-DD');
    params.endDate = customRange.value[1].format('YYYY-MM-DD');
  }
  loading.value = true;
  try {
    data.value = await getWriteoffDashboardApi(params);
  } finally {
    loading.value = false;
  }
}

function onPresetChange() {
  customRange.value = null;
  load();
}

function onCustomChange(value: [Dayjs, Dayjs] | null) {
  if (!value?.[0] || !value?.[1]) {
    return;
  }
  range.value = 'custom';
  load();
}

onMounted(() => {
  loadSupply();
  load();
});
</script>

<template>
  <Page title="数据大盘" description="供货大盘（总部 / 加盟商双视图）与门店核销业绩">
    <a-card
      v-if="canOperatePanel"
      :bordered="false"
      class="store-entry mb-3"
      @click="panelOpen = true"
    >
      <div class="flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3">
          <div class="entry-icon">
            <IconifyIcon icon="lucide:layout-grid" class="size-6" />
          </div>
          <div>
            <div class="text-base font-semibold text-gray-800">门店面板</div>
            <div class="text-xs text-gray-500">
              面板内直接完成预约、套餐核销、开卡收银等日常操作
            </div>
          </div>
        </div>
        <a-button type="primary" @click.stop="panelOpen = true">
          打开门店面板
        </a-button>
      </div>
    </a-card>

    <a-tabs v-model:active-key="activeTab">
      <a-tab-pane key="supply" tab="供货大盘">
        <div class="mb-4 flex flex-wrap items-center justify-between gap-3">
          <span class="text-sm text-gray-500">{{ supplyDescription }}</span>
          <a-space>
            <span class="text-sm text-gray-500">统计区间</span>
            <a-range-picker
              v-model:value="supplyRange"
              :allow-clear="false"
              :placeholder="['开始日期', '结束日期']"
              @change="loadSupply"
            />
          </a-space>
        </div>

        <a-spin :spinning="supplyLoading">
          <!-- 总部视图 -->
          <template v-if="isHq">
            <a-row :gutter="[16, 16]" class="mb-4">
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:building-2"
                  label="加盟商 · 正常"
                  tone="emerald"
                  :value="qty(supplyData?.franchiseeNormal)"
                />
              </a-col>
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:snowflake"
                  label="加盟商 · 冻结"
                  tone="sky"
                  :value="qty(supplyData?.franchiseeFrozen)"
                />
              </a-col>
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:store"
                  label="加盟门店"
                  tone="indigo"
                  :value="qty(supplyData?.storeJoin)"
                />
              </a-col>
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:landmark"
                  label="直营门店"
                  tone="violet"
                  :value="qty(supplyData?.storeDirect)"
                />
              </a-col>
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:file-text"
                  label="本期供货单数"
                  tone="amber"
                  :value="qty(supplyData?.orderCount)"
                />
              </a-col>
              <a-col :xs="12" :md="8" :xl="4">
                <StatCard
                  icon="lucide:wallet"
                  label="本期供货金额"
                  tone="rose"
                  :value="`¥${formatAmount(supplyData?.totalAmount)}`"
                />
              </a-col>
            </a-row>

            <a-row :gutter="[16, 16]" class="mb-4">
              <a-col :xs="24" :lg="14">
                <a-card :bordered="false" class="chart-card" title="物料供货排行（金额）">
                  <a-empty
                    v-if="!supplyData?.materialRank?.length"
                    description="暂无供货数据"
                  />
                  <PanelChart
                    v-else
                    height="320px"
                    :option="supplyRankOption"
                  />
                </a-card>
              </a-col>
              <a-col :xs="24" :lg="10">
                <a-card :bordered="false" class="chart-card" title="组织规模构成">
                  <PanelChart height="320px" :option="supplyOrgOption" />
                </a-card>
              </a-col>
            </a-row>

            <a-card :bordered="false" title="库存预警门店">
              <a-table
                :columns="warningStoreColumns"
                :data-source="supplyData?.warningStores ?? []"
                :loading="supplyLoading"
                :pagination="false"
                row-key="storeId"
                size="small"
              >
                <template #bodyCell="{ column, record }">
                  <template v-if="column.dataIndex === 'materialNames'">
                    <span class="text-xs text-gray-500">
                      {{ record.materialNames || '-' }}
                    </span>
                  </template>
                </template>
              </a-table>
            </a-card>
          </template>

          <!-- 加盟商 / 门店视图 -->
          <template v-else>
            <a-row :gutter="[16, 16]" class="mb-4">
              <a-col :xs="12" :md="6">
                <StatCard
                  icon="lucide:store"
                  :label="isStoreView ? '本店 · 启用' : '名下门店 · 启用'"
                  tone="emerald"
                  :value="qty(supplyData?.storeActive)"
                />
              </a-col>
              <a-col :xs="12" :md="6">
                <StatCard
                  icon="lucide:power-off"
                  :label="isStoreView ? '本店 · 停用' : '名下门店 · 停用'"
                  tone="sky"
                  :value="qty(supplyData?.storeInactive)"
                />
              </a-col>
              <a-col :xs="12" :md="6">
                <StatCard
                  icon="lucide:wallet"
                  label="本期供货金额"
                  tone="violet"
                  :value="`¥${formatAmount(supplyData?.totalAmount)}`"
                />
              </a-col>
              <a-col :xs="12" :md="6">
                <StatCard
                  icon="lucide:clock"
                  label="待确认单据数"
                  tone="amber"
                  :value="qty(supplyData?.pendingOrderCount)"
                />
              </a-col>
            </a-row>

            <a-card :bordered="false" class="chart-card mb-4" title="库存预警概览">
              <a-empty
                v-if="!supplyData?.warningMaterials?.length"
                description="暂无预警物料"
              />
              <PanelChart v-else height="300px" :option="warningChartOption" />
            </a-card>

            <a-card :bordered="false" title="库存预警物料">
              <a-table
                :columns="warningMaterialColumns"
                :data-source="supplyData?.warningMaterials ?? []"
                :loading="supplyLoading"
                :pagination="false"
                :row-key="warningRowKey"
                size="small"
              >
                <template #bodyCell="{ column, record }">
                  <template v-if="column.dataIndex === 'currentQty'">
                    {{ qty(record.currentQty) }}
                  </template>
                  <template v-else-if="column.dataIndex === 'warnMinQty'">
                    {{ qty(record.warnMinQty) }}
                  </template>
                </template>
              </a-table>
            </a-card>
          </template>
        </a-spin>
      </a-tab-pane>

      <a-tab-pane key="writeoff" tab="核销大盘">
        <div class="mb-4 flex flex-wrap items-center justify-end gap-3">
          <a-radio-group v-model:value="range" button-style="solid" @change="onPresetChange">
            <a-radio-button v-for="o in rangeOptions" :key="o.value" :value="o.value">
              {{ o.label }}
            </a-radio-button>
          </a-radio-group>
          <a-range-picker
            v-model:value="customRange"
            :allow-clear="false"
            :placeholder="['开始日期', '结束日期']"
            @change="onCustomChange"
          />
        </div>

        <a-spin :spinning="loading">
          <!-- 汇总指标 -->
          <a-row :gutter="[16, 16]" class="mb-4">
            <a-col :xs="24" :md="8">
              <StatCard
                icon="lucide:clipboard-check"
                label="套餐核销单数"
                tip="统计区间内已完成核销的套餐次数"
                tone="emerald"
                :value="qty(data?.totalWriteoffs)"
              />
            </a-col>
            <a-col :xs="24" :md="8">
              <StatCard
                icon="lucide:trending-up"
                label="核销业绩"
                tip="按核销时套餐价格累计"
                tone="amber"
                :value="money(data?.totalRevenue)"
              />
            </a-col>
            <a-col :xs="24" :md="8">
              <StatCard
                icon="lucide:package"
                label="产品扣减总量"
                tip="核销自动扣减的入库商品数量合计"
                tone="indigo"
                :value="qty(data?.totalQty)"
              />
            </a-col>
          </a-row>

          <a-row :gutter="[16, 16]" class="mb-4">
            <!-- 套餐核销 -->
            <a-col :xs="24" :lg="14">
              <a-card :bordered="false" class="chart-card" title="套餐核销排行">
                <a-empty v-if="!data?.packages?.length" description="暂无核销数据" />
                <PanelChart v-else height="320px" :option="packageOption" />
              </a-card>
            </a-col>

            <!-- 业绩占比 -->
            <a-col :xs="24" :lg="10">
              <a-card :bordered="false" class="chart-card" title="套餐业绩占比">
                <a-empty v-if="!data?.packages?.length" description="暂无核销数据" />
                <PanelChart v-else height="320px" :option="revenuePieOption" />
              </a-card>
            </a-col>
          </a-row>

          <a-row :gutter="[16, 16]">
            <!-- 产品核销（带商品图） -->
            <a-col :xs="24" :lg="12">
              <a-card :bordered="false" title="产品核销排行">
                <a-empty v-if="!data?.products?.length" description="暂无核销数据" />
                <div
                  v-for="(p, index) in data?.products ?? []"
                  :key="p.materialId"
                  class="product-row"
                >
                  <span class="rank-no" :class="`rank-${index + 1}`">{{ index + 1 }}</span>
                  <img
                    class="product-img"
                    :src="p.imageUrl"
                    :alt="p.materialName"
                    loading="lazy"
                  />
                  <div class="min-w-0 flex-1">
                    <div class="truncate font-medium">{{ p.materialName }}</div>
                    <div class="bar mt-1">
                      <div
                        class="bar-inner warning"
                        :style="{ width: `${(Number(p.qty) / maxProductQty) * 100}%` }"
                      ></div>
                    </div>
                  </div>
                  <div class="w-24 text-right">
                    <span class="text-base font-semibold">{{ qty(p.qty) }}</span>
                    <span class="ml-1 text-xs text-gray-400">{{ p.unit ?? '' }}</span>
                  </div>
                </div>
              </a-card>
            </a-col>

            <!-- 美容师排行 -->
            <a-col :xs="24" :lg="12">
              <a-card :bordered="false" class="chart-card" title="美容师核销排行">
                <a-empty v-if="!data?.beauticians?.length" description="暂无核销数据" />
                <PanelChart
                  v-else
                  :height="`${Math.max(260, (data?.beauticians?.length ?? 0) * 42 + 40)}px`"
                  :option="beauticianOption"
                />
              </a-card>
            </a-col>
          </a-row>
        </a-spin>
      </a-tab-pane>
    </a-tabs>

    <StorePanel v-model:open="panelOpen" />
  </Page>
</template>

<style scoped>
.store-entry {
  cursor: pointer;
  border: 1px solid #e8eeea;
  border-radius: 12px;
  background: linear-gradient(120deg, rgb(236 253 245 / 90%) 0%, #fff 55%);
  transition:
    border-color 0.2s ease,
    box-shadow 0.2s ease;
}

.store-entry:hover {
  border-color: #a7f3d0;
  box-shadow: 0 8px 22px rgb(16 185 129 / 12%);
}

.entry-icon {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 44px;
  height: 44px;
  color: #fff;
  background: linear-gradient(135deg, #10b981, #0d9488);
  border-radius: 12px;
  box-shadow: 0 6px 16px rgb(16 185 129 / 28%);
}

.chart-card {
  border-radius: 14px;
}

.chart-card :deep(.ant-card-head) {
  min-height: 48px;
  border-bottom: 1px dashed #f0f2f0;
}

.product-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 0;
  border-bottom: 1px dashed #f0f0f0;
}

.product-row:last-child {
  border-bottom: none;
}

.product-img {
  width: 44px;
  height: 44px;
  object-fit: cover;
  background: #f5f5f5;
  border-radius: 8px;
}

.rank-no {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 22px;
  height: 22px;
  font-size: 12px;
  font-weight: 600;
  color: #6b7280;
  background: #f3f4f6;
  border-radius: 50%;
}

.rank-1 {
  color: #fff;
  background: #f59e0b;
}

.rank-2 {
  color: #fff;
  background: #94a3b8;
}

.rank-3 {
  color: #fff;
  background: #d97706;
}

.bar {
  height: 6px;
  margin-top: 6px;
  overflow: hidden;
  background: #f3f4f6;
  border-radius: 999px;
}

.bar-inner {
  height: 100%;
  background: #10b981;
  border-radius: 999px;
  transition: width 0.4s ease;
}

.bar-inner.warning {
  background: #f59e0b;
}

.bar-inner.success {
  background: #14b8a6;
}
</style>
