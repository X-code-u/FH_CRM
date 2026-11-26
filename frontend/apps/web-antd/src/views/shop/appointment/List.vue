<script lang="ts" setup>
import type { AppointmentRow } from '#/api/appointment';

import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import {
  changeAppointmentStatusApi,
  getAppointmentDetailApi,
  getAppointmentPageApi,
} from '#/api/appointment';
import { getStaffPageApi, type StaffRow } from '#/api/staff';

defineOptions({ name: 'ShopAppointmentList' });

const loading = ref(false);
const rows = ref<AppointmentRow[]>([]);
const total = ref(0);
const staffOptions = ref<StaffRow[]>([]);
const range = ref<[string, string] | undefined>();
const userStore = useUserStore();
const canWrite = computed(() =>
  userStore.userInfo?.roles?.some((r: string) =>
    ['FRANCHISEE_ADMIN', 'STORE_OP'].includes(r),
  ),
);

const query = reactive({
  pageNum: 1,
  pageSize: 10,
  status: undefined as string | undefined,
  staffId: undefined as number | undefined,
  keyword: '',
});

const statusOptions = [
  { label: '已预约', value: 'BOOKED' },
  { label: '已到店', value: 'ARRIVED' },
  { label: '服务中', value: 'SERVING' },
  { label: '已完成', value: 'COMPLETED' },
  { label: '已取消', value: 'CANCELLED' },
  { label: '爽约', value: 'NO_SHOW' },
];

const columns = [
  { title: '预约单号', dataIndex: 'appointmentNo', width: 170 },
  { title: '门店', dataIndex: 'storeName', width: 200 },
  { title: '顾客', dataIndex: 'customerName', width: 110 },
  { title: '手机号', dataIndex: 'customerPhone', width: 130 },
  { title: '套餐', dataIndex: 'packageName' },
  { title: '美容师', dataIndex: 'staffName', width: 100 },
  { title: '房间', dataIndex: 'roomName', width: 100 },
  { title: '预约时间', dataIndex: 'appointTime', width: 190 },
  { title: '状态', dataIndex: 'status', width: 90 },
  { title: '操作', dataIndex: 'action', width: 110, fixed: 'right' as const },
];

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

function hhmm(t?: string) {
  return t ? t.slice(0, 5) : '—';
}

async function load() {
  loading.value = true;
  try {
    const data = await getAppointmentPageApi({
      ...query,
      keyword: query.keyword || undefined,
      startDate: range.value?.[0],
      endDate: range.value?.[1],
    });
    rows.value = data.records;
    total.value = data.total;
  } finally {
    loading.value = false;
  }
}

async function loadStaff() {
  const data = await getStaffPageApi({ pageNum: 1, pageSize: 200, roleType: 'BEAUTICIAN' });
  staffOptions.value = data.records;
}

function search() {
  query.pageNum = 1;
  load();
}

// ---------- 详情 ----------
const detailOpen = ref(false);
const detail = ref<AppointmentRow | null>(null);
const acting = ref(false);

async function openDetail(row: AppointmentRow) {
  detail.value = row;
  detailOpen.value = true;
  try {
    detail.value = await getAppointmentDetailApi(row.id);
  } catch {
    // 详情拉取失败时保留列表行数据兜底展示
  }
}

async function act(action: 'ARRIVE' | 'COMPLETE' | 'START') {
  if (!detail.value) return;
  acting.value = true;
  try {
    await changeAppointmentStatusApi(detail.value.id, action);
    message.success('操作成功');
    detailOpen.value = false;
    await load();
  } finally {
    acting.value = false;
  }
}

onMounted(async () => {
  await Promise.all([load(), loadStaff()]);
});
</script>

<template>
  <Page title="预约列表" description="按日期、状态、美容师与关键词查询预约单">
    <a-card :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="预约日期">
          <a-range-picker v-model:value="range" value-format="YYYY-MM-DD" style="width: 240px" @change="search" />
        </a-form-item>
        <a-form-item label="状态">
          <a-select
            v-model:value="query.status"
            allow-clear
            placeholder="全部"
            style="width: 130px"
            :options="statusOptions"
            @change="search"
          />
        </a-form-item>
        <a-form-item label="美容师">
          <a-select
            v-model:value="query.staffId"
            allow-clear
            placeholder="全部"
            style="width: 140px"
            :options="staffOptions.map((s) => ({ label: s.staffName, value: s.id }))"
            @change="search"
          />
        </a-form-item>
        <a-form-item label="关键词">
          <a-input
            v-model:value="query.keyword"
            allow-clear
            placeholder="顾客 / 手机号 / 单号"
            style="width: 190px"
            @press-enter="search"
          />
        </a-form-item>
        <a-form-item>
          <a-button type="primary" @click="search">查询</a-button>
        </a-form-item>
      </a-form>

      <a-table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        row-key="id"
        size="middle"
        :pagination="{
          current: query.pageNum,
          pageSize: query.pageSize,
          total,
          showTotal: (t: number) => `共 ${t} 条`,
        }"
        :scroll="{ x: 1400 }"
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'appointTime'">
            {{ record.appointDate }} {{ hhmm(record.startTime) }}-{{ hhmm(record.endTime) }}
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="statusColor(record.status)">{{ statusLabel(record.status) }}</a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'customerPhone'">
            {{ record.customerPhone || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'roomName'">
            {{ record.roomName || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'action'">
            <a-button type="link" size="small" @click="openDetail(record)">查看</a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-drawer v-model:open="detailOpen" title="预约详情" width="560" destroy-on-close>
      <template v-if="detail">
        <a-descriptions :column="2" size="small" bordered>
          <a-descriptions-item label="预约单号" :span="2">{{ detail.appointmentNo }}</a-descriptions-item>
          <a-descriptions-item label="状态">
            <a-tag :color="statusColor(detail.status)">{{ statusLabel(detail.status) }}</a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="门店">{{ detail.storeName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="顾客">{{ detail.customerName }}</a-descriptions-item>
          <a-descriptions-item label="手机号">{{ detail.customerPhone || '—' }}</a-descriptions-item>
          <a-descriptions-item label="套餐">{{ detail.packageName }}</a-descriptions-item>
          <a-descriptions-item label="价格">¥{{ Number(detail.price ?? 0).toFixed(2) }}</a-descriptions-item>
          <a-descriptions-item label="美容师">{{ detail.staffName }}</a-descriptions-item>
          <a-descriptions-item label="房间/床位">{{ detail.roomName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="预约时间" :span="2">
            {{ detail.appointDate }} {{ hhmm(detail.startTime) }}-{{ hhmm(detail.endTime) }}
            （{{ detail.durationMinutes }} 分钟）
          </a-descriptions-item>
          <a-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</a-descriptions-item>
          <a-descriptions-item v-if="detail.cancelReason" label="取消原因" :span="2">
            {{ detail.cancelReason }}
          </a-descriptions-item>
          <a-descriptions-item v-if="detail.writeoffNo" label="核销单号" :span="2">
            {{ detail.writeoffNo }}
          </a-descriptions-item>
        </a-descriptions>
        <div v-if="canWrite" class="mt-4 flex gap-2">
          <a-button v-if="detail.status === 'BOOKED'" type="primary" :loading="acting" @click="act('ARRIVE')">
            顾客到店
          </a-button>
          <a-button v-if="detail.status === 'ARRIVED'" type="primary" :loading="acting" @click="act('START')">
            开始服务
          </a-button>
          <a-button v-if="detail.status === 'SERVING'" type="primary" :loading="acting" @click="act('COMPLETE')">
            完成服务
          </a-button>
        </div>
      </template>
    </a-drawer>
  </Page>
</template>
