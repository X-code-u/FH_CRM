<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message, Modal } from 'ant-design-vue';

import {
  approveCardRefundApi,
  getCardRefundPageApi,
  rejectCardRefundApi,
  type CardRefundRow,
} from '#/api/member';
import { formatAmount } from '#/utils/format';

defineOptions({ name: 'MemberRefundAudit' });

const STATUS_MAP: Record<string, { color: string; text: string }> = {
  PENDING: { color: 'orange', text: '待审批' },
  CONFIRMED: { color: 'green', text: '已通过' },
  REJECTED: { color: 'red', text: '已驳回' },
};

const loading = ref(false);
const rows = ref<CardRefundRow[]>([]);
const total = ref(0);
const query = reactive<{
  cardNo: string;
  pageNum: number;
  pageSize: number;
  phone: string;
  status?: string;
}>({ cardNo: '', pageNum: 1, pageSize: 10, phone: '', status: 'PENDING' });

const columns = [
  { title: '退卡单号', dataIndex: 'refundNo', width: 140 },
  { title: '门店', dataIndex: 'storeName', width: 160 },
  { title: '卡号', dataIndex: 'cardNo', width: 140 },
  { title: '会员', dataIndex: 'memberName', width: 100 },
  { title: '手机号', dataIndex: 'memberPhone', width: 125 },
  { title: '卡项', dataIndex: 'productName' },
  { title: '退款金额', dataIndex: 'refundAmount', width: 110 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '提交时间', dataIndex: 'createdAt', width: 150 },
  { fixed: 'right' as const, key: 'action', title: '操作', width: 100 },
];

async function load() {
  loading.value = true;
  try {
    const data = await getCardRefundPageApi({
      ...query,
      cardNo: query.cardNo || undefined,
      phone: query.phone || undefined,
      status: query.status || undefined,
    });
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

// ---------- 详情 / 审批 ----------
const detailOpen = ref(false);
const detail = ref<CardRefundRow | null>(null);

function openDetail(row: CardRefundRow) {
  detail.value = row;
  detailOpen.value = true;
}

function approve() {
  const record = detail.value;
  if (!record) return;
  Modal.confirm({
    title: '审批通过',
    content: `确认通过退卡单 ${record.refundNo}，退款 ¥${formatAmount(record.refundAmount)}？通过后会员卡将关闭并清零权益。`,
    okText: '通过',
    cancelText: '取消',
    async onOk() {
      await approveCardRefundApi(record.id);
      message.success('已审批通过，会员卡已关闭');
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
  const record = detail.value;
  if (!record) return;
  if (!rejectReason.value.trim()) {
    message.warning('请填写驳回原因');
    return;
  }
  rejecting.value = true;
  try {
    await rejectCardRefundApi(record.id, rejectReason.value.trim());
    message.success('已驳回，会员卡已恢复原状态');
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
    title="退卡审批"
    description="门店提交的退卡申请在此审批，通过后会员卡关闭并清零权益，驳回则恢复原状态"
  >
    <a-card :bordered="false">
      <a-form layout="inline" class="mb-4">
        <a-form-item label="卡号">
          <a-input
            v-model:value="query.cardNo"
            allow-clear
            placeholder="模糊搜索"
            style="width: 160px"
            @press-enter="search"
          />
        </a-form-item>
        <a-form-item label="手机号">
          <a-input
            v-model:value="query.phone"
            allow-clear
            placeholder="模糊搜索"
            style="width: 140px"
            @press-enter="search"
          />
        </a-form-item>
        <a-form-item label="状态">
          <a-select
            v-model:value="query.status"
            allow-clear
            placeholder="全部状态"
            style="width: 130px"
          >
            <a-select-option value="PENDING">待审批</a-select-option>
            <a-select-option value="CONFIRMED">已通过</a-select-option>
            <a-select-option value="REJECTED">已驳回</a-select-option>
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
        :scroll="{ x: 1250 }"
        row-key="id"
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'storeName'">
            {{ record.storeName || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'refundAmount'">
            <span class="text-red-600">¥{{ formatAmount(record.refundAmount) }}</span>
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
              {{ record.status === 'PENDING' ? '审批' : '查看' }}
            </a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-drawer title="退卡审批" v-model:open="detailOpen" width="580">
      <template v-if="detail">
        <a-descriptions bordered :column="2" size="small">
          <a-descriptions-item label="退卡单号" :span="2">
            {{ detail.refundNo }}
          </a-descriptions-item>
          <a-descriptions-item label="门店">
            {{ detail.storeName || '—' }}
          </a-descriptions-item>
          <a-descriptions-item label="状态">
            <a-tag :color="STATUS_MAP[detail.status]?.color">
              {{ STATUS_MAP[detail.status]?.text }}
            </a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="卡号">{{ detail.cardNo }}</a-descriptions-item>
          <a-descriptions-item label="卡项">{{ detail.productName }}</a-descriptions-item>
          <a-descriptions-item label="会员">
            {{ detail.memberName }}
          </a-descriptions-item>
          <a-descriptions-item label="手机号">
            {{ detail.memberPhone }}
          </a-descriptions-item>
          <template v-if="detail.cardType === 'TIMES'">
            <a-descriptions-item label="卡类型">次卡</a-descriptions-item>
            <a-descriptions-item label="卡售价">
              ¥{{ formatAmount(detail.facePrice) }}
            </a-descriptions-item>
            <a-descriptions-item label="剩余付费次数">
              {{ detail.remainTimes }} 次 × ¥{{ formatAmount(detail.unitPrice) }}
            </a-descriptions-item>
            <a-descriptions-item label="剩余赠送次数">
              {{ detail.remainGiftTimes }} 次（不退）
            </a-descriptions-item>
          </template>
          <template v-else>
            <a-descriptions-item label="卡类型">储值卡</a-descriptions-item>
            <a-descriptions-item label="当前余额">
              ¥{{ formatAmount(detail.balance) }}
            </a-descriptions-item>
            <a-descriptions-item label="赠送金额（不退）">
              ¥{{ formatAmount(detail.initGiftAmount) }}
            </a-descriptions-item>
          </template>
          <a-descriptions-item label="退款金额" :span="2">
            <span class="text-lg font-medium text-red-600">
              ¥{{ formatAmount(detail.refundAmount) }}
            </span>
          </a-descriptions-item>
          <a-descriptions-item label="退卡原因" :span="2">
            {{ detail.reason || '—' }}
          </a-descriptions-item>
          <a-descriptions-item label="提交时间" :span="2">
            {{ formatTime(detail.createdAt) }}
          </a-descriptions-item>
          <a-descriptions-item v-if="detail.rejectReason" label="驳回原因" :span="2">
            {{ detail.rejectReason }}
          </a-descriptions-item>
        </a-descriptions>
      </template>

      <template #footer>
        <div v-if="detail?.status === 'PENDING'" class="flex gap-3">
          <a-button @click="openReject">驳回</a-button>
          <a-button type="primary" @click="approve">审批通过</a-button>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="rejectOpen"
      :confirm-loading="rejecting"
      ok-text="确认驳回"
      title="驳回退卡申请"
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
