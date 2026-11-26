<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message, Modal } from 'ant-design-vue';

import {
  changeCardProductStatusApi,
  createCardProductApi,
  getCardProductPageApi,
  updateCardProductApi,
  type CardProductRow,
} from '#/api/member';
import { formatAmount } from '#/utils/format';

defineOptions({ name: 'MemberCardProduct' });

const loading = ref(false);
const rows = ref<CardProductRow[]>([]);
const total = ref(0);
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  status: undefined as string | undefined,
});

const columns = [
  { title: '卡项编码', dataIndex: 'productCode', width: 110 },
  { title: '卡项名称', dataIndex: 'productName' },
  { title: '类型', dataIndex: 'cardType', width: 90 },
  { title: '售价', dataIndex: 'facePrice', width: 110 },
  { title: '卡项内容', dataIndex: 'content', width: 170 },
  { title: '有效期', dataIndex: 'validMonths', width: 90 },
  { title: '开卡提成', dataIndex: 'commissionRate', width: 100 },
  { title: '耗卡提成', dataIndex: 'serviceCommissionRate', width: 100 },
  { title: '状态', dataIndex: 'status', width: 90 },
  { title: '操作', dataIndex: 'action', width: 140, fixed: 'right' as const },
];

const modalOpen = ref(false);
const submitting = ref(false);
const editId = ref<number>();
const form = reactive({
  productName: '',
  cardType: 'TIMES' as 'SAVED_VALUE' | 'TIMES',
  facePrice: 0,
  baseAmount: 0,
  giftAmount: 0,
  totalTimes: 1,
  giftTimes: 0,
  validMonths: 12,
  commissionRate: 0,
  serviceCommissionRate: 0,
  remark: '',
});

function contentText(row: CardProductRow) {
  if (row.cardType === 'TIMES') {
    return `${row.totalTimes} 次${row.giftTimes ? `（赠 ${row.giftTimes} 次）` : ''}`;
  }
  return `本金 ¥${formatAmount(row.baseAmount)} + 赠 ¥${formatAmount(row.giftAmount)}`;
}

async function load() {
  loading.value = true;
  try {
    const data = await getCardProductPageApi({
      ...query,
      keyword: query.keyword || undefined,
      status: query.status || undefined,
    });
    rows.value = data.records;
    total.value = data.total;
  } finally {
    loading.value = false;
  }
}

function resetForm() {
  Object.assign(form, {
    productName: '',
    cardType: 'TIMES',
    facePrice: 0,
    baseAmount: 0,
    giftAmount: 0,
    totalTimes: 1,
    giftTimes: 0,
    validMonths: 12,
    commissionRate: 0,
    serviceCommissionRate: 0,
    remark: '',
  });
}

function openCreate() {
  editId.value = undefined;
  resetForm();
  modalOpen.value = true;
}

function openEdit(row: CardProductRow) {
  editId.value = row.id;
  Object.assign(form, {
    productName: row.productName,
    cardType: row.cardType,
    facePrice: Number(row.facePrice ?? 0),
    baseAmount: Number(row.baseAmount ?? 0),
    giftAmount: Number(row.giftAmount ?? 0),
    totalTimes: Number(row.totalTimes ?? 0),
    giftTimes: Number(row.giftTimes ?? 0),
    validMonths: Number(row.validMonths ?? 12),
    commissionRate: Number(row.commissionRate ?? 0),
    serviceCommissionRate: Number(row.serviceCommissionRate ?? 0),
    remark: row.remark ?? '',
  });
  modalOpen.value = true;
}

async function submit() {
  if (!form.productName.trim()) {
    message.warning('请填写卡项名称');
    return;
  }
  submitting.value = true;
  try {
    const payload = { ...form, productName: form.productName.trim() };
    if (editId.value) {
      await updateCardProductApi(editId.value, payload);
      message.success('卡项已更新');
    } else {
      await createCardProductApi(payload);
      message.success('卡项已创建');
    }
    modalOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

function toggleStatus(row: CardProductRow) {
  const enable = row.status !== 'ENABLED';
  Modal.confirm({
    title: enable ? '启用卡项' : '停用卡项',
    content: enable
      ? `确认启用「${row.productName}」？启用后门店可开卡。`
      : `确认停用「${row.productName}」？停用后门店不能再开该卡项，已开的卡不受影响。`,
    okText: enable ? '启用' : '停用',
    cancelText: '取消',
    onOk: async () => {
      await changeCardProductStatusApi(row.id, enable);
      message.success(enable ? '已启用' : '已停用');
      load();
    },
  });
}

onMounted(load);
</script>

<template>
  <Page
    title="卡项目录"
    description="总部统一维护卡项售价、次数与提成比例；门店开卡只能选择启用中的卡项"
  >
    <template #extra>
      <a-button type="primary" @click="openCreate">新增卡项</a-button>
    </template>

    <a-card :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="关键词">
          <a-input
            v-model:value="query.keyword"
            allow-clear
            placeholder="卡项名称 / 编码"
            style="width: 200px"
            @press-enter="() => { query.pageNum = 1; load(); }"
          />
        </a-form-item>
        <a-form-item label="状态">
          <a-select
            v-model:value="query.status"
            allow-clear
            placeholder="全部"
            style="width: 120px"
            :options="[
              { label: '启用', value: 'ENABLED' },
              { label: '停用', value: 'DISABLED' },
            ]"
          />
        </a-form-item>
        <a-form-item>
          <a-button type="primary" @click="() => { query.pageNum = 1; load(); }">
            查询
          </a-button>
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
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'cardType'">
            <a-tag :color="record.cardType === 'TIMES' ? 'blue' : 'purple'">
              {{ record.cardType === 'TIMES' ? '次卡' : '储值卡' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'facePrice'">
            ¥{{ formatAmount(record.facePrice) }}
          </template>
          <template v-else-if="column.dataIndex === 'content'">
            {{ contentText(record) }}
          </template>
          <template v-else-if="column.dataIndex === 'validMonths'">
            {{ record.validMonths }} 个月
          </template>
          <template v-else-if="column.dataIndex === 'commissionRate'">
            {{ formatAmount(record.commissionRate) }}%
          </template>
          <template v-else-if="column.dataIndex === 'serviceCommissionRate'">
            {{ formatAmount(record.serviceCommissionRate) }}%
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="record.status === 'ENABLED' ? 'green' : 'default'">
              {{ record.status === 'ENABLED' ? '启用' : '停用' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'action'">
            <a-button type="link" size="small" @click="openEdit(record)">
              编辑
            </a-button>
            <a-button
              type="link"
              size="small"
              :danger="record.status === 'ENABLED'"
              @click="toggleStatus(record)"
            >
              {{ record.status === 'ENABLED' ? '停用' : '启用' }}
            </a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-modal
      v-model:open="modalOpen"
      :title="editId ? '编辑卡项' : '新增卡项'"
      width="720px"
      :mask-closable="false"
    >
      <a-form layout="vertical">
        <div class="grid grid-cols-2 gap-x-4">
          <a-form-item label="卡项名称" required>
            <a-input v-model:value="form.productName" placeholder="如：深层补水次卡（10次）" />
          </a-form-item>
          <a-form-item label="卡类型" required>
            <a-radio-group v-model:value="form.cardType" button-style="solid">
              <a-radio-button value="TIMES">次卡</a-radio-button>
              <a-radio-button value="SAVED_VALUE">储值卡</a-radio-button>
            </a-radio-group>
          </a-form-item>
          <a-form-item label="统一售价（元）" required>
            <a-input-number v-model:value="form.facePrice" :min="0" :precision="2" style="width: 100%" />
          </a-form-item>
          <a-form-item label="有效期（月）" required>
            <a-input-number v-model:value="form.validMonths" :min="1" :max="120" style="width: 100%" />
          </a-form-item>

          <template v-if="form.cardType === 'TIMES'">
            <a-form-item label="购买次数" required>
              <a-input-number v-model:value="form.totalTimes" :min="1" :precision="0" style="width: 100%" />
            </a-form-item>
            <a-form-item label="赠送次数">
              <a-input-number v-model:value="form.giftTimes" :min="0" :precision="0" style="width: 100%" />
            </a-form-item>
          </template>
          <template v-else>
            <a-form-item label="储值本金（元）" required>
              <a-input-number v-model:value="form.baseAmount" :min="0" :precision="2" style="width: 100%" />
            </a-form-item>
            <a-form-item label="赠送金额（元）">
              <a-input-number v-model:value="form.giftAmount" :min="0" :precision="2" style="width: 100%" />
            </a-form-item>
          </template>

          <a-form-item label="开卡提成比例（%）">
            <a-input-number v-model:value="form.commissionRate" :min="0" :max="100" :precision="2" style="width: 100%" />
          </a-form-item>
          <a-form-item label="耗卡提成比例（%）">
            <a-input-number v-model:value="form.serviceCommissionRate" :min="0" :max="100" :precision="2" style="width: 100%" />
          </a-form-item>
        </div>
        <a-form-item label="备注">
          <a-textarea v-model:value="form.remark" :rows="2" :maxlength="255" placeholder="选填" />
        </a-form-item>
      </a-form>

      <template #footer>
        <a-button @click="modalOpen = false">取消</a-button>
        <a-button type="primary" :loading="submitting" @click="submit">保存</a-button>
      </template>
    </a-modal>
  </Page>
</template>
