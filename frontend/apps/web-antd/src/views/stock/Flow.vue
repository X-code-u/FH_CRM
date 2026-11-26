<script lang="ts" setup>
import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';

import {
  getWriteoffDetailApi,
  getWriteoffPageApi,
  type WriteoffItemRow,
  type WriteoffRow,
} from '#/api/pkg';
import { getStockFlowPageApi, type StockFlowItem } from '#/api/shop';

defineOptions({ name: 'StockFlow' });

const activeTab = ref('writeoff');

// ---------- 套餐核销（按核销单展开） ----------
const wLoading = ref(false);
const writeoffs = ref<WriteoffRow[]>([]);
const wTotal = ref(0);
const wQuery = reactive({ pageNum: 1, pageSize: 10, packageName: '' });
const expandedKeys = ref<number[]>([]);
const detailMap = reactive<Record<number, WriteoffItemRow[]>>({});

const writeoffColumns = [
  { title: '核销单号', dataIndex: 'writeoffNo', width: 190 },
  { title: '套餐', dataIndex: 'packageName' },
  { title: '美容师', dataIndex: 'beautician', width: 110 },
  { title: '门店', dataIndex: 'storeName' },
  { title: '商品种类', dataIndex: 'itemCount', width: 100 },
  { title: '扣减数量', dataIndex: 'totalQty', width: 110 },
  { title: '核销时间', dataIndex: 'createdAt', width: 160 },
];

const itemColumns = [
  { title: '商品', dataIndex: 'materialName' },
  { title: '规格', dataIndex: 'spec', width: 140 },
  { title: '消耗类型', dataIndex: 'itemType', width: 120 },
  { title: '核销数量', dataIndex: 'qty', width: 120 },
];

async function loadWriteoffs() {
  wLoading.value = true;
  try {
    const data = await getWriteoffPageApi({
      pageNum: wQuery.pageNum,
      pageSize: wQuery.pageSize,
      packageName: wQuery.packageName || undefined,
    });
    writeoffs.value = data.records;
    wTotal.value = data.total;
    expandedKeys.value = [];
  } finally {
    wLoading.value = false;
  }
}

async function onExpand(expanded: boolean, record: WriteoffRow) {
  if (!expanded) {
    expandedKeys.value = expandedKeys.value.filter((id) => id !== record.id);
    return;
  }
  expandedKeys.value = [...expandedKeys.value, record.id];
  if (!detailMap[record.id]) {
    const detail = await getWriteoffDetailApi(record.id);
    detailMap[record.id] = detail.items;
  }
}

// ---------- 采购入库 ----------
const fLoading = ref(false);
const flows = ref<StockFlowItem[]>([]);
const fTotal = ref(0);
const fQuery = reactive({ pageNum: 1, pageSize: 10, materialName: '' });

const flowColumns = [
  { title: '采购单号', dataIndex: 'relateNo', width: 190 },
  { title: '门店', dataIndex: 'storeName' },
  { title: '商品', dataIndex: 'materialName' },
  { title: '规格', dataIndex: 'spec', width: 120 },
  { title: '入库数量', dataIndex: 'qty', width: 120 },
  { title: '入库时间', dataIndex: 'createdAt', width: 160 },
];

async function loadFlows() {
  fLoading.value = true;
  try {
    const data = await getStockFlowPageApi({
      pageNum: fQuery.pageNum,
      pageSize: fQuery.pageSize,
      flowType: 'SALE_IN',
      materialName: fQuery.materialName || undefined,
    });
    flows.value = data.records;
    fTotal.value = data.total;
  } finally {
    fLoading.value = false;
  }
}

function formatTime(value?: string) {
  return value ? value.replace('T', ' ').slice(0, 16) : '—';
}

onMounted(loadWriteoffs);
</script>

<template>
  <Page title="出入库流水" description="按套餐查看核销出库明细，以及采购入库记录">
    <a-card :bordered="false">
      <a-tabs v-model:active-key="activeTab" @change="activeTab === 'saleIn' && loadFlows()">
        <a-tab-pane key="writeoff" tab="套餐核销">
          <a-form layout="inline" class="mb-3">
            <a-form-item label="套餐">
              <a-input
                v-model:value="wQuery.packageName"
                allow-clear
                placeholder="套餐名称"
                @press-enter="() => { wQuery.pageNum = 1; loadWriteoffs(); }"
              />
            </a-form-item>
            <a-form-item>
              <a-button type="primary" @click="() => { wQuery.pageNum = 1; loadWriteoffs(); }">
                查询
              </a-button>
            </a-form-item>
          </a-form>

          <a-table
            :columns="writeoffColumns"
            :data-source="writeoffs"
            :loading="wLoading"
            row-key="id"
            size="middle"
            :expanded-row-keys="expandedKeys"
            :pagination="{
              current: wQuery.pageNum,
              pageSize: wQuery.pageSize,
              total: wTotal,
              showTotal: (t: number) => `共 ${t} 条`,
            }"
            @expand="onExpand"
            @change="(p: any) => { wQuery.pageNum = p.current; loadWriteoffs(); }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'beautician'">
                {{ record.beautician || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'totalQty'">
                <span class="text-orange-600">-{{ Number(record.totalQty ?? 0) }}</span>
              </template>
              <template v-else-if="column.dataIndex === 'createdAt'">
                {{ formatTime(record.createdAt) }}
              </template>
            </template>

            <template #expandedRowRender="{ record }">
              <a-table
                :columns="itemColumns"
                :data-source="detailMap[record.id] ?? []"
                :pagination="false"
                size="small"
                row-key="materialId"
              >
                <template #bodyCell="{ column, record: item }">
                  <template v-if="column.dataIndex === 'itemType'">
                    <a-tag :color="item.itemType === 'FIXED' ? 'blue' : 'orange'">
                      {{ item.itemType === 'FIXED' ? '固定消耗' : '可选' }}
                    </a-tag>
                  </template>
                  <template v-else-if="column.dataIndex === 'spec'">
                    {{ item.spec || '—' }}
                  </template>
                  <template v-else-if="column.dataIndex === 'qty'">
                    <span class="text-orange-600">-{{ Number(item.qty) }}</span>
                    <span class="ml-1 text-xs text-gray-400">{{ item.unit || '' }}</span>
                  </template>
                </template>
              </a-table>
            </template>
          </a-table>
        </a-tab-pane>

        <a-tab-pane key="saleIn" tab="采购入库">
          <a-form layout="inline" class="mb-3">
            <a-form-item label="商品">
              <a-input
                v-model:value="fQuery.materialName"
                allow-clear
                placeholder="商品名称"
                @press-enter="() => { fQuery.pageNum = 1; loadFlows(); }"
              />
            </a-form-item>
            <a-form-item>
              <a-button type="primary" @click="() => { fQuery.pageNum = 1; loadFlows(); }">
                查询
              </a-button>
            </a-form-item>
          </a-form>

          <a-table
            :columns="flowColumns"
            :data-source="flows"
            :loading="fLoading"
            row-key="id"
            size="middle"
            :pagination="{
              current: fQuery.pageNum,
              pageSize: fQuery.pageSize,
              total: fTotal,
              showTotal: (t: number) => `共 ${t} 条`,
            }"
            @change="(p: any) => { fQuery.pageNum = p.current; loadFlows(); }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'relateNo'">
                {{ record.relateNo || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'spec'">
                {{ record.spec || '—' }}
              </template>
              <template v-else-if="column.dataIndex === 'qty'">
                <span class="text-blue-600">+{{ Number(record.qty) }}</span>
                <span class="ml-1 text-xs text-gray-400">{{ record.unit || '' }}</span>
              </template>
              <template v-else-if="column.dataIndex === 'createdAt'">
                {{ formatTime(record.createdAt) }}
              </template>
            </template>
          </a-table>
        </a-tab-pane>
      </a-tabs>
    </a-card>
  </Page>
</template>
