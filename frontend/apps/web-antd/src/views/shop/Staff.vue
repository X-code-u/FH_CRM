<script lang="ts" setup>
import { computed, onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import { getStorePageApi } from '#/api/org';
import {
  changeStaffStatusApi,
  createStaffApi,
  getStaffPageApi,
  type StaffRow,
  updateStaffApi,
} from '#/api/staff';

defineOptions({ name: 'ShopStaff' });

const userStore = useUserStore();
const isFranchisee = computed(() =>
  (userStore.userInfo?.roles ?? []).includes('FRANCHISEE_ADMIN'),
);

const loading = ref(false);
const records = ref<StaffRow[]>([]);
const total = ref(0);
const query = reactive({
  pageNum: 1,
  pageSize: 10,
  keyword: '',
  roleType: undefined as string | undefined,
});

const storeOptions = ref<{ label: string; value: number }[]>([]);

const columns = [
  { title: '姓名', dataIndex: 'staffName', width: 140 },
  { title: '角色', dataIndex: 'roleType', width: 110 },
  { title: '手机号', dataIndex: 'phone', width: 150 },
  { title: '门店', dataIndex: 'storeName' },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '创建时间', dataIndex: 'createdAt', width: 160 },
  { title: '操作', dataIndex: 'action', width: 150 },
];

async function load() {
  loading.value = true;
  try {
    const data = await getStaffPageApi({
      pageNum: query.pageNum,
      pageSize: query.pageSize,
      keyword: query.keyword || undefined,
      roleType: query.roleType,
    });
    records.value = data.records;
    total.value = data.total;
  } finally {
    loading.value = false;
  }
}

// ---------- 新增 / 编辑 ----------
const modalOpen = ref(false);
const submitting = ref(false);
const editingId = ref<number>();
const formStoreId = ref<number>();
const form = reactive({
  staffName: '',
  roleType: 'BEAUTICIAN' as 'BEAUTICIAN' | 'MANAGER',
  phone: '',
});

function openCreate() {
  editingId.value = undefined;
  form.staffName = '';
  form.roleType = 'BEAUTICIAN';
  form.phone = '';
  formStoreId.value = storeOptions.value[0]?.value;
  modalOpen.value = true;
}

function openEdit(row: StaffRow) {
  editingId.value = row.id;
  form.staffName = row.staffName;
  form.roleType = row.roleType;
  form.phone = row.phone ?? '';
  formStoreId.value = row.storeId;
  modalOpen.value = true;
}

async function submit() {
  if (!form.staffName.trim()) {
    message.warning('请填写人员姓名');
    return;
  }
  if (isFranchisee.value && !formStoreId.value) {
    message.warning('请选择门店');
    return;
  }
  submitting.value = true;
  try {
    const payload = {
      staffName: form.staffName.trim(),
      roleType: form.roleType,
      phone: form.phone || undefined,
      storeId: isFranchisee.value ? formStoreId.value : undefined,
    };
    if (editingId.value) {
      await updateStaffApi(editingId.value, payload);
      message.success('已保存');
    } else {
      await createStaffApi(payload);
      message.success('已新增');
    }
    modalOpen.value = false;
    load();
  } finally {
    submitting.value = false;
  }
}

async function toggleStatus(row: StaffRow) {
  const enabled = row.status !== 'ENABLED';
  await changeStaffStatusApi(row.id, enabled);
  message.success(enabled ? '已启用' : '已停用');
  load();
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

onMounted(async () => {
  load();
  if (isFranchisee.value) {
    const data = await getStorePageApi({ pageNum: 1, pageSize: 100 });
    storeOptions.value = data.records.map((s) => ({
      label: s.name,
      value: s.id,
    }));
  }
});
</script>

<template>
  <Page title="人员管理" description="管理门店店长与美容师，用于核销服务与业绩统计">
    <template #extra>
      <a-button type="primary" @click="openCreate">新增人员</a-button>
    </template>

    <a-card :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="姓名/手机">
          <a-input
            v-model:value="query.keyword"
            allow-clear
            placeholder="模糊搜索"
            @press-enter="() => { query.pageNum = 1; load(); }"
          />
        </a-form-item>
        <a-form-item label="角色">
          <a-select
            v-model:value="query.roleType"
            allow-clear
            placeholder="全部"
            style="width: 140px"
            :options="[
              { label: '店长', value: 'MANAGER' },
              { label: '美容师', value: 'BEAUTICIAN' },
            ]"
            @change="() => { query.pageNum = 1; load(); }"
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
        :data-source="records"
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
          <template v-if="column.dataIndex === 'roleType'">
            <a-tag :color="record.roleType === 'MANAGER' ? 'gold' : 'blue'">
              {{ record.roleType === 'MANAGER' ? '店长' : '美容师' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'phone'">
            {{ record.phone || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <a-tag :color="record.status === 'ENABLED' ? 'green' : 'default'">
              {{ record.status === 'ENABLED' ? '在职' : '停用' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'createdAt'">
            {{ formatTime(record.createdAt) }}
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
      :title="editingId ? '编辑人员' : '新增人员'"
      width="480px"
      :confirm-loading="submitting"
      :mask-closable="false"
      @ok="submit"
    >
      <a-form layout="vertical">
        <a-form-item v-if="isFranchisee" label="所属门店" required>
          <a-select
            v-model:value="formStoreId"
            show-search
            option-filter-prop="label"
            placeholder="请选择门店"
            :options="storeOptions"
          />
        </a-form-item>
        <a-form-item label="姓名" required>
          <a-input v-model:value="form.staffName" placeholder="如：美容师A" :maxlength="16" />
        </a-form-item>
        <a-form-item label="角色" required>
          <a-radio-group v-model:value="form.roleType">
            <a-radio-button value="MANAGER">店长</a-radio-button>
            <a-radio-button value="BEAUTICIAN">美容师</a-radio-button>
          </a-radio-group>
        </a-form-item>
        <a-form-item label="手机号">
          <a-input v-model:value="form.phone" placeholder="选填" :maxlength="20" />
        </a-form-item>
      </a-form>
    </a-modal>
  </Page>
</template>
