<script lang="ts" setup>
import type { ScheduleRow } from '#/api/appointment';

import { computed, onMounted, ref } from 'vue';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import {
  getStaffScheduleApi,
  saveStaffScheduleApi,
} from '#/api/appointment';
import { getStorePageApi, type StoreItem } from '#/api/org';
import { getStaffPageApi, type StaffRow } from '#/api/staff';

defineOptions({ name: 'ShopAppointmentSchedule' });

const loading = ref(false);
const saving = ref(false);
const userStore = useUserStore();
const staff = ref<StaffRow[]>([]);
const schedules = ref<ScheduleRow[]>([]);
const stores = ref<StoreItem[]>([]);
const storeId = ref<number>();
const baseDate = ref(today());

function today() {
  return fmtDate(new Date());
}
function pad(n: number) {
  return String(n).padStart(2, '0');
}
function fmtDate(d: Date) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

const weekDays = computed(() => {
  const base = new Date(`${baseDate.value}T00:00:00`);
  const weekday = base.getDay() || 7;
  const monday = new Date(base);
  monday.setDate(base.getDate() - weekday + 1);
  const labels = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
  return Array.from({ length: 7 }, (_, i) => {
    const d = new Date(monday);
    d.setDate(monday.getDate() + i);
    return { date: fmtDate(d), label: `${labels[i]} ${pad(d.getMonth() + 1)}/${pad(d.getDate())}` };
  });
});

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
    const [staffData, scheduleData] = await Promise.all([
      getStaffPageApi({ pageNum: 1, pageSize: 200, roleType: 'BEAUTICIAN', status: 'ENABLED' }),
      getStaffScheduleApi({
        startDate: weekDays.value[0]!.date,
        endDate: weekDays.value[6]!.date,
        storeId: storeId.value,
      }),
    ]);
    staff.value = staffData.records;
    schedules.value = scheduleData;
  } finally {
    loading.value = false;
  }
}

function hhmm(t?: string) {
  return t ? t.slice(0, 5) : '';
}

function shiftsOf(staffId: number, date: string) {
  return schedules.value.filter((s) => s.staffId === staffId && s.workDate === date);
}

// ---------- 单元格编辑 ----------
const editorOpen = ref(false);
const editor = ref({
  staffId: 0,
  staffName: '',
  workDate: '',
  rest: false,
  shifts: [] as { endTime: string; startTime: string }[],
});

function openCell(staffRow: StaffRow, date: string) {
  const current = shiftsOf(staffRow.id, date);
  const rest = current.some((s) => s.status === 'REST');
  editor.value = {
    staffId: staffRow.id,
    staffName: staffRow.staffName,
    workDate: date,
    rest,
    shifts: rest
      ? [{ startTime: '09:00', endTime: '21:00' }]
      : current
          .filter((s) => s.status === 'WORK')
          .map((s) => ({ startTime: hhmm(s.startTime), endTime: hhmm(s.endTime) })),
  };
  if (!rest && editor.value.shifts.length === 0) {
    editor.value.shifts = [{ startTime: '09:00', endTime: '21:00' }];
  }
  editorOpen.value = true;
}

function addShift() {
  editor.value.shifts.push({ startTime: '09:00', endTime: '18:00' });
}

function removeShift(index: number) {
  editor.value.shifts.splice(index, 1);
}

async function saveCell() {
  saving.value = true;
  try {
    const items: ScheduleRow[] = editor.value.rest
      ? [
          {
            staffId: editor.value.staffId,
            workDate: editor.value.workDate,
            startTime: '09:00',
            endTime: '21:00',
            status: 'REST',
          },
        ]
      : editor.value.shifts.map((s) => ({
          staffId: editor.value.staffId,
          workDate: editor.value.workDate,
          startTime: s.startTime,
          endTime: s.endTime,
          status: 'WORK' as const,
        }));
    await saveStaffScheduleApi({ storeId: storeId.value, items });
    message.success('排班已保存');
    editorOpen.value = false;
    await load();
  } finally {
    saving.value = false;
  }
}

async function copyLastWeek() {
  const start = new Date(`${weekDays.value[0]!.date}T00:00:00`);
  const lastStart = new Date(start);
  lastStart.setDate(start.getDate() - 7);
  const lastEnd = new Date(lastStart);
  lastEnd.setDate(lastStart.getDate() + 6);
  const previous = await getStaffScheduleApi({
    startDate: fmtDate(lastStart),
    endDate: fmtDate(lastEnd),
    storeId: storeId.value,
  });
  if (previous.length === 0) {
    message.warning('上周没有排班可复制');
    return;
  }
  const items: ScheduleRow[] = previous.map((s) => {
    const d = new Date(`${s.workDate}T00:00:00`);
    d.setDate(d.getDate() + 7);
    return {
      staffId: s.staffId,
      workDate: fmtDate(d),
      startTime: s.startTime,
      endTime: s.endTime,
      status: s.status,
    };
  });
  saving.value = true;
  try {
    await saveStaffScheduleApi({ storeId: storeId.value, items });
    message.success(`已复制 ${items.length} 条排班`);
    await load();
  } finally {
    saving.value = false;
  }
}

function shiftWeek(offset: number) {
  const d = new Date(`${baseDate.value}T00:00:00`);
  d.setDate(d.getDate() + offset * 7);
  baseDate.value = fmtDate(d);
  load();
}

onMounted(async () => {
  await loadStores();
  await load();
});
</script>

<template>
  <Page title="排班设置" description="按周维护美容师班次，支持多班次与休息；未排班时预约按营业时间兜底">
    <a-card :bordered="false">
      <div class="mb-3 flex flex-wrap items-center gap-3">
        <a-button-group>
          <a-button @click="shiftWeek(-1)">‹ 上一周</a-button>
          <a-button @click="baseDate = today(); load()">本周</a-button>
          <a-button @click="shiftWeek(1)">下一周 ›</a-button>
        </a-button-group>
        <a-select
          v-if="stores.length"
          v-model:value="storeId"
          style="width: 220px"
          :options="stores.map((s) => ({ label: s.name, value: s.id }))"
          @change="load"
        />
        <a-button :loading="saving" @click="copyLastWeek">复制上周</a-button>
        <span class="text-xs text-gray-400">点击单元格编辑该员工当天的班次</span>
      </div>

      <a-spin :spinning="loading">
        <div class="schedule">
          <div class="sch-row sch-head">
            <div class="sch-label">员工</div>
            <div v-for="d in weekDays" :key="d.date" class="sch-cell sch-cell-head">
              {{ d.label }}
            </div>
          </div>
          <div v-for="s in staff" :key="s.id" class="sch-row">
            <div class="sch-label">{{ s.staffName }}</div>
            <div
              v-for="d in weekDays"
              :key="d.date"
              class="sch-cell sch-clickable"
              @click="openCell(s, d.date)"
            >
              <template v-if="shiftsOf(s.id, d.date).some((x) => x.status === 'REST')">
                <a-tag color="orange">休息</a-tag>
              </template>
              <template
                v-else-if="shiftsOf(s.id, d.date).some((x) => x.status === 'WORK')"
              >
                <a-tag
                  v-for="(x, i) in shiftsOf(s.id, d.date).filter((v) => v.status === 'WORK')"
                  :key="i"
                  color="blue"
                >
                  {{ hhmm(x.startTime) }}-{{ hhmm(x.endTime) }}
                </a-tag>
              </template>
              <span v-else class="sch-unset">未排班</span>
            </div>
          </div>
        </div>
        <a-empty v-if="staff.length === 0" description="本店暂无在职美容师" />
      </a-spin>
    </a-card>

    <a-modal
      v-model:open="editorOpen"
      :title="`${editor.staffName} · ${editor.workDate}`"
      :confirm-loading="saving"
      @ok="saveCell"
    >
      <a-radio-group v-model:value="editor.rest" class="mb-3">
        <a-radio :value="false">上班</a-radio>
        <a-radio :value="true">休息</a-radio>
      </a-radio-group>
      <div v-if="!editor.rest">
        <div v-for="(s, i) in editor.shifts" :key="i" class="mb-2 flex items-center gap-2">
          <a-time-picker v-model:value="s.startTime" format="HH:mm" value-format="HH:mm" :minute-step="15" />
          <span>至</span>
          <a-time-picker v-model:value="s.endTime" format="HH:mm" value-format="HH:mm" :minute-step="15" />
          <a-button danger size="small" @click="removeShift(i)">删除</a-button>
        </div>
        <a-button type="dashed" block @click="addShift">+ 添加班次</a-button>
      </div>
    </a-modal>
  </Page>
</template>

<style scoped>
.schedule {
  overflow-x: auto;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
}

.sch-row {
  display: flex;
  min-width: 900px;
  border-bottom: 1px solid #f0f0f0;
}

.sch-row:last-child {
  border-bottom: none;
}

.sch-head {
  font-weight: 500;
  background: #fafafa;
}

.sch-label {
  flex: 0 0 110px;
  padding: 10px 12px;
  border-right: 1px solid #f0f0f0;
}

.sch-cell {
  flex: 1;
  min-width: 0;
  padding: 8px;
  border-right: 1px solid #f0f0f0;
}

.sch-cell:last-child {
  border-right: none;
}

.sch-cell-head {
  font-size: 12px;
  text-align: center;
}

.sch-clickable {
  cursor: pointer;
}

.sch-clickable:hover {
  background: #f5faff;
}

.sch-unset {
  font-size: 12px;
  color: #bbb;
}
</style>
