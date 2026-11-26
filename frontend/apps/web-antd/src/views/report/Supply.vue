<script lang="ts" setup>
import { onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message } from 'ant-design-vue';
import dayjs, { type Dayjs } from 'dayjs';

import {
  downloadReconciliationApi,
  getReconciliationApi,
  type ReconciliationData,
} from '#/api/report';
import { formatAmount } from '#/utils/format';

defineOptions({ name: 'ReportSupply' });

const loading = ref(false);
const exporting = ref(false);
const range = ref<[Dayjs, Dayjs]>([dayjs().startOf('month'), dayjs()]);
const data = ref<null | ReconciliationData>(null);
const activeTab = ref('franchisee');

const franchiseeColumns = [
  { title: '加盟商编码', dataIndex: 'franchiseeCode', width: 140 },
  { title: '加盟商名称', dataIndex: 'franchiseeName' },
  { title: '单据数量', dataIndex: 'orderCount', width: 120, align: 'right' as const },
  { title: '供货金额', dataIndex: 'totalAmount', width: 160, align: 'right' as const },
];

const storeColumns = [
  { title: '门店编码', dataIndex: 'storeCode', width: 140 },
  { title: '门店名称', dataIndex: 'storeName' },
  { title: '所属加盟商', dataIndex: 'franchiseeName' },
  { title: '单据数量', dataIndex: 'orderCount', width: 120, align: 'right' as const },
  { title: '供货金额', dataIndex: 'totalAmount', width: 160, align: 'right' as const },
];

const materialColumns = [
  { title: '物料名称', dataIndex: 'materialName' },
  { title: '规格', dataIndex: 'spec', width: 140 },
  { title: '单位', dataIndex: 'unit', width: 100 },
  { title: '供货数量', dataIndex: 'totalQty', width: 140, align: 'right' as const },
  { title: '供货金额', dataIndex: 'totalAmount', width: 160, align: 'right' as const },
];

function params() {
  return {
    startDate: range.value?.[0]?.format('YYYY-MM-DD'),
    endDate: range.value?.[1]?.format('YYYY-MM-DD'),
  };
}

async function load() {
  loading.value = true;
  try {
    data.value = await getReconciliationApi(params());
  } finally {
    loading.value = false;
  }
}

function search() {
  if (!range.value) {
    message.warning('请选择统计区间');
    return;
  }
  load();
}

async function exportExcel() {
  if (!range.value) {
    message.warning('请选择统计区间');
    return;
  }
  exporting.value = true;
  try {
    await downloadReconciliationApi(params());
    message.success('导出成功');
  } finally {
    exporting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <Page
    title="供货对账"
    description="仅统计已确认销货单，加盟商 / 门店 / 物料三个口径基于同一批单据，可互相校验"
  >
    <a-card :bordered="false">
      <a-form layout="inline" class="mb-4">
        <a-form-item label="统计区间">
          <a-range-picker v-model:value="range" allow-clear />
        </a-form-item>
        <a-form-item>
          <a-button type="primary" :loading="loading" @click="search">查询</a-button>
        </a-form-item>
        <a-form-item>
          <a-button :loading="exporting" @click="exportExcel">导出 Excel</a-button>
        </a-form-item>
      </a-form>

      <a-row :gutter="16" class="mb-4">
        <a-col :xs="12" :md="6">
          <a-card size="small">
            <a-statistic title="单据数量" :value="data?.orderCount ?? 0" />
          </a-card>
        </a-col>
        <a-col :xs="12" :md="6">
          <a-card size="small">
            <a-statistic title="门店数量" :value="data?.storeCount ?? 0" />
          </a-card>
        </a-col>
        <a-col :xs="12" :md="6">
          <a-card size="small">
            <a-statistic title="加盟商数量" :value="data?.franchiseeCount ?? 0" />
          </a-card>
        </a-col>
        <a-col :xs="12" :md="6">
          <a-card size="small">
            <a-statistic
              title="供货总金额"
              :value="formatAmount(data?.totalAmount)"
              prefix="¥"
            />
          </a-card>
        </a-col>
      </a-row>

      <a-tabs v-model:active-key="activeTab">
        <a-tab-pane key="franchisee" tab="按加盟商">
          <a-table
            :columns="franchiseeColumns"
            :data-source="data?.franchisees ?? []"
            :loading="loading"
            row-key="franchiseeId"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'totalAmount'">
                {{ formatAmount(record.totalAmount) }}
              </template>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="store" tab="按门店">
          <a-table
            :columns="storeColumns"
            :data-source="data?.stores ?? []"
            :loading="loading"
            row-key="storeId"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'totalAmount'">
                {{ formatAmount(record.totalAmount) }}
              </template>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="material" tab="按物料">
          <a-table
            :columns="materialColumns"
            :data-source="data?.materials ?? []"
            :loading="loading"
            row-key="materialId"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'totalAmount'">
                {{ formatAmount(record.totalAmount) }}
              </template>
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </Page>
</template>
