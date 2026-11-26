<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import {
  createReimbursementApi,
  getReimbursementDetailApi,
  getReimbursementPageApi,
  uploadVoucherApi,
  type Reimbursement,
  type ReimbursementDetail,
} from '#/api/reimbursement';
import { formatAmount } from '#/utils/format';

defineOptions({ name: 'FinanceReimburse' });

const ITEM_OPTIONS = [
  '房租',
  '水电物业',
  '物料耗材',
  '市场推广',
  '差旅交通',
  '其他',
];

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
}>({ pageNum: 1, pageSize: 10 });

const columns = [
  { title: '单号', dataIndex: 'reimbursementNo', width: 150 },
  { title: '报销月份', dataIndex: 'reimburseMonth', width: 110 },
  { title: '报销项目', dataIndex: 'itemName', width: 130 },
  { title: '报销金额', align: 'right' as const, dataIndex: 'amount', width: 120 },
  { title: '发票', align: 'center' as const, dataIndex: 'voucherCount', width: 80 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '驳回原因', dataIndex: 'rejectReason' },
  { title: '提交时间', dataIndex: 'createdAt', width: 160 },
  { fixed: 'right' as const, key: 'action', title: '操作', width: 90 },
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

// ---------- 新建报销 ----------
const createOpen = ref(false);
const submitting = ref(false);
const uploading = ref(0);
const form = reactive<{
  amount?: number;
  itemName?: string;
  month: string;
  remark: string;
}>({ month: '', itemName: undefined, amount: undefined, remark: '' });
const fileList = ref<any[]>([]);
const vouchers = ref<Record<string, { name: string; url: string }>>({});

function currentMonth() {
  const now = new Date();
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}`;
}

function openCreate() {
  form.month = currentMonth();
  form.itemName = undefined;
  form.amount = undefined;
  form.remark = '';
  fileList.value = [];
  vouchers.value = {};
  createOpen.value = true;
}

function customRequest(options: any) {
  const file = options.file as File & { url?: string };
  uploading.value += 1;
  uploadVoucherApi(file)
    .then((res) => {
      file.url = res.url;
      vouchers.value[file.uid] = { name: file.name, url: res.url };
      options.onSuccess?.(res, file);
    })
    .catch((error: any) => {
      message.error(error?.message || '发票上传失败，请重试');
      options.onError?.(error);
    })
    .finally(() => {
      uploading.value -= 1;
    });
}

function onRemove(file: any) {
  delete vouchers.value[file.uid];
  return true;
}

async function submit() {
  if (!form.itemName) {
    message.warning('请选择报销项目');
    return;
  }
  if (!form.amount || Number(form.amount) <= 0) {
    message.warning('请输入大于 0 的报销金额');
    return;
  }
  if (uploading.value > 0) {
    message.warning('发票上传中，请稍候');
    return;
  }
  const list = Object.values(vouchers.value);
  if (list.length === 0) {
    message.warning('请至少上传 1 张发票凭证');
    return;
  }
  submitting.value = true;
  try {
    await createReimbursementApi({
      amount: Number(form.amount),
      itemName: form.itemName,
      month: form.month,
      remark: form.remark,
      vouchers: list,
    });
    message.success('报销已提交，等待总部审核');
    createOpen.value = false;
    await load();
  } finally {
    submitting.value = false;
  }
}

// ---------- 详情 ----------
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

function isPdf(url: string) {
  return url.toLowerCase().endsWith('.pdf');
}

onMounted(load);
</script>

<template>
  <Page
    title="报销"
    description="按月度提交报销：选择报销项目、填写金额并上传发票凭证，由总部财务审核"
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
        <a-form-item>
          <a-button type="primary" ghost @click="openCreate">新建报销</a-button>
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
        :scroll="{ x: 1100 }"
        row-key="id"
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'amount'">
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
          <template v-else-if="column.dataIndex === 'rejectReason'">
            <span class="text-gray-500">{{ record.rejectReason || '—' }}</span>
          </template>
          <template v-else-if="column.dataIndex === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button type="link" size="small" @click="openDetail(record)">
              查看
            </a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-modal
      v-model:open="createOpen"
      :confirm-loading="submitting"
      destroy-on-close
      ok-text="提交审核"
      title="新建报销"
      width="680px"
      @ok="submit"
    >
      <a-form layout="vertical" class="pt-2">
        <a-row :gutter="16">
          <a-col :span="12">
            <a-form-item label="报销月份" required>
              <a-date-picker
                v-model:value="form.month"
                picker="month"
                style="width: 100%"
                value-format="YYYY-MM"
              />
            </a-form-item>
          </a-col>
          <a-col :span="12">
            <a-form-item label="报销项目" required>
              <a-select
                v-model:value="form.itemName"
                placeholder="请选择报销项目"
              >
                <a-select-option
                  v-for="item in ITEM_OPTIONS"
                  :key="item"
                  :value="item"
                >
                  {{ item }}
                </a-select-option>
              </a-select>
            </a-form-item>
          </a-col>
        </a-row>
        <a-form-item label="报销金额（元）" required>
          <a-input-number
            v-model:value="form.amount"
            :min="0.01"
            :precision="2"
            placeholder="0.00"
            style="width: 100%"
          />
        </a-form-item>
        <a-form-item label="备注">
          <a-input
            v-model:value="form.remark"
            :maxlength="255"
            placeholder="补充说明（选填）"
          />
        </a-form-item>
        <a-form-item label="发票凭证" required>
          <a-upload
            v-model:file-list="fileList"
            accept="image/jpeg,image/png,image/webp,application/pdf"
            :custom-request="customRequest"
            list-type="picture-card"
            :max-count="9"
            :multiple="true"
            @remove="onRemove"
          >
            <div class="text-gray-500">
              <div class="text-2xl">+</div>
              <div class="text-xs">上传发票</div>
            </div>
          </a-upload>
          <div class="text-xs text-gray-500">
            支持 jpg / png / webp / pdf，单张不超过 10MB，最多 9 张
          </div>
        </a-form-item>
      </a-form>
    </a-modal>

    <a-drawer v-model:open="detailOpen" title="报销详情" width="560">
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <a-descriptions bordered :column="2" size="small">
            <a-descriptions-item label="单号" :span="2">
              {{ detail.record.reimbursementNo }}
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
            <a-descriptions-item label="审核时间">
              {{ formatTime(detail.record.reviewedAt) }}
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
    </a-drawer>
  </Page>
</template>
