<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import {
  applyCardRefundApi,
  consumeMemberCardApi,
  extendMemberCardApi,
  getMemberCardDetailApi,
  getMemberCardPageApi,
  type MemberCardDetail,
  type MemberCardRow,
  transferMemberCardApi,
} from '#/api/member';
import { getStaffPageApi } from '#/api/staff';
import { formatAmount, newRequestNo } from '#/utils/format';

defineOptions({ name: 'MemberCards' });

const userStore = useUserStore();
const roles = computed<string[]>(() => userStore.userInfo?.roles ?? []);
/** 门店/加盟商侧才可操作，总部仅查看 */
const canOperate = computed(
  () =>
    roles.value.includes('FRANCHISEE_ADMIN') || roles.value.includes('STORE_OP'),
);

const loading = ref(false);
const rows = ref<MemberCardRow[]>([]);
const total = ref(0);
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  cardNo: '',
  phone: '',
  status: undefined as string | undefined,
});
const staffOptions = ref<{ label: string; value: string }[]>([]);

const columns = [
  { title: '卡号', dataIndex: 'cardNo', width: 150 },
  { title: '会员', dataIndex: 'memberName', width: 100 },
  { title: '手机号', dataIndex: 'memberPhone', width: 125 },
  { title: '门店', dataIndex: 'storeName' },
  { title: '卡项', dataIndex: 'productName' },
  { title: '类型', dataIndex: 'cardType', width: 85 },
  { title: '剩余次数', dataIndex: 'remainTimes', width: 110 },
  { title: '余额', dataIndex: 'balance', width: 110 },
  { title: '有效期至', dataIndex: 'expireDate', width: 110 },
  { title: '状态', dataIndex: 'status', width: 90 },
  { title: '操作', dataIndex: 'action', width: 250, fixed: 'right' as const },
];

const consumeOpen = ref(false);
const consumeCard = ref<MemberCardRow>();
const submitting = ref(false);
const consumeForm = reactive({
  times: 1,
  amount: undefined as number | undefined,
  serviceName: '',
  beautician: undefined as string | undefined,
  remark: '',
});

const detailOpen = ref(false);
const detailLoading = ref(false);
const detail = ref<MemberCardDetail | null>(null);

const flowColumns = [
  { title: '类型', dataIndex: 'flowType', width: 90 },
  { title: '次数变动', dataIndex: 'timesChange', width: 100 },
  { title: '赠送变动', dataIndex: 'giftTimesChange', width: 100 },
  { title: '金额变动', dataIndex: 'amountChange', width: 110 },
  { title: '变更后余额', dataIndex: 'balanceAfter', width: 120 },
  { title: '变更后次数', dataIndex: 'remainTimesAfter', width: 130 },
  { title: '服务项目', dataIndex: 'serviceName' },
  { title: '美容师', dataIndex: 'beautician', width: 100 },
  { title: '单号', dataIndex: 'bizNo', width: 140 },
  { title: '备注', dataIndex: 'remark', width: 220 },
  { title: '时间', dataIndex: 'createdAt', width: 160 },
];

async function loadStaff() {
  const data = await getStaffPageApi({
    pageNum: 1,
    pageSize: 100,
    roleType: 'BEAUTICIAN',
    status: 'ENABLED',
  });
  staffOptions.value = data.records.map((s) => ({
    label: s.staffName,
    value: s.staffName,
  }));
}

async function load() {
  loading.value = true;
  try {
    const data = await getMemberCardPageApi({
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

function openConsume(row: MemberCardRow) {
  if (row.status !== 'ACTIVE') {
    message.warning('会员卡当前状态不可耗卡');
    return;
  }
  consumeCard.value = row;
  Object.assign(consumeForm, {
    times: 1,
    amount: undefined,
    serviceName: '',
    beautician: undefined,
    remark: '',
  });
  consumeOpen.value = true;
}

async function submitConsume() {
  if (!consumeCard.value) return;
  if (!consumeForm.beautician) {
    message.warning('请选择美容师');
    return;
  }
  if (
    consumeCard.value.cardType === 'TIMES' &&
    (!consumeForm.times || consumeForm.times <= 0)
  ) {
    message.warning('请填写扣减次数');
    return;
  }
  if (consumeCard.value.cardType === 'SAVED_VALUE') {
    if (!consumeForm.serviceName.trim()) {
      message.warning('请填写消费的服务项目');
      return;
    }
    if (!consumeForm.amount || consumeForm.amount <= 0) {
      message.warning('请填写本次消费金额');
      return;
    }
  }
  submitting.value = true;
  try {
    await consumeMemberCardApi({
      cardId: consumeCard.value.id,
      requestNo: newRequestNo(),
      times:
        consumeCard.value.cardType === 'TIMES' ? consumeForm.times : undefined,
      amount:
        consumeCard.value.cardType === 'SAVED_VALUE'
          ? consumeForm.amount
          : undefined,
      serviceName: consumeForm.serviceName.trim() || undefined,
      beautician: consumeForm.beautician,
      remark: consumeForm.remark || undefined,
    });
    message.success('耗卡成功，剩余权益已更新');
    consumeOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

async function viewDetail(row: MemberCardRow) {
  detailOpen.value = true;
  detailLoading.value = true;
  detail.value = null;
  try {
    detail.value = await getMemberCardDetailApi(row.id);
  } finally {
    detailLoading.value = false;
  }
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

function signed(value?: number) {
  const n = Number(value ?? 0);
  if (n === 0) return '0';
  return n > 0 ? `+${n}` : `${n}`;
}

function signedAmount(value?: number | string) {
  const n = Number(value ?? 0);
  if (n === 0) return '0.00';
  return `${n > 0 ? '+' : ''}${formatAmount(n)}`;
}

function statusText(status: string) {
  return (
    {
      ACTIVE: '生效中',
      CLOSED: '已关闭',
      EXPIRED: '已过期',
      REFUNDING: '退卡审批中',
    }[status] ?? status
  );
}

function statusColor(status: string) {
  return (
    {
      ACTIVE: 'green',
      CLOSED: 'default',
      EXPIRED: 'orange',
      REFUNDING: 'red',
    }[status] ?? 'default'
  );
}

const FLOW_MAP: Record<string, { color: string; text: string }> = {
  OPEN: { color: 'green', text: '开卡' },
  CONSUME: { color: 'blue', text: '耗卡' },
  EXTEND: { color: 'cyan', text: '延期' },
  TRANSFER: { color: 'purple', text: '转赠' },
  REFUND: { color: 'red', text: '退卡' },
};

// ---------- 延期 ----------
const extendOpen = ref(false);
const extendCard = ref<MemberCardRow>();
const extendMonths = ref(1);

function openExtend(row: MemberCardRow) {
  extendCard.value = row;
  extendMonths.value = 1;
  extendOpen.value = true;
}

async function submitExtend() {
  if (!extendCard.value) return;
  submitting.value = true;
  try {
    const expire = await extendMemberCardApi({
      cardId: extendCard.value.id,
      months: extendMonths.value,
    });
    message.success(`延期成功，新的有效期至 ${expire}`);
    extendOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

// ---------- 门店内转赠 ----------
const transferOpen = ref(false);
const transferCard = ref<MemberCardRow>();
const transferForm = reactive({ phone: '', memberName: '' });

function openTransfer(row: MemberCardRow) {
  transferCard.value = row;
  transferForm.phone = '';
  transferForm.memberName = '';
  transferOpen.value = true;
}

async function submitTransfer() {
  if (!transferCard.value) return;
  if (!/^1[3-9]\d{9}$/.test(transferForm.phone.trim())) {
    message.warning('请填写正确的 11 位手机号');
    return;
  }
  submitting.value = true;
  try {
    await transferMemberCardApi({
      cardId: transferCard.value.id,
      phone: transferForm.phone.trim(),
      memberName: transferForm.memberName.trim() || undefined,
    });
    message.success('转赠成功，会员卡已变更持卡人');
    transferOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

// ---------- 退卡申请 ----------
const refundOpen = ref(false);
const refundCard = ref<MemberCardRow>();
const refundReason = ref('');

function refundEstimate(card: MemberCardRow) {
  if (card.cardType === 'TIMES') {
    const total = Number(card.totalTimes ?? 0);
    if (total <= 0) return 0;
    return (Number(card.facePrice ?? 0) / total) * Number(card.remainTimes ?? 0);
  }
  return Math.max(
    0,
    Number(card.balance ?? 0) - Number(card.initGiftAmount ?? 0),
  );
}

function openRefund(row: MemberCardRow) {
  refundCard.value = row;
  refundReason.value = '';
  refundOpen.value = true;
}

async function submitRefund() {
  if (!refundCard.value) return;
  submitting.value = true;
  try {
    const refundNo = await applyCardRefundApi({
      cardId: refundCard.value.id,
      requestNo: newRequestNo(),
      reason: refundReason.value.trim() || undefined,
    });
    message.success(`退卡申请已提交（${refundNo}），待总部审批`);
    refundOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

onMounted(async () => {
  if (canOperate.value) {
    await loadStaff();
  }
  load();
});
</script>

<template>
  <Page
    title="会员卡台账"
    description="按卡号或手机号查询会员卡，查看开卡/耗卡流水，并完成次卡扣次与储值卡扣款"
  >
    <a-card :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="卡号">
          <a-input
            v-model:value="query.cardNo"
            allow-clear
            placeholder="模糊搜索"
            style="width: 170px"
            @press-enter="() => { query.pageNum = 1; load(); }"
          />
        </a-form-item>
        <a-form-item label="手机号">
          <a-input
            v-model:value="query.phone"
            allow-clear
            placeholder="模糊搜索"
            style="width: 160px"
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
              { label: '生效中', value: 'ACTIVE' },
              { label: '已过期', value: 'EXPIRED' },
              { label: '已关闭', value: 'CLOSED' },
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
        :scroll="{ x: 1400 }"
        :pagination="{
          current: query.pageNum,
          pageSize: query.pageSize,
          total,
          showTotal: (t: number) => `共 ${t} 条`,
        }"
        @change="(p: any) => { query.pageNum = p.current; load(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'storeName'">
            {{ record.storeName || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'cardType'">
            <a-tag :color="record.cardType === 'TIMES' ? 'blue' : 'purple'">
              {{ record.cardType === 'TIMES' ? '次卡' : '储值卡' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'remainTimes'">
            <template v-if="record.cardType === 'TIMES'">
              {{ record.remainTimes }} 次
              <span v-if="record.remainGiftTimes" class="text-xs text-gray-400">
                +赠 {{ record.remainGiftTimes }}
              </span>
            </template>
            <span v-else class="text-gray-400">—</span>
          </template>
          <template v-else-if="column.dataIndex === 'balance'">
            <span v-if="record.cardType === 'SAVED_VALUE'">
              ¥{{ formatAmount(record.balance) }}
            </span>
            <span v-else class="text-gray-400">—</span>
          </template>
          <template v-else-if="column.dataIndex === 'expireDate'">
            {{ record.expireDate || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="statusColor(record.status)">
              {{ statusText(record.status) }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'action'">
            <a-button type="link" size="small" @click="viewDetail(record)">
              详情
            </a-button>
            <template v-if="canOperate">
              <a-button
                type="link"
                size="small"
                :disabled="record.status !== 'ACTIVE'"
                @click="openConsume(record)"
              >
                耗卡
              </a-button>
              <a-button
                type="link"
                size="small"
                :disabled="!['ACTIVE', 'EXPIRED'].includes(record.status)"
                @click="openExtend(record)"
              >
                延期
              </a-button>
              <a-button
                type="link"
                size="small"
                :disabled="record.status !== 'ACTIVE'"
                @click="openTransfer(record)"
              >
                转赠
              </a-button>
              <a-button
                type="link"
                size="small"
                danger
                :disabled="!['ACTIVE', 'EXPIRED'].includes(record.status)"
                @click="openRefund(record)"
              >
                退卡
              </a-button>
            </template>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-modal
      v-model:open="consumeOpen"
      title="耗卡核销"
      width="560px"
      :mask-closable="false"
    >
      <template v-if="consumeCard">
        <a-descriptions :column="2" size="small" bordered class="mb-4">
          <a-descriptions-item label="卡号">{{ consumeCard.cardNo }}</a-descriptions-item>
          <a-descriptions-item label="会员">
            {{ consumeCard.memberName }}（{{ consumeCard.memberPhone }}）
          </a-descriptions-item>
          <a-descriptions-item label="卡项">{{ consumeCard.productName }}</a-descriptions-item>
          <a-descriptions-item label="类型">
            {{ consumeCard.cardType === 'TIMES' ? '次卡' : '储值卡' }}
          </a-descriptions-item>
          <template v-if="consumeCard.cardType === 'TIMES'">
            <a-descriptions-item label="剩余可用" :span="2">
              {{ consumeCard.remainTimes }} 次
              <span v-if="consumeCard.remainGiftTimes" class="text-orange-600">
                （其中赠送 {{ consumeCard.remainGiftTimes }} 次，优先扣减）
              </span>
            </a-descriptions-item>
          </template>
          <a-descriptions-item v-else label="当前余额" :span="2">
            ¥{{ formatAmount(consumeCard.balance) }}
          </a-descriptions-item>
        </a-descriptions>

        <a-form layout="vertical">
          <a-form-item v-if="consumeCard.cardType === 'TIMES'" label="本次扣减次数" required>
            <a-input-number
              v-model:value="consumeForm.times"
              :min="1"
              :max="
                (consumeCard.remainTimes ?? 0) +
                (consumeCard.remainGiftTimes ?? 0)
              "
              :precision="0"
              style="width: 100%"
            />
          </a-form-item>
          <template v-else>
            <a-form-item label="服务项目" required>
              <a-input
                v-model:value="consumeForm.serviceName"
                placeholder="如：精油 SPA 90 分钟"
              />
            </a-form-item>
            <a-form-item label="本次消费金额（元）" required>
              <a-input-number
                v-model:value="consumeForm.amount"
                :min="0.01"
                :max="Number(consumeCard.balance ?? 0)"
                :precision="2"
                style="width: 100%"
              />
            </a-form-item>
          </template>
          <a-form-item label="美容师" required>
            <a-select
              v-model:value="consumeForm.beautician"
              show-search
              placeholder="请选择本店美容师"
              :options="staffOptions"
            />
          </a-form-item>
          <a-form-item label="备注">
            <a-textarea v-model:value="consumeForm.remark" :rows="2" :maxlength="255" />
          </a-form-item>
        </a-form>
      </template>

      <template #footer>
        <a-button @click="consumeOpen = false">取消</a-button>
        <a-button type="primary" :loading="submitting" @click="submitConsume">
          确认耗卡
        </a-button>
      </template>
    </a-modal>

    <a-modal
      v-model:open="extendOpen"
      title="会员卡延期"
      width="480px"
      :mask-closable="false"
    >
      <template v-if="extendCard">
        <a-descriptions :column="1" size="small" bordered class="mb-4">
          <a-descriptions-item label="卡号">{{ extendCard.cardNo }}</a-descriptions-item>
          <a-descriptions-item label="会员">
            {{ extendCard.memberName }}（{{ extendCard.memberPhone }}）
          </a-descriptions-item>
          <a-descriptions-item label="当前有效期">
            {{ extendCard.expireDate || '—' }}
          </a-descriptions-item>
        </a-descriptions>
        <a-form layout="vertical">
          <a-form-item label="延长时长" required>
            <a-select
              v-model:value="extendMonths"
              :options="[
                { label: '1 个月', value: 1 },
                { label: '2 个月', value: 2 },
                { label: '3 个月', value: 3 },
              ]"
            />
          </a-form-item>
        </a-form>
        <div class="text-xs text-gray-500">每张卡仅可延期一次，已过期卡延期后自动恢复生效。</div>
      </template>
      <template #footer>
        <a-button @click="extendOpen = false">取消</a-button>
        <a-button type="primary" :loading="submitting" @click="submitExtend">
          确认延期
        </a-button>
      </template>
    </a-modal>

    <a-modal
      v-model:open="transferOpen"
      title="会员卡转赠"
      width="520px"
      :mask-closable="false"
    >
      <template v-if="transferCard">
        <a-descriptions :column="1" size="small" bordered class="mb-4">
          <a-descriptions-item label="卡号">{{ transferCard.cardNo }}</a-descriptions-item>
          <a-descriptions-item label="当前持卡人">
            {{ transferCard.memberName }}（{{ transferCard.memberPhone }}）
          </a-descriptions-item>
        </a-descriptions>
        <a-form layout="vertical">
          <a-form-item label="转入会员手机号" required>
            <a-input
              v-model:value="transferForm.phone"
              :maxlength="11"
              placeholder="输入同门店会员手机号"
            />
          </a-form-item>
          <a-form-item label="会员姓名">
            <a-input
              v-model:value="transferForm.memberName"
              :maxlength="32"
              placeholder="手机号未建档时必填，将自动建档"
            />
          </a-form-item>
        </a-form>
      </template>
      <template #footer>
        <a-button @click="transferOpen = false">取消</a-button>
        <a-button type="primary" :loading="submitting" @click="submitTransfer">
          确认转赠
        </a-button>
      </template>
    </a-modal>

    <a-modal
      v-model:open="refundOpen"
      title="退卡申请"
      width="560px"
      :mask-closable="false"
    >
      <template v-if="refundCard">
        <a-descriptions :column="2" size="small" bordered class="mb-4">
          <a-descriptions-item label="卡号" :span="2">
            {{ refundCard.cardNo }}
          </a-descriptions-item>
          <a-descriptions-item label="会员">
            {{ refundCard.memberName }}（{{ refundCard.memberPhone }}）
          </a-descriptions-item>
          <a-descriptions-item label="卡项">{{ refundCard.productName }}</a-descriptions-item>
          <template v-if="refundCard.cardType === 'TIMES'">
            <a-descriptions-item label="剩余付费次数">
              {{ refundCard.remainTimes }} 次
            </a-descriptions-item>
            <a-descriptions-item label="剩余赠送次数">
              {{ refundCard.remainGiftTimes }} 次（不退）
            </a-descriptions-item>
          </template>
          <template v-else>
            <a-descriptions-item label="当前余额">
              ¥{{ formatAmount(refundCard.balance) }}
            </a-descriptions-item>
            <a-descriptions-item label="赠送金额（不退）">
              ¥{{ formatAmount(refundCard.initGiftAmount) }}
            </a-descriptions-item>
          </template>
          <a-descriptions-item label="预计退款" :span="2">
            <span class="text-lg font-medium text-red-600">
              ¥{{ formatAmount(refundEstimate(refundCard)) }}
            </span>
            <span class="ml-2 text-xs text-gray-500">以总部审批结果为准</span>
          </a-descriptions-item>
        </a-descriptions>
        <a-form layout="vertical">
          <a-form-item label="退卡原因">
            <a-textarea v-model:value="refundReason" :rows="3" :maxlength="255" />
          </a-form-item>
        </a-form>
        <div class="text-xs text-orange-600">
          提交后该卡将被冻结，审批通过前无法耗卡；驳回后恢复原状态。
        </div>
      </template>
      <template #footer>
        <a-button @click="refundOpen = false">取消</a-button>
        <a-button danger type="primary" :loading="submitting" @click="submitRefund">
          提交退卡申请
        </a-button>
      </template>
    </a-modal>

    <a-drawer v-model:open="detailOpen" title="会员卡详情" width="860" destroy-on-close>
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <a-descriptions :column="3" size="small" bordered>
            <a-descriptions-item label="卡号" :span="2">
              {{ detail.card.cardNo }}
            </a-descriptions-item>
            <a-descriptions-item label="状态">
              <a-tag :color="statusColor(detail.card.status)">
                {{ statusText(detail.card.status) }}
              </a-tag>
            </a-descriptions-item>
            <a-descriptions-item label="会员">
              {{ detail.card.memberName }}
            </a-descriptions-item>
            <a-descriptions-item label="手机号">
              {{ detail.card.memberPhone }}
            </a-descriptions-item>
            <a-descriptions-item label="门店">
              {{ detail.card.storeName || '—' }}
            </a-descriptions-item>
            <a-descriptions-item label="卡项">
              {{ detail.card.productName }}
            </a-descriptions-item>
            <a-descriptions-item label="售价">
              ¥{{ formatAmount(detail.card.facePrice) }}
            </a-descriptions-item>
            <a-descriptions-item label="收款方式">
              {{
                { ALIPAY: '支付宝', CARD: '银行卡', CASH: '现金', WECHAT: '微信' }[
                  detail.card.paymentMethod ?? ''
                ] || '—'
              }}
            </a-descriptions-item>
            <template v-if="detail.card.cardType === 'TIMES'">
              <a-descriptions-item label="购买次数">
                {{ detail.card.totalTimes }} 次
              </a-descriptions-item>
              <a-descriptions-item label="赠送次数">
                {{ detail.card.giftTimes }} 次
              </a-descriptions-item>
              <a-descriptions-item label="剩余次数">
                {{ detail.card.remainTimes }} 次（赠 {{ detail.card.remainGiftTimes }}）
              </a-descriptions-item>
            </template>
            <template v-else>
              <a-descriptions-item label="储值本金">
                ¥{{ formatAmount(detail.card.initAmount) }}
              </a-descriptions-item>
              <a-descriptions-item label="赠送金额">
                ¥{{ formatAmount(detail.card.initGiftAmount) }}
              </a-descriptions-item>
              <a-descriptions-item label="当前余额">
                ¥{{ formatAmount(detail.card.balance) }}
              </a-descriptions-item>
            </template>
            <a-descriptions-item label="有效期至">
              {{ detail.card.expireDate || '—' }}
            </a-descriptions-item>
            <a-descriptions-item label="开卡时间">
              {{ formatTime(detail.card.openedAt) }}
            </a-descriptions-item>
            <a-descriptions-item label="备注">
              {{ detail.card.remark || '—' }}
            </a-descriptions-item>
          </a-descriptions>

          <div class="mt-4 mb-2 font-medium">卡流水</div>
          <a-table
            :columns="flowColumns"
            :data-source="detail.flows"
            row-key="id"
            size="small"
            :scroll="{ x: 1100 }"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'flowType'">
                <a-tag :color="FLOW_MAP[record.flowType]?.color ?? 'default'">
                  {{ FLOW_MAP[record.flowType]?.text ?? record.flowType }}
                </a-tag>
              </template>
              <template v-else-if="column.dataIndex === 'timesChange'">
                {{ signed(record.timesChange) }}
              </template>
              <template v-else-if="column.dataIndex === 'giftTimesChange'">
                {{ signed(record.giftTimesChange) }}
              </template>
              <template v-else-if="column.dataIndex === 'amountChange'">
                {{ signedAmount(record.amountChange) }}
              </template>
              <template v-else-if="column.dataIndex === 'balanceAfter'">
                ¥{{ formatAmount(record.balanceAfter) }}
              </template>
              <template v-else-if="column.dataIndex === 'remainTimesAfter'">
                {{ record.remainTimesAfter }} 次（赠 {{ record.remainGiftTimesAfter }}）
              </template>
              <template v-else-if="column.dataIndex === 'createdAt'">
                {{ formatTime(record.createdAt) }}
              </template>
              <template v-else-if="column.dataIndex === 'serviceName'">
                {{ record.serviceName || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'beautician'">
                {{ record.beautician || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'bizNo'">
                {{ record.bizNo || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'remark'">
                {{ record.remark || '—' }}
              </template>
            </template>
          </a-table>
        </template>
      </a-spin>
    </a-drawer>
  </Page>
</template>
