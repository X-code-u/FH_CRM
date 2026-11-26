<script lang="ts" setup>
import type { AppointmentRow, OverviewData } from '#/api/appointment';

import { onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import {
  getAppointmentOverviewApi,
  getAppointmentPageApi,
} from '#/api/appointment';
import { getStorePageApi, type StoreItem } from '#/api/org';

defineOptions({ name: 'ShopAppointmentOverview' });

const date = ref(today());
const storeId = ref<number>();
const userStore = useUserStore();
const stores = ref<StoreItem[]>([]);
const overview = ref<OverviewData | null>(null);
const rows = ref<AppointmentRow[]>([]);
const loading = ref(false);

function today() {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

async function loadStores() {
  if (userStore.userInfo?.roles?.includes('STORE_OP')) {
    return;
  }
  const data = await getStorePageApi({ pageNum: 1, pageSize: 200 });
  stores.value = data.records;
}

async function load() {
  loading.value = true;
  try {
    const [stat, page] = await Promise.all([
      getAppointmentOverviewApi({ date: date.value, storeId: storeId.value }),
      getAppointmentPageApi({
        pageNum: 1,
        pageSize: 100,
        startDate: date.value,
        endDate: date.value,
      }),
    ]);
    overview.value = stat;
    rows.value = page.records;
  } finally {
    loading.value = false;
  }
}

function hhmm(t?: string) {
  return t ? t.slice(0, 5) : '—';
}

function statusLabel(status: string) {
  return (
    {
      ARRIVED: '已到店',
      BOOKED: '已预约',
      CANCELLED: '已取消',
      COMPLETED: '已完成',
      NO_SHOW: '爽约',
      SERVING: '服务中',
    } as Record<string, string>
  )[status] ?? status;
}

function statusColor(status: string) {
  return (
    {
      ARRIVED: 'cyan',
      BOOKED: 'blue',
      CANCELLED: 'default',
      COMPLETED: 'green',
      NO_SHOW: 'red',
      SERVING: 'orange',
    } as Record<string, string>
  )[status] ?? 'default';
}

const columns = [
  { title: '预约单号', dataIndex: 'appointmentNo', width: 170 },
  { title: '门店', dataIndex: 'storeName' },
  { title: '顾客', dataIndex: 'customerName', width: 110 },
  { title: '套餐', dataIndex: 'packageName' },
  { title: '美容师', dataIndex: 'staffName', width: 100 },
  { title: '时间', dataIndex: 'time', width: 140 },
  { title: '状态', dataIndex: 'status', width: 90 },
];

onMounted(async () => {
  await loadStores();
  await load();
});
</script>

<template>
  <Page title="预约总览" description="预约数、到店率与爽约率，按权限展示全部门店或本店数据">
    <a-card :bordered="false">
      <div class="flex flex-wrap items-center gap-3">
        <a-date-picker v-model:value="date" value-format="YYYY-MM-DD" :allow-clear="false" @change="load" />
        <a-select
          v-model:value="storeId"
          allow-clear
          placeholder="全部门店"
          style="width: 230px"
          :options="stores.map((s) => ({ label: s.name, value: s.id }))"
          @change="load"
        />
        <a-button :loading="loading" @click="load">刷新</a-button>
      </div>
    </a-card>

    <a-row :gutter="16" class="mt-3">
      <a-col :xs="12" :lg="6">
        <a-card :bordered="false" :loading="loading">
          <a-statistic title="预约总数" :value="overview?.total ?? 0" />
        </a-card>
      </a-col>
      <a-col :xs="12" :lg="6">
        <a-card :bordered="false" :loading="loading">
          <a-statistic title="到店数（含服务中/已完成）" :value="overview?.arrived ?? 0" />
        </a-card>
      </a-col>
      <a-col :xs="12" :lg="6">
        <a-card :bordered="false" :loading="loading">
          <a-statistic
            title="到店率"
            :value="Number(overview?.arrivedRate ?? 0)"
            suffix="%"
            :value-style="{ color: '#13c2c2' }"
          />
        </a-card>
      </a-col>
      <a-col :xs="12" :lg="6">
        <a-card :bordered="false" :loading="loading">
          <a-statistic
            title="爽约率"
            :value="Number(overview?.noShowRate ?? 0)"
            suffix="%"
            :value-style="{ color: '#f5222d' }"
          />
        </a-card>
      </a-col>
    </a-row>

    <a-card :bordered="false" class="mt-3" title="当日预约">
      <a-table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="false"
        row-key="id"
        size="middle"
        :scroll="{ x: 1100 }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'time'">
            {{ hhmm(record.startTime) }}-{{ hhmm(record.endTime) }}
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="statusColor(record.status)">{{ statusLabel(record.status) }}</a-tag>
          </template>
        </template>
      </a-table>
    </a-card>
  </Page>
</template>
