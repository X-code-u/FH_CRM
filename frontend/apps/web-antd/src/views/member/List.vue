<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import { message } from 'ant-design-vue';

import {
  createMemberApi,
  getMemberPageApi,
  updateMemberApi,
  type MemberRow,
} from '#/api/member';
import { getStaffPageApi } from '#/api/staff';

defineOptions({ name: 'MemberList' });

const loading = ref(false);
const rows = ref<MemberRow[]>([]);
const total = ref(0);
const query = reactive({ pageNum: 1, pageSize: 10, keyword: '' });
const staffOptions = ref<{ label: string; value: string }[]>([]);

const columns = [
  { title: '会员编号', dataIndex: 'memberNo', width: 130 },
  { title: '姓名', dataIndex: 'name', width: 110 },
  { title: '手机号', dataIndex: 'phone', width: 130 },
  { title: '归属门店', dataIndex: 'storeName' },
  { title: '来源', dataIndex: 'source', width: 110 },
  { title: '归属美容师', dataIndex: 'beautician', width: 110 },
  { title: '会员卡', dataIndex: 'cardCount', width: 90 },
  { title: '建档时间', dataIndex: 'createdAt', width: 160 },
  { title: '操作', dataIndex: 'action', width: 90, fixed: 'right' as const },
];

const modalOpen = ref(false);
const submitting = ref(false);
const editId = ref<number>();
const form = reactive({
  name: '',
  phone: '',
  gender: 'FEMALE',
  birthday: undefined as string | undefined,
  source: undefined as string | undefined,
  beautician: undefined as string | undefined,
  remark: '',
});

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
    const data = await getMemberPageApi({
      ...query,
      keyword: query.keyword || undefined,
    });
    rows.value = data.records;
    total.value = data.total;
  } finally {
    loading.value = false;
  }
}

function resetForm() {
  Object.assign(form, {
    name: '',
    phone: '',
    gender: 'FEMALE',
    birthday: undefined,
    source: undefined,
    beautician: undefined,
    remark: '',
  });
}

function openCreate() {
  editId.value = undefined;
  resetForm();
  modalOpen.value = true;
}

function openEdit(row: MemberRow) {
  editId.value = row.id;
  Object.assign(form, {
    name: row.name,
    phone: row.phone,
    gender: row.gender ?? 'FEMALE',
    birthday: row.birthday,
    source: row.source,
    beautician: row.beautician,
    remark: row.remark ?? '',
  });
  modalOpen.value = true;
}

async function submit() {
  if (!form.name.trim()) {
    message.warning('请填写会员姓名');
    return;
  }
  if (!/^1[3-9]\d{9}$/.test(form.phone.trim())) {
    message.warning('请填写正确的 11 位手机号');
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      ...form,
      name: form.name.trim(),
      phone: form.phone.trim(),
      birthday: form.birthday || undefined,
      source: form.source || undefined,
      beautician: form.beautician || undefined,
      remark: form.remark || undefined,
    };
    if (editId.value) {
      await updateMemberApi(editId.value, payload);
      message.success('会员信息已更新');
    } else {
      await createMemberApi(payload);
      message.success('会员建档成功');
    }
    modalOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

onMounted(async () => {
  await loadStaff();
  load();
});
</script>

<template>
  <Page
    title="会员档案"
    description="会员按手机号全品牌唯一建档，开卡收银时可直接选择已有会员"
  >
    <template #extra>
      <a-button type="primary" @click="openCreate">新增会员</a-button>
    </template>

    <a-card :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="关键词">
          <a-input
            v-model:value="query.keyword"
            allow-clear
            placeholder="姓名 / 手机号 / 会员编号"
            style="width: 240px"
            @press-enter="() => { query.pageNum = 1; load(); }"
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
          <template v-if="column.dataIndex === 'storeName'">
            {{ record.storeName || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'source'">
            {{ record.source || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'beautician'">
            {{ record.beautician || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'cardCount'">
            <a-tag :color="record.cardCount ? 'orange' : 'default'">
              {{ record.cardCount ?? 0 }} 张
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.dataIndex === 'action'">
            <a-button type="link" size="small" @click="openEdit(record)">
              编辑
            </a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-modal
      v-model:open="modalOpen"
      :title="editId ? '编辑会员' : '新增会员'"
      width="640px"
      :mask-closable="false"
    >
      <a-form layout="vertical">
        <div class="grid grid-cols-2 gap-x-4">
          <a-form-item label="会员姓名" required>
            <a-input v-model:value="form.name" placeholder="请填写真实姓名" />
          </a-form-item>
          <a-form-item label="手机号" required>
            <a-input
              v-model:value="form.phone"
              :disabled="!!editId"
              placeholder="11 位手机号（全品牌唯一）"
            />
          </a-form-item>
          <a-form-item label="性别">
            <a-select
              v-model:value="form.gender"
              :options="[
                { label: '女', value: 'FEMALE' },
                { label: '男', value: 'MALE' },
                { label: '保密', value: 'UNKNOWN' },
              ]"
            />
          </a-form-item>
          <a-form-item label="生日">
            <a-date-picker
              v-model:value="form.birthday"
              value-format="YYYY-MM-DD"
              style="width: 100%"
            />
          </a-form-item>
          <a-form-item label="来源渠道">
            <a-select
              v-model:value="form.source"
              allow-clear
              :options="[
                { label: '自然进店', value: '自然进店' },
                { label: '老客转介绍', value: '老客转介绍' },
                { label: '线上渠道', value: '线上渠道' },
                { label: '活动引流', value: '活动引流' },
                { label: '其他', value: '其他' },
              ]"
            />
          </a-form-item>
          <a-form-item label="归属美容师">
            <a-select
              v-model:value="form.beautician"
              allow-clear
              show-search
              placeholder="选填"
              :options="staffOptions"
            />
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
