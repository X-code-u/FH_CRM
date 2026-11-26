<script lang="ts" setup>
import type { BusinessHourRow, RoomRow } from '#/api/appointment';

import { onMounted, reactive, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import {
  changeRoomStatusApi,
  createRoomApi,
  getBusinessHoursApi,
  getRoomListApi,
  saveBusinessHoursApi,
  updateRoomApi,
} from '#/api/appointment';
import { getStorePageApi, type StoreItem } from '#/api/org';

defineOptions({ name: 'ShopAppointmentResource' });

const WEEK_LABELS = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];

const stores = ref<StoreItem[]>([]);
const userStore = useUserStore();
const storeId = ref<number>();
const hours = ref<BusinessHourRow[]>([]);
const rooms = ref<RoomRow[]>([]);
const loading = ref(false);
const savingHours = ref(false);

async function loadStores() {
  if (userStore.userInfo?.roles?.includes('STORE_OP')) {
    return;
  }
  const data = await getStorePageApi({ pageNum: 1, pageSize: 200 });
  stores.value = data.records;
  if (!storeId.value && data.records.length > 0) {
    storeId.value = data.records[0]!.id;
  }
}

async function load() {
  loading.value = true;
  try {
    const [hourData, roomData] = await Promise.all([
      getBusinessHoursApi({ storeId: storeId.value }),
      getRoomListApi({ storeId: storeId.value }),
    ]);
    hours.value = hourData.map((h) => ({
      ...h,
      openTime: h.openTime?.slice(0, 5),
      closeTime: h.closeTime?.slice(0, 5),
    }));
    rooms.value = roomData;
  } finally {
    loading.value = false;
  }
}

async function saveHours() {
  savingHours.value = true;
  try {
    await saveBusinessHoursApi({ storeId: storeId.value, hours: hours.value });
    message.success('营业时间已保存');
    await load();
  } finally {
    savingHours.value = false;
  }
}

// ---------- 房间/床位 ----------
const roomColumns = [
  { title: '名称', dataIndex: 'roomName' },
  { title: '类型', dataIndex: 'roomType', width: 100 },
  { title: '排序', dataIndex: 'sortNo', width: 90 },
  { title: '状态', dataIndex: 'status', width: 100 },
  { title: '操作', dataIndex: 'action', width: 180 },
];

const roomOpen = ref(false);
const editingRoomId = ref<number>();
const savingRoom = ref(false);
const roomForm = reactive({ roomName: '', roomType: 'ROOM', sortNo: 0 });

function openRoom(row?: RoomRow) {
  editingRoomId.value = row?.id;
  roomForm.roomName = row?.roomName ?? '';
  roomForm.roomType = row?.roomType ?? 'ROOM';
  roomForm.sortNo = row?.sortNo ?? 0;
  roomOpen.value = true;
}

async function submitRoom() {
  if (!roomForm.roomName.trim()) {
    message.warning('请填写房间/床位名称');
    return;
  }
  savingRoom.value = true;
  try {
    const payload = { ...roomForm, storeId: storeId.value };
    if (editingRoomId.value) {
      await updateRoomApi(editingRoomId.value, payload);
      message.success('已更新');
    } else {
      await createRoomApi(payload);
      message.success('已新增');
    }
    roomOpen.value = false;
    await load();
  } finally {
    savingRoom.value = false;
  }
}

async function toggleRoom(row: RoomRow) {
  await changeRoomStatusApi(row.id, row.status !== 'ENABLED');
  await load();
}

onMounted(async () => {
  await loadStores();
  await load();
});
</script>

<template>
  <Page title="资源设置" description="维护门店营业时间与可预约的房间/床位">
    <a-card :bordered="false">
      <a-select
        v-if="stores.length"
        v-model:value="storeId"
        style="width: 240px"
        :options="stores.map((s) => ({ label: s.name, value: s.id }))"
        @change="load"
      />
    </a-card>

    <a-row :gutter="16" class="mt-3">
      <a-col :xs="24" :lg="12">
        <a-card title="营业时间" :bordered="false" :loading="loading">
          <a-table
            :columns="[
              { title: '星期', dataIndex: 'weekday', width: 90 },
              { title: '状态', dataIndex: 'closed', width: 90 },
              { title: '营业时间', dataIndex: 'time' },
            ]"
            :data-source="hours"
            :pagination="false"
            row-key="weekday"
            size="small"
          >
            <template #bodyCell="{ column, record, index }">
              <template v-if="column.dataIndex === 'weekday'">
                {{ WEEK_LABELS[record.weekday - 1] }}
              </template>
              <template v-else-if="column.dataIndex === 'closed'">
                <a-switch v-model:checked="record.closed" checked-children="休息" un-checked-children="营业" />
              </template>
              <template v-else-if="column.dataIndex === 'time'">
                <div class="flex items-center gap-1">
                  <a-time-picker
                    v-model:value="hours[index]!.openTime"
                    format="HH:mm"
                    value-format="HH:mm"
                    :minute-step="15"
                    :disabled="record.closed"
                    size="small"
                  />
                  <span>至</span>
                  <a-time-picker
                    v-model:value="hours[index]!.closeTime"
                    format="HH:mm"
                    value-format="HH:mm"
                    :minute-step="15"
                    :disabled="record.closed"
                    size="small"
                  />
                </div>
              </template>
            </template>
          </a-table>
          <div class="mt-3 text-right">
            <a-button type="primary" :loading="savingHours" @click="saveHours">保存营业时间</a-button>
          </div>
        </a-card>
      </a-col>

      <a-col :xs="24" :lg="12">
        <a-card title="房间 / 床位" :bordered="false" :loading="loading">
          <template #extra>
            <a-button type="primary" size="small" @click="openRoom()">新增</a-button>
          </template>
          <a-table
            :columns="roomColumns"
            :data-source="rooms"
            :pagination="false"
            row-key="id"
            size="small"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'roomType'">
                {{ record.roomType === 'BED' ? '床位' : '房间' }}
              </template>
              <template v-else-if="column.dataIndex === 'status'">
                <a-tag :color="record.status === 'ENABLED' ? 'green' : 'default'">
                  {{ record.status === 'ENABLED' ? '启用' : '停用' }}
                </a-tag>
              </template>
              <template v-else-if="column.dataIndex === 'action'">
                <a-button type="link" size="small" @click="openRoom(record)">编辑</a-button>
                <a-button type="link" size="small" @click="toggleRoom(record)">
                  {{ record.status === 'ENABLED' ? '停用' : '启用' }}
                </a-button>
              </template>
            </template>
          </a-table>
        </a-card>
      </a-col>
    </a-row>

    <a-modal
      v-model:open="roomOpen"
      :title="editingRoomId ? '编辑房间/床位' : '新增房间/床位'"
      :confirm-loading="savingRoom"
      @ok="submitRoom"
    >
      <a-form layout="vertical">
        <a-form-item label="名称" required>
          <a-input v-model:value="roomForm.roomName" placeholder="如 房间1 / 2号床位" />
        </a-form-item>
        <a-form-item label="类型">
          <a-select
            v-model:value="roomForm.roomType"
            :options="[
              { label: '房间', value: 'ROOM' },
              { label: '床位', value: 'BED' },
            ]"
          />
        </a-form-item>
        <a-form-item label="排序">
          <a-input-number v-model:value="roomForm.sortNo" :min="0" style="width: 100%" />
        </a-form-item>
      </a-form>
    </a-modal>
  </Page>
</template>
