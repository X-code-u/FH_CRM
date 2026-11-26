<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';
import { useRoute } from 'vue-router';

import { Page } from '@vben/common-ui';

import { message, Modal } from 'ant-design-vue';

import {
  createWriteoffApi,
  getPackageDetailApi,
  getPackagePageApi,
  getWriteoffDetailApi,
  getWriteoffPageApi,
  type PackageRow,
  type WriteoffItemRow,
  type WriteoffRow,
} from '#/api/pkg';
import { getStaffPageApi } from '#/api/staff';
import { getStockPageApi } from '#/api/shop';

defineOptions({ name: 'ShopWriteoff' });

interface WriteItem {
  itemType: 'FIXED' | 'OPTIONAL';
  materialId: number;
  materialName: string;
  packageQty: number;
  qty: number;
  selected: boolean;
  stock: number;
  spec?: string;
  unit?: string;
}

// ---------- 核销操作 ----------
const packages = ref<PackageRow[]>([]);
const currentPackageId = ref<number>();
const beautician = ref<string>();
const staffOptions = ref<{ label: string; value: string }[]>([]);
const remark = ref('');
const items = ref<WriteItem[]>([]);
const packageLoading = ref(false);
const submitting = ref(false);
const modalOpen = ref(false);
/** 由预约「去核销」跳转时的预约单 ID，核销成功后回写 */
const presetAppointmentId = ref<number>();

/** 美容师选项：来自人员管理（本店在职美容师） */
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

/** 本店当前库存，按商品 id 建索引 */
const stockMap = ref<Record<number, number>>({});
async function loadStock() {
  const data = await getStockPageApi({ pageNum: 1, pageSize: 200 });
  stockMap.value = Object.fromEntries(
    data.records.map((r) => [r.materialId, Number(r.currentQty ?? 0)]),
  );
}

function currentStock(materialId: number) {
  return stockMap.value[materialId] ?? 0;
}

function openWriteoff() {
  currentPackageId.value = undefined;
  items.value = [];
  beautician.value = undefined;
  remark.value = '';
  modalOpen.value = true;
  loadStaff();
  loadStock();
}

/** 手动新建核销：清理由预约跳转带入的预约单 ID，避免误关联 */
function openManualWriteoff() {
  presetAppointmentId.value = undefined;
  openWriteoff();
}

const packageColumns = [
  { title: '消耗类型', dataIndex: 'itemType', width: 100 },
  { title: '商品', dataIndex: 'materialName' },
  { title: '规格', dataIndex: 'spec', width: 110 },
  { title: '单位', dataIndex: 'unit', width: 70 },
  { title: '套餐数量', dataIndex: 'packageQty', width: 100 },
  { title: '是否选用', dataIndex: 'selected', width: 90 },
  { title: '本次核销数量', dataIndex: 'qty', width: 200 },
  { title: '当前库存', dataIndex: 'stock', width: 110 },
];

async function loadPackages() {
  const data = await getPackagePageApi({ pageNum: 1, pageSize: 100, status: 'ENABLED' });
  packages.value = data.records;
}

async function onPackageChange() {
  items.value = [];
  remark.value = '';
  beautician.value = undefined;
  if (!currentPackageId.value) return;
  packageLoading.value = true;
  try {
    const [detail] = await Promise.all([
      getPackageDetailApi(currentPackageId.value),
      loadStock(),
    ]);
    items.value = detail.items.map((i) => {
      const fixed = i.itemType !== 'OPTIONAL';
      return {
        itemType: fixed ? 'FIXED' : 'OPTIONAL',
        materialId: i.materialId,
        materialName: i.materialName ?? `商品${i.materialId}`,
        spec: i.spec,
        unit: i.unit,
        packageQty: Number(i.qty ?? 0),
        qty: Number(i.qty ?? 0),
        selected: fixed,
        stock: currentStock(i.materialId),
      };
    });
  } finally {
    packageLoading.value = false;
  }
}

/** 实际扣减商品：固定消耗全带，可选按勾选及数量 */
function deductionItems() {
  return items.value
    .filter((i) => i.itemType === 'FIXED' || (i.selected && i.qty > 0))
    .map((i) => ({
      materialId: i.materialId,
      qty: Number(i.qty),
    }));
}

/** 本次核销数量加减（最小 0.01） */
function stepQty(record: WriteItem, delta: number) {
  record.qty = Math.max(0.01, Number(record.qty ?? 0) + delta);
}

function confirmWriteoff() {
  if (!currentPackageId.value) {
    message.warning('请先选择套餐');
    return;
  }
  if (!beautician.value) {
    message.warning('请选择美容师');
    return;
  }
  const list = deductionItems();
  const summary = items.value
    .filter((i) => i.itemType === 'FIXED' || (i.selected && i.qty > 0))
    .map((i) => `${i.materialName} × ${Number(i.qty)}${i.unit ?? ''}`)
    .join('、');
  Modal.confirm({
    title: '确认核销',
    content: list.length
      ? `核销后将自动扣减库存：${summary}`
      : '该套餐未绑定商品，确认仅记录一次核销？',
    okText: '确认核销',
    cancelText: '取消',
    onOk: async () => {
      submitting.value = true;
      try {
        await createWriteoffApi({
          appointmentId: presetAppointmentId.value,
          packageId: currentPackageId.value!,
          requestNo: `HX-${currentPackageId.value}-${Date.now()}`,
          beautician: beautician.value || undefined,
          remark: remark.value || undefined,
          items: list,
        });
        message.success(
          presetAppointmentId.value
            ? '核销成功，库存已扣减，并已回写预约单'
            : '核销成功，库存已扣减',
        );
        modalOpen.value = false;
        currentPackageId.value = undefined;
        items.value = [];
        beautician.value = undefined;
        remark.value = '';
        presetAppointmentId.value = undefined;
        loadRecords();
      } finally {
        submitting.value = false;
      }
    },
  });
}

// ---------- 核销记录 ----------
const records = ref<WriteoffRow[]>([]);
const total = ref(0);
const recordLoading = ref(false);
const recordQuery = reactive({ pageNum: 1, pageSize: 10, packageName: '' });

const recordColumns = [
  { title: '核销单号', dataIndex: 'writeoffNo', width: 170 },
  { title: '套餐', dataIndex: 'packageName' },
  { title: '门店', dataIndex: 'storeName', width: 200 },
  { title: '美容师', dataIndex: 'beautician', width: 100 },
  { title: '商品种类', dataIndex: 'itemCount', width: 100 },
  { title: '扣减总量', dataIndex: 'totalQty', width: 100 },
  { title: '备注', dataIndex: 'remark' },
  { title: '核销时间', dataIndex: 'createdAt', width: 160 },
  { title: '操作', dataIndex: 'action', width: 90, fixed: 'right' as const },
];

// ---------- 核销详情 ----------
const detailOpen = ref(false);
const detailLoading = ref(false);
const detail = ref<null | { items: WriteoffItemRow[]; writeoff: WriteoffRow }>(null);
const detailRow = ref<null | WriteoffRow>(null);

const detailItemColumns = [
  { title: '商品', dataIndex: 'materialName' },
  { title: '规格', dataIndex: 'spec', width: 130 },
  { title: '消耗类型', dataIndex: 'itemType', width: 110 },
  { title: '核销数量', dataIndex: 'qty', width: 110 },
];

async function viewDetail(record: WriteoffRow) {
  detailOpen.value = true;
  detailLoading.value = true;
  detail.value = null;
  detailRow.value = record;
  try {
    detail.value = await getWriteoffDetailApi(record.id);
  } finally {
    detailLoading.value = false;
  }
}

async function loadRecords() {
  recordLoading.value = true;
  try {
    const data = await getWriteoffPageApi({
      ...recordQuery,
      packageName: recordQuery.packageName || undefined,
    });
    records.value = data.records;
    total.value = data.total;
  } finally {
    recordLoading.value = false;
  }
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

onMounted(async () => {
  const route = useRoute();
  await Promise.all([loadPackages(), loadStaff()]);
  loadRecords();
  const presetPackageId = Number(route.query.packageId);
  presetAppointmentId.value = Number(route.query.appointmentId) || undefined;
  if (presetPackageId && packages.value.some((p) => p.id === presetPackageId)) {
    openWriteoff();
    currentPackageId.value = presetPackageId;
    await onPackageChange();
    const presetBeautician = String(route.query.beautician ?? '');
    if (presetBeautician && staffOptions.value.some((s) => s.value === presetBeautician)) {
      beautician.value = presetBeautician;
    }
  }
});
</script>

<template>
  <Page title="核销管理" description="选择套餐核销，固定消耗商品自动扣减，可选商品可勾选并调整数量">
    <template #extra>
      <a-button type="primary" @click="openManualWriteoff">新建核销</a-button>
    </template>

    <a-modal
      v-model:open="modalOpen"
      title="新建核销"
      width="1080px"
      :mask-closable="false"
    >
      <a-alert
        v-if="presetAppointmentId"
        class="mb-3"
        type="info"
        show-icon
        message="本次核销由预约单发起，核销成功后会自动回写预约记录"
      />
      <a-form layout="inline" class="mb-3">
        <a-form-item label="选择套餐" required>
          <a-select
            v-model:value="currentPackageId"
            show-search
            option-filter-prop="label"
            placeholder="请选择启用中的套餐"
            style="width: 280px"
            :options="
              packages.map((p) => ({
                label: `${p.packageName}（${p.durationMinutes}分钟 / ¥${Number(p.price).toFixed(2)}）`,
                value: p.id,
              }))
            "
            @change="onPackageChange"
          />
        </a-form-item>
        <a-form-item label="美容师" required>
          <a-select
            v-model:value="beautician"
            show-search
            allow-clear
            placeholder="请选择本店美容师"
            style="width: 160px"
            :options="staffOptions"
          />
        </a-form-item>
        <a-form-item label="备注">
          <a-input v-model:value="remark" placeholder="选填，如客户姓名/单号" style="width: 200px" />
        </a-form-item>
      </a-form>

      <a-table
        :columns="packageColumns"
        :data-source="items"
        :loading="packageLoading"
        row-key="materialId"
        size="small"
        :pagination="false"
        :locale="{ emptyText: '请选择套餐，系统自动带出套餐商品' }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'itemType'">
            <a-tag :color="record.itemType === 'FIXED' ? 'blue' : 'orange'">
              {{ record.itemType === 'FIXED' ? '固定消耗' : '可选' }}
            </a-tag>
          </template>
          <template v-else-if="column.dataIndex === 'spec'">
            {{ record.spec || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'unit'">
            {{ record.unit || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'selected'">
            <a-checkbox
              v-model:checked="record.selected"
              :disabled="record.itemType === 'FIXED'"
            />
          </template>
          <template v-else-if="column.dataIndex === 'qty'">
            <div class="qty-stepper">
              <a-button
                size="small"
                :disabled="!record.selected"
                @click="stepQty(record, -1)"
              >
                −
              </a-button>
              <a-input-number
                v-model:value="record.qty"
                :min="0.01"
                :controls="false"
                :disabled="!record.selected"
                class="qty-input"
              />
              <a-button
                size="small"
                :disabled="!record.selected"
                @click="stepQty(record, 1)"
              >
                +
              </a-button>
            </div>
          </template>
          <template v-else-if="column.dataIndex === 'stock'">
            <span
              :class="
                record.qty > record.stock ? 'text-red-500 font-medium' : 'text-gray-600'
              "
            >
              {{ record.stock }}
            </span>
            <span class="ml-1 text-xs text-gray-400">{{ record.unit || '' }}</span>
          </template>
        </template>
      </a-table>

      <template #footer>
        <a-button @click="modalOpen = false">取消</a-button>
        <a-button
          type="primary"
          :disabled="!currentPackageId"
          :loading="submitting"
          @click="confirmWriteoff"
        >
          确认核销
        </a-button>
      </template>
    </a-modal>

    <a-card title="核销记录" :bordered="false">
      <a-form layout="inline" class="mb-3">
        <a-form-item label="套餐名称">
          <a-input
            v-model:value="recordQuery.packageName"
            allow-clear
            placeholder="模糊搜索"
            @press-enter="() => { recordQuery.pageNum = 1; loadRecords(); }"
          />
        </a-form-item>
        <a-form-item>
          <a-button @click="() => { recordQuery.pageNum = 1; loadRecords(); }">查询</a-button>
        </a-form-item>
      </a-form>
      <a-table
        :columns="recordColumns"
        :data-source="records"
        :loading="recordLoading"
        row-key="id"
        size="middle"
        :pagination="{
          current: recordQuery.pageNum,
          pageSize: recordQuery.pageSize,
          total,
          showTotal: (t: number) => `共 ${t} 条`,
        }"
        @change="(p: any) => { recordQuery.pageNum = p.current; loadRecords(); }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'totalQty'">
            {{ Number(record.totalQty ?? 0) }}
          </template>
          <template v-else-if="column.dataIndex === 'beautician'">
            {{ record.beautician || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'remark'">
            {{ record.remark || '—' }}
          </template>
          <template v-else-if="column.dataIndex === 'createdAt'">
            {{ formatTime(record.createdAt) }}
          </template>
          <template v-else-if="column.dataIndex === 'action'">
            <a-button type="link" size="small" @click="viewDetail(record)">查看</a-button>
          </template>
        </template>
      </a-table>
    </a-card>

    <a-drawer
      v-model:open="detailOpen"
      title="核销详情"
      width="720"
      destroy-on-close
    >
      <a-spin :spinning="detailLoading">
        <template v-if="detail">
          <a-descriptions :column="2" size="small" bordered>
            <a-descriptions-item label="核销单号" :span="2">
              {{ detail.writeoff.writeoffNo }}
            </a-descriptions-item>
            <a-descriptions-item label="套餐">
              {{ detail.writeoff.packageName }}
            </a-descriptions-item>
            <a-descriptions-item label="美容师">
              {{ detail.writeoff.beautician || '—' }}
            </a-descriptions-item>
            <a-descriptions-item label="门店">
              {{ detailRow?.storeName || '—' }}
            </a-descriptions-item>
            <a-descriptions-item label="核销时间">
              {{ formatTime(detail.writeoff.createdAt ?? detailRow?.createdAt) }}
            </a-descriptions-item>
            <a-descriptions-item label="套餐金额">
              ¥{{ Number(detail.writeoff.packagePrice ?? 0).toFixed(2) }}
            </a-descriptions-item>
            <a-descriptions-item label="扣减总量">
              {{ Number(detailRow?.totalQty ?? 0) }}
            </a-descriptions-item>
            <a-descriptions-item label="备注" :span="2">
              {{ detail.writeoff.remark || '—' }}
            </a-descriptions-item>
          </a-descriptions>

          <div class="mt-4 mb-2 font-medium">核销商品明细</div>
          <a-table
            :columns="detailItemColumns"
            :data-source="detail.items"
            row-key="materialId"
            size="small"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'itemType'">
                <a-tag :color="record.itemType === 'FIXED' ? 'blue' : 'orange'">
                  {{ record.itemType === 'FIXED' ? '固定消耗' : '可选' }}
                </a-tag>
              </template>
              <template v-else-if="column.dataIndex === 'spec'">
                {{ record.spec || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'qty'">
                {{ Number(record.qty) }}
                <span class="ml-1 text-xs text-gray-400">{{ record.unit || '' }}</span>
              </template>
            </template>
          </a-table>
        </template>
      </a-spin>
    </a-drawer>
  </Page>
</template>

<style scoped>
.qty-stepper {
  display: flex;
  align-items: center;
  gap: 6px;
}

.qty-input {
  width: 72px;
}
</style>
