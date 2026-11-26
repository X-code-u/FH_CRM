<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message, Modal } from 'ant-design-vue';

import {
  approveReimbursementApi,
  getReimbursementDetailApi,
  getReimbursementPageApi,
  rejectReimbursementApi,
  type Reimbursement,
  type ReimbursementDetail,
} from '#/api/reimbursement';
import { formatAmount } from '#/utils/format';

defineOptions({ name: 'FinanceReimburseAudit' });

const STATUS_MAP: Record<string, { color: string; text: string }> = {
  PENDING: { color: 'orange', text: '待审核' },
  CONFIRMED: { color: 'green', text: '已通过' },
  CANCELLED: { color: 'red', text: '已驳回' },
};

const loading = ref(false);
const rows = ref<Reimbursement[]>([]);
const total = ref(0);
const query = reactive<{
  month?: string;
  pageNum: number;
  pageSize: number;
  status?: string;
}>({ month: undefined, pageNum: 1, pageSize: 10, status: 'PENDING' });

const columns = [
  { title: '单号', dataIndex: 'reimbursementNo', width: 150 },
  { title: '门店', dataIndex: 'storeName', width: 200 },
  { title: '报销月份', dataIndex: 'reimburseMonth', width: 110 },
  { title: '报销项目', dataIndex: 'itemName', width: 120 },
  { title: '报销金额', align: 'right' as const, dataIndex: 'amount', width: 120 },
  { title: '发票', align: 'center' as const, dataIndex: 'voucherCount', width: 80 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '提交时间', dataIndex: 'createdAt', width: 160 },
  { fixed: 'right' as const, key: 'action', title: '操作', width: 120 },
];

async function load() {
  loading.value = true;
  try {
    const data = await getReimbursementPageApi({ ...query });
    rows.value = data.records;
    total.value = data.total;
  } finally {
    loading.value = false;
  }
}

function search() {
  query.pageNum = 1;
  load();
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

function isPdf(url: string) {
  return url.toLowerCase().endsWith('.pdf');
}

// ---------- 详情 / 审核 ----------
const detailOpen = ref(false);
const detailLoading = ref(false);
const detail = ref<null | ReimbursementDetail>(null);

async function openDetail(row: Reimbursement) {
  detailOpen.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getReimbursementDetailApi(row.id);
  } finally {
    detailLoading.value = false;
  }
}

function approve() {
  const record = detail.value?.record;
  if (!record) return;
  Modal.confirm({
    title: '审核通过',
    content: `确认通过报销单 ${record.reimbursementNo}（${record.storeName ?? ''}，¥${formatAmount(record.amount)}）？`,
    okText: '通过',
    cancelText: '取消',
    async onOk() {
      await approveReimbursementApi(record.id);
      message.success('已审核通过');
      detailOpen.value = false;
      await load();
    },
  });
}

const rejectOpen = ref(false);
const rejecting = ref(false);
const rejectReason = ref('');

function openReject() {
  rejectReason.value = '';
  rejectOpen.value = true;
}

async function submitReject() {
  const record = detail.value?.record;
  if (!record) return;
  if (!rejectReason.value.trim()) {
    message.warning('请填写驳回原因');
    return;
  }
  rejecting.value = true;
  try {
    await rejectReimbursementApi(record.id, rejectReason.value.trim());
    message.success('已驳回');
    rejectOpen.value = false;
    detailOpen.value = false;
    await load();
  } finally {
    rejecting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <Page
    title="报销审批"
    description="门店按月度提交的报销单在此审核，可查看发票凭证后通过或驳回"
  >
    <a-card :bordered="false">
      <a-form layout="inline" class="mb-4">
        <a-form-item label="报销月份">
          <a-date-picker
            v-model:value="query.month"
            allow-clear
            picker="month"
            placeholder="全部月份"
            value-format="YYYY-MM"
          />
        </a-form-item>
        <a-form-item label="状态">
          <a-select
            v-model:value="query.status"
            allow-clear
            placeholder="全部状态"
            style="width: 130px"
          >
            <a-select-option value="PENDING">待审核</a-select-option>
            <a-select-option value="CONFIRMED">已通过</a-select-option>
            <a-select-option value="CANCELLED">已驳回</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item>
          <a-button type="primary" @click="search">查询</a-button>
        </a-form-item>
      </a-form>

      <a-table
        :columns="columns"
        :data-source="rows"
        :loading="loading"
        :pagination="{
          current: query.pageNum,
          pageSize: query.pageSize,
          showTotal: (t: number) => `共 ${t} 条`,
          total,
        }"
        :scroll="{ x: 1150 }"
        row-key="id"
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'storeName'">
            {{ record.storeName || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'amount'">
            ¥{{ formatAmount(record.amount) }}
          </template>
          <template v-else-if="column.dataIndex === 'voucherCount'">
            {{ record.voucherCount ?? 0 }} 张
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="STATUS_MAP[record.status]?.color">
              {{ STATUS_MAP[record.status]?.text || record.status }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button type="link" size="small" @click="openDetail(record)">
              {{ record.status === 'PENDING' ? '审核' : '查看' }}
            </a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-drawer title="报销审核" v-model:open="detailOpen" width="560">
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <a-descriptions bordered :column="2" size="small">
            <a-descriptions-item label="单号" :span="2">
              {{ detail.record.reimbursementNo }}
            </a-descriptions-item>
            <a-descriptions-item label="门店">
              {{ detail.record.storeName || '—' }}
            </a-descriptions-item>
            <a-descriptions-item label="报销月份">
              {{ detail.record.reimburseMonth }}
            </a-descriptions-item>
            <a-descriptions-item label="报销项目">
              {{ detail.record.itemName }}
            </a-descriptions-item>
            <a-descriptions-item label="报销金额">
              ¥{{ formatAmount(detail.record.amount) }}
            </a-descriptions-item>
            <a-descriptions-item label="状态">
              <a-tag :color="STATUS_MAP[detail.record.status]?.color">
                {{ STATUS_MAP[detail.record.status]?.text }}
              </a-tag>
            </a-descriptions-item>
            <a-descriptions-item label="提交时间">
              {{ formatTime(detail.record.createdAt) }}
            </a-descriptions-item>
            <a-descriptions-item label="备注" :span="2">
              {{ detail.record.remark || '—' }}
            </a-descriptions-item>
            <a-descriptions-item
              v-if="detail.record.rejectReason"
              label="驳回原因"
              :span="2"
            >
              {{ detail.record.rejectReason }}
            </a-descriptions-item>
          </a-descriptions>

          <div class="mt-5 mb-2 font-medium">发票凭证</div>
          <div class="flex flex-wrap gap-3">
            <template v-for="voucher in detail.vouchers" :key="voucher.id">
              <a-image
                v-if="!isPdf(voucher.fileUrl)"
                :src="voucher.fileUrl"
                :width="110"
              />
              <a
                v-else
                class="text-blue-600"
                :href="voucher.fileUrl"
                rel="noreferrer"
                target="_blank"
              >
                查看发票 PDF
              </a>
            </template>
          </div>
        </template>
      </a-spin>

      <template #footer>
        <div v-if="detail?.record.status === 'PENDING'" class="flex gap-3">
          <a-button @click="openReject">驳回</a-button>
          <a-button type="primary" @click="approve">审核通过</a-button>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="rejectOpen"
      :confirm-loading="rejecting"
      ok-text="确认驳回"
      title="驳回报销"
      @ok="submitReject"
    >
      <a-textarea
        v-model:value="rejectReason"
        :maxlength="255"
        :rows="4"
        placeholder="请填写驳回原因，将展示给门店"
        show-count
      />
    </a-modal>
  </Page>
</template>
