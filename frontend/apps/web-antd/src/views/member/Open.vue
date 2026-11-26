<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message } from 'ant-design-vue';
import { useRouter } from 'vue-router';

import {
  getCardProductOptionsApi,
  getMemberByPhoneApi,
  openMemberCardApi,
  type CardProductRow,
  type MemberRow,
} from '#/api/member';
import { getStaffPageApi } from '#/api/staff';
import { formatAmount, newRequestNo } from '#/utils/format';

defineOptions({ name: 'MemberOpen' });

const router = useRouter();
const products = ref<CardProductRow[]>([]);
const staffOptions = ref<{ label: string; value: string }[]>([]);
const foundMember = ref<MemberRow | null>(null);
const submitting = ref(false);

const form = reactive({
  phone: '',
  memberName: '',
  gender: 'FEMALE',
  source: undefined as string | undefined,
  beautician: undefined as string | undefined,
  productId: undefined as number | undefined,
  paymentMethod: 'WECHAT',
  remark: '',
});

const selectedProduct = computed(() =>
  products.value.find((p) => p.id === form.productId),
);

async function loadOptions() {
  const [list, staff] = await Promise.all([
    getCardProductOptionsApi(),
    getStaffPageApi({
      pageNum: 1,
      pageSize: 100,
      roleType: 'BEAUTICIAN',
      status: 'ENABLED',
    }),
  ]);
  products.value = list;
  staffOptions.value = staff.records.map((s) => ({
    label: s.staffName,
    value: s.staffName,
  }));
}

async function lookupMember() {
  const phone = form.phone.trim();
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    foundMember.value = null;
    return;
  }
  const member = await getMemberByPhoneApi(phone);
  foundMember.value = member;
  if (member) {
    form.memberName = member.name;
    form.gender = member.gender || 'FEMALE';
    form.source = member.source || undefined;
    form.beautician = member.beautician || form.beautician;
    message.success(`已匹配老会员：${member.name}`);
  }
}

async function submit() {
  if (!/^1[3-9]\d{9}$/.test(form.phone.trim())) {
    message.warning('请填写正确的 11 位手机号');
    return;
  }
  if (!foundMember.value && !form.memberName.trim()) {
    message.warning('请填写会员姓名');
    return;
  }
  if (!form.productId) {
    message.warning('请选择卡项');
    return;
  }
  if (!form.beautician) {
    message.warning('请选择开卡美容师');
    return;
  }
  submitting.value = true;
  try {
    await openMemberCardApi({
      requestNo: newRequestNo(),
      productId: form.productId,
      memberId: foundMember.value?.id,
      memberName: form.memberName.trim() || undefined,
      phone: form.phone.trim(),
      gender: form.gender,
      source: form.source,
      beautician: form.beautician,
      paymentMethod: form.paymentMethod,
      remark: form.remark || undefined,
    });
    message.success('开卡成功，已生成会员卡与开卡流水');
    router.push('/member/cards');
  } finally {
    submitting.value = false;
  }
}

function resetForm() {
  Object.assign(form, {
    phone: '',
    memberName: '',
    gender: 'FEMALE',
    source: undefined,
    beautician: undefined,
    productId: undefined,
    paymentMethod: 'WECHAT',
    remark: '',
  });
  foundMember.value = null;
}

onMounted(loadOptions);
</script>

<template>
  <Page
    title="开卡收银"
    description="线下收款登记开卡：卡项售价由总部统一维护，门店不可改价；开卡内容写入快照，调价不回溯"
  >
    <div class="grid gap-4 lg:grid-cols-3">
      <a-card class="lg:col-span-2" title="顾客与卡项" :bordered="false">
        <a-form layout="vertical">
          <div class="grid grid-cols-2 gap-x-4">
            <a-form-item label="会员手机号" required>
              <a-input
                v-model:value="form.phone"
                placeholder="11 位手机号，输入后自动匹配会员"
                :maxlength="11"
                @blur="lookupMember"
                @press-enter="lookupMember"
              />
              <div v-if="foundMember" class="mt-1 text-xs text-green-600">
                老会员：{{ foundMember.name }}（{{ foundMember.memberNo }}）
              </div>
            </a-form-item>
            <a-form-item label="会员姓名" required>
              <a-input
                v-model:value="form.memberName"
                :disabled="!!foundMember"
                placeholder="请填写真实姓名"
              />
            </a-form-item>
            <a-form-item label="性别">
              <a-select
                v-model:value="form.gender"
                :disabled="!!foundMember"
                :options="[
                  { label: '女', value: 'FEMALE' },
                  { label: '男', value: 'MALE' },
                  { label: '保密', value: 'UNKNOWN' },
                ]"
              />
            </a-form-item>
            <a-form-item label="来源渠道">
              <a-select
                v-model:value="form.source"
                allow-clear
                :disabled="!!foundMember"
                :options="[
                  { label: '自然进店', value: '自然进店' },
                  { label: '老客转介绍', value: '老客转介绍' },
                  { label: '线上渠道', value: '线上渠道' },
                  { label: '活动引流', value: '活动引流' },
                  { label: '其他', value: '其他' },
                ]"
              />
            </a-form-item>
            <a-form-item label="开卡美容师" required>
              <a-select
                v-model:value="form.beautician"
                show-search
                placeholder="请选择本店美容师"
                :options="staffOptions"
              />
            </a-form-item>
            <a-form-item label="收款方式">
              <a-select
                v-model:value="form.paymentMethod"
                :options="[
                  { label: '微信', value: 'WECHAT' },
                  { label: '支付宝', value: 'ALIPAY' },
                  { label: '现金', value: 'CASH' },
                  { label: '银行卡', value: 'CARD' },
                ]"
              />
            </a-form-item>
          </div>

          <a-form-item label="选择卡项" required>
            <a-select
              v-model:value="form.productId"
              show-search
              option-filter-prop="label"
              placeholder="仅可选择总部启用中的卡项"
              :options="
                products.map((p) => ({
                  label: `${p.productName} · ¥${formatAmount(p.facePrice)}`,
                  value: p.id,
                }))
              "
            />
          </a-form-item>

          <a-form-item label="备注">
            <a-textarea
              v-model:value="form.remark"
              :rows="2"
              :maxlength="255"
              placeholder="选填，如收款凭证号"
            />
          </a-form-item>
        </a-form>

        <div class="mt-2 flex justify-end gap-2">
          <a-button @click="resetForm">重置</a-button>
          <a-button type="primary" :loading="submitting" @click="submit">
            确认收款并开卡
          </a-button>
        </div>
      </a-card>

      <a-card title="开卡确认单" :bordered="false">
        <template v-if="selectedProduct">
          <a-descriptions :column="1" size="small" bordered>
            <a-descriptions-item label="卡项">
              {{ selectedProduct.productName }}
            </a-descriptions-item>
            <a-descriptions-item label="类型">
              {{ selectedProduct.cardType === 'TIMES' ? '次卡' : '储值卡' }}
            </a-descriptions-item>
            <a-descriptions-item label="应收金额">
              <span class="text-lg font-semibold text-orange-600">
                ¥{{ formatAmount(selectedProduct.facePrice) }}
              </span>
            </a-descriptions-item>
            <a-descriptions-item v-if="selectedProduct.cardType === 'TIMES'" label="卡内次数">
              {{ selectedProduct.totalTimes }} 次
              <span v-if="selectedProduct.giftTimes" class="text-gray-400">
                + 赠 {{ selectedProduct.giftTimes }} 次
              </span>
            </a-descriptions-item>
            <template v-else>
              <a-descriptions-item label="储值本金">
                ¥{{ formatAmount(selectedProduct.baseAmount) }}
              </a-descriptions-item>
              <a-descriptions-item label="赠送金额">
                ¥{{ formatAmount(selectedProduct.giftAmount) }}
              </a-descriptions-item>
            </template>
            <a-descriptions-item label="有效期">
              {{ selectedProduct.validMonths }} 个月
            </a-descriptions-item>
            <a-descriptions-item label="使用范围">
              仅限开卡门店
            </a-descriptions-item>
          </a-descriptions>
          <div class="mt-3 rounded bg-orange-50 p-3 text-xs text-orange-700">
            开卡后卡项内容写入快照，总部后续调价不影响本卡；赠送次数耗卡时优先扣减且不退款。
          </div>
        </template>
        <a-empty v-else description="请选择卡项后查看确认单" />
      </a-card>
    </div>
  </Page>
</template>
