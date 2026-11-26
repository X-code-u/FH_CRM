<script lang="ts" setup>
import type { AppointmentPayload, AppointmentRow, BusinessHourRow, CalendarData, RoomRow, StaffOption } from '#/api/appointment';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';
import { useUserStore } from '@vben/stores';

import { message } from 'ant-design-vue';

import {
  changeAppointmentStatusApi,
  createAppointmentApi,
  getAppointmentCalendarApi,
  getAppointmentDetailApi,
  updateAppointmentApi,
} from '#/api/appointment';
import { getMemberByPhoneApi } from '#/api/member';
import { getStorePageApi, type StoreItem } from '#/api/org';
import { getPackagePageApi, type PackageRow } from '#/api/pkg';
import { newRequestNo } from '#/utils/format';

defineOptions({ name: 'ShopAppointmentCalendar' });

interface Lane {
  key: string;
  name: string;
  staffId?: number;
  roomId?: number;
  unscheduled?: boolean;
  /** 未分配房间的预约汇总泳道 */
  unassigned?: boolean;
}

const router = useRouter();
const userStore = useUserStore();
const canWrite = computed(() =>
  userStore.userInfo?.roles?.some((r: string) =>
    ['FRANCHISEE_ADMIN', 'STORE_OP'].includes(r),
  ),
);

// ---------- 基础状态 ----------
const loading = ref(false);
const view = ref<'day' | 'week'>('day');
const date = ref(today());
const filterStaffId = ref<number>();
const calendar = ref<null | CalendarData>(null);
const stores = ref<StoreItem[]>([]);
const storeId = ref<number>();

function today() {
  return fmtDate(new Date());
}
function pad(n: number) {
  return String(n).padStart(2, '0');
}
function fmtDate(d: Date) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
function toMin(t: string) {
  const [h, m] = t.split(':').map(Number);
  return (h ?? 0) * 60 + (m ?? 0);
}
function toHHmm(t?: string) {
  return t ? t.slice(0, 5) : '—';
}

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

async function loadCalendar() {
  loading.value = true;
  try {
    calendar.value = await getAppointmentCalendarApi({
      date: date.value,
      view: view.value,
      staffId: filterStaffId.value,
      storeId: storeId.value,
    });
  } finally {
    loading.value = false;
  }
}

// ---------- 视图计算 ----------
const dayHour = computed<BusinessHourRow | undefined>(() => {
  if (!calendar.value) return undefined;
  const weekday = new Date(`${date.value}T00:00:00`).getDay() || 7;
  return calendar.value.hours.find((h) => h.weekday === weekday);
});

const openMin = computed(() => {
  const h = dayHour.value;
  return h && !h.closed ? toMin(h.openTime) : 9 * 60;
});
const closeMin = computed(() => {
  const h = dayHour.value;
  return h && !h.closed ? toMin(h.closeTime) : 21 * 60;
});
const totalMin = computed(() => Math.max(60, closeMin.value - openMin.value));
const SLOT_H = 14;

const hourTicks = computed(() => {
  const ticks: { label: string; left: number }[] = [];
  const startHour = Math.ceil(openMin.value / 60);
  const endHour = Math.floor(closeMin.value / 60);
  for (let h = startHour; h <= endHour; h++) {
    const minutes = h * 60;
    ticks.push({
      label: `${pad(h)}:00`,
      left: ((minutes - openMin.value) / totalMin.value) * 100,
    });
  }
  return ticks;
});

const lanes = computed<Lane[]>(() => {
  const staff = calendar.value?.staff ?? [];
  const rooms = calendar.value?.rooms ?? [];
  const appointments = calendar.value?.appointments ?? [];
  const day = date.value;

  // 以房间为泳道，美容师显示在预约块内；没有房间时回退为美容师泳道
  if (rooms.length > 0) {
    const roomLanes: Lane[] = rooms.map((r: RoomRow) => ({
      key: `r-${r.id}`,
      name: r.roomName,
      roomId: r.id,
    }));
    // 停用房间下的历史预约也要有泳道可展示
    const knownRoomIds = new Set(rooms.map((r) => r.id));
    const extraRooms = new Map<number, string>();
    for (const a of appointments) {
      if (a.roomId && !knownRoomIds.has(a.roomId)) {
        extraRooms.set(a.roomId, a.roomName || `房间#${a.roomId}`);
      }
    }
    for (const [id, name] of extraRooms) {
      roomLanes.push({ key: `r-${id}`, name, roomId: id });
    }
    if (appointments.some((a) => !a.roomId)) {
      roomLanes.push({ key: 'r-none', name: '未分配房间', unassigned: true });
    }
    return roomLanes;
  }

  const scheduled = new Map<number, boolean>();
  for (const s of calendar.value?.schedules ?? []) {
    if (s.workDate === day && s.status === 'WORK') {
      scheduled.set(s.staffId, true);
    }
  }
  return staff.map((s: StaffOption) => ({
    key: `s-${s.id}`,
    name: s.staffName,
    staffId: s.id,
    unscheduled: !scheduled.has(s.id),
  }));
});

const laneHeight = computed(() =>
  Math.max(12, Math.floor(totalMin.value / 15)) * SLOT_H,
);

function appointmentsOfLane(lane: Lane) {
  const list = calendar.value?.appointments ?? [];
  if (lane.unassigned) return list.filter((a) => !a.roomId);
  if (lane.roomId) return list.filter((a) => a.roomId === lane.roomId);
  return list.filter((a) => a.staffId === lane.staffId);
}

function blockStyle(a: AppointmentRow) {
  const start = toMin(a.startTime);
  const end = toMin(a.endTime);
  const top = ((start - openMin.value) / totalMin.value) * 100;
  const height = ((end - start) / totalMin.value) * 100;
  return {
    top: `${Math.max(top, 0)}%`,
    height: `${Math.max(height, 4.2)}%`,
  };
}

function statusClass(status: string) {
  return `st-${status.toLowerCase()}`;
}

function statusLabel(status: string) {
  return (
    {
      ARRIVED: '已到店',
      BOOKED: '已预约',
      CANCELLED: '已取消',
      COMPLETED: '已完成',
      NO_SHOW: '爽约',
      SERVING: '服务中',
    } as Record<string, string>
  )[status] ?? status;
}

function onTrackClick(lane: Lane, event: MouseEvent) {
  if (!canWrite.value) return;
  const el = event.currentTarget as HTMLElement;
  const rect = el.getBoundingClientRect();
  const ratio = (event.clientY - rect.top) / rect.height;
  const raw = openMin.value + ratio * totalMin.value;
  const snapped = Math.round(raw / 15) * 15;
  const start = Math.min(Math.max(snapped, openMin.value), closeMin.value - 15);
  openCreate({
    date: date.value,
    staffId: lane.staffId,
    roomId: lane.roomId,
    startTime: `${pad(Math.floor(start / 60))}:${pad(start % 60)}`,
  });
}

// ---------- 周视图 ----------
const weekDays = computed(() => {
  const base = new Date(`${date.value}T00:00:00`);
  const day = base.getDay() || 7;
  const monday = new Date(base);
  monday.setDate(base.getDate() - day + 1);
  return Array.from({ length: 7 }, (_, i) => {
    const d = new Date(monday);
    d.setDate(monday.getDate() + i);
    const labels = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
    return { date: fmtDate(d), label: `${labels[i]} ${pad(d.getMonth() + 1)}/${pad(d.getDate())}` };
  });
});

function weekAppointments(staffId: number, day: string) {
  return (calendar.value?.appointments ?? [])
    .filter((a) => a.staffId === staffId && a.appointDate === day)
    .sort((a, b) => a.startTime.localeCompare(b.startTime));
}

function shiftWeek(offset: number) {
  const d = new Date(`${date.value}T00:00:00`);
  d.setDate(d.getDate() + offset);
  date.value = fmtDate(d);
  loadCalendar();
}

function switchView(v: 'day' | 'week') {
  view.value = v;
  loadCalendar();
}

// ---------- 新建 / 改约 ----------
const editorOpen = ref(false);
const editingId = ref<number>();
const submitting = ref(false);
const packages = ref<PackageRow[]>([]);
const form = reactive({
  requestNo: '',
  customerName: '',
  customerPhone: '',
  memberId: undefined as number | undefined,
  packageId: undefined as number | undefined,
  durationMinutes: 90,
  staffId: undefined as number | undefined,
  roomId: undefined as number | undefined,
  appointDate: today(),
  startTime: '09:00',
  source: 'STORE',
  remark: '',
});
const memberHint = ref('');

async function loadPackages() {
  const data = await getPackagePageApi({ pageNum: 1, pageSize: 200, status: 'ENABLED' });
  packages.value = data.records.filter((p) => !storeId.value || p.storeId === storeId.value);
}

function resetForm() {
  Object.assign(form, {
    requestNo: newRequestNo(),
    customerName: '',
    customerPhone: '',
    memberId: undefined,
    packageId: undefined,
    durationMinutes: 90,
    staffId: undefined,
    roomId: undefined,
    appointDate: date.value,
    startTime: '09:00',
    source: 'STORE',
    remark: '',
  });
  memberHint.value = '';
}

function openCreate(preset?: {
  date?: string;
  roomId?: number;
  staffId?: number;
  startTime?: string;
}) {
  editingId.value = undefined;
  resetForm();
  if (preset) {
    form.appointDate = preset.date ?? date.value;
    form.staffId = preset.staffId;
    form.roomId = preset.roomId;
    form.startTime = preset.startTime ?? '09:00';
  }
  loadPackages();
  editorOpen.value = true;
}

function openEdit(row: AppointmentRow) {
  editingId.value = row.id;
  Object.assign(form, {
    requestNo: newRequestNo(),
    customerName: row.customerName,
    customerPhone: row.customerPhone ?? '',
    memberId: row.memberId,
    packageId: row.packageId,
    durationMinutes: row.durationMinutes,
    staffId: row.staffId,
    roomId: row.roomId,
    appointDate: row.appointDate,
    startTime: toHHmm(row.startTime),
    source: row.source ?? 'STORE',
    remark: row.remark ?? '',
  });
  loadPackages();
  detailOpen.value = false;
  editorOpen.value = true;
}

function onPackageChange(id: number) {
  const pkg = packages.value.find((p) => p.id === id);
  if (pkg) form.durationMinutes = pkg.durationMinutes;
}

async function searchMember() {
  if (!form.customerPhone || form.customerPhone.length < 6) return;
  try {
    const member = await getMemberByPhoneApi(form.customerPhone);
    if (member) {
      form.memberId = member.id;
      form.customerName = member.name;
      memberHint.value = `已匹配会员：${member.name}`;
    } else {
      form.memberId = undefined;
      memberHint.value = '未匹配到会员档案，将按散客登记';
    }
  } catch {
    memberHint.value = '';
  }
}

function payload(): AppointmentPayload {
  return {
    storeId: storeId.value,
    requestNo: form.requestNo,
    memberId: form.memberId,
    customerName: form.customerName.trim(),
    customerPhone: form.customerPhone || undefined,
    packageId: form.packageId!,
    durationMinutes: form.durationMinutes,
    staffId: form.staffId!,
    roomId: form.roomId,
    appointDate: form.appointDate,
    startTime: form.startTime,
    source: form.source,
    remark: form.remark || undefined,
  };
}

async function submit() {
  if (!form.customerName.trim()) {
    message.warning('请填写顾客姓名');
    return;
  }
  if (!form.packageId) {
    message.warning('请选择套餐');
    return;
  }
  if (!form.staffId) {
    message.warning('请选择美容师');
    return;
  }
  if (!form.appointDate || !form.startTime) {
    message.warning('请选择预约时间');
    return;
  }
  submitting.value = true;
  try {
    if (editingId.value) {
      await updateAppointmentApi(editingId.value, payload());
      message.success('预约已更新');
    } else {
      await createAppointmentApi(payload());
      message.success('预约创建成功');
    }
    editorOpen.value = false;
    await loadCalendar();
  } finally {
    submitting.value = false;
  }
}

// ---------- 详情与状态 ----------
const detailOpen = ref(false);
const detail = ref<AppointmentRow | null>(null);
const cancelOpen = ref(false);
const cancelReason = ref('');
const acting = ref(false);

async function openDetail(row: AppointmentRow) {
  detail.value = row;
  detailOpen.value = true;
  try {
    detail.value = await getAppointmentDetailApi(row.id);
  } catch {
    // 详情拉取失败时保留列表行数据兜底展示
  }
}

async function act(action: 'ARRIVE' | 'COMPLETE' | 'NO_SHOW' | 'START', reason?: string) {
  if (!detail.value) return;
  acting.value = true;
  try {
    await changeAppointmentStatusApi(detail.value.id, action, reason);
    message.success('操作成功');
    cancelOpen.value = false;
    cancelReason.value = '';
    detailOpen.value = false;
    await loadCalendar();
  } finally {
    acting.value = false;
  }
}

function askCancel() {
  cancelReason.value = '';
  cancelOpen.value = true;
}

async function confirmCancel() {
  if (!cancelReason.value.trim()) {
    message.warning('请填写取消原因');
    return;
  }
  await act('CANCEL', cancelReason.value.trim());
}

function goWriteoff(row: AppointmentRow) {
  router.push({
    path: '/writeoff',
    query: {
      appointmentId: String(row.id),
      packageId: String(row.packageId ?? ''),
      beautician: row.staffName,
    },
  });
  detailOpen.value = false;
}

onMounted(async () => {
  await loadStores();
  await loadCalendar();
});
</script>

<template>
  <Page title="预约日历" description="按房间泳道查看预约，美容师显示在预约块内，点击空白时段快速建约">
    <template #extra>
      <a-button v-if="canWrite" type="primary" @click="openCreate()">新建预约</a-button>
    </template>

    <a-card :bordered="false" class="mb-3">
      <div class="flex flex-wrap items-center gap-3">
        <a-radio-group :value="view" button-style="solid" @change="(e: any) => switchView(e.target.value)">
          <a-radio-button value="day">日视图</a-radio-button>
          <a-radio-button value="week">周视图</a-radio-button>
        </a-radio-group>
        <a-date-picker
          v-model:value="date"
          value-format="YYYY-MM-DD"
          :allow-clear="false"
          @change="loadCalendar"
        />
        <a-button-group v-if="view === 'day'">
          <a-button @click="shiftWeek(-1)">‹ 前一天</a-button>
          <a-button @click="date = today(); loadCalendar()">今天</a-button>
          <a-button @click="shiftWeek(1)">后一天 ›</a-button>
        </a-button-group>
        <a-button-group v-else>
          <a-button @click="shiftWeek(-7)">‹ 上一周</a-button>
          <a-button @click="shiftWeek(7)">下一周 ›</a-button>
        </a-button-group>
        <a-select
          v-if="stores.length"
          v-model:value="storeId"
          style="width: 220px"
          :options="stores.map((s) => ({ label: s.name, value: s.id }))"
          @change="loadCalendar"
        />
        <a-select
          v-model:value="filterStaffId"
          allow-clear
          placeholder="全部美容师"
          style="width: 160px"
          :options="(calendar?.staff ?? []).map((s) => ({ label: s.staffName, value: s.id }))"
          @change="loadCalendar"
        />
        <a-tag v-if="dayHour?.closed && view === 'day'" color="red">当日休息</a-tag>
      </div>
    </a-card>

    <a-card :bordered="false" :loading="loading">
      <!-- 日视图 -->
      <div v-if="view === 'day'" class="cal">
        <div class="cal-head">
          <div class="cal-label">资源</div>
          <div class="cal-track-head">
            <span
              v-for="tick in hourTicks"
              :key="tick.label"
              class="cal-tick"
              :style="{ left: `${tick.left}%` }"
            >
              {{ tick.label }}
            </span>
          </div>
        </div>
        <div v-for="lane in lanes" :key="lane.key" class="cal-row">
          <div class="cal-label">
            <span>{{ lane.name }}</span>
            <a-tag v-if="lane.unscheduled" color="orange" class="ml-1">未排班</a-tag>
          </div>
          <div
            class="cal-track"
            :style="{ height: `${laneHeight}px` }"
            @click="onTrackClick(lane, $event)"
          >
            <div
              v-for="a in appointmentsOfLane(lane)"
              :key="a.id"
              class="apt-block"
              :class="statusClass(a.status)"
              :style="blockStyle(a)"
              @click.stop="openDetail(a)"
            >
              <div class="apt-time">{{ toHHmm(a.startTime) }}-{{ toHHmm(a.endTime) }}</div>
              <div class="apt-title">{{ a.customerName }} · {{ a.packageName }}</div>
              <div class="apt-meta">美容师：{{ a.staffName }}</div>
            </div>
          </div>
        </div>
        <a-empty v-if="lanes.length === 0" description="本店暂无房间与美容师，请先在预约资源中维护" />
      </div>

      <!-- 周视图 -->
      <div v-else class="week">
        <div class="week-row week-head">
          <div class="week-label">美容师</div>
          <div v-for="d in weekDays" :key="d.date" class="week-cell-head">{{ d.label }}</div>
        </div>
        <div v-for="s in calendar?.staff ?? []" :key="s.id" class="week-row">
          <div class="week-label">{{ s.staffName }}</div>
          <div v-for="d in weekDays" :key="d.date" class="week-cell">
            <div
              v-for="a in weekAppointments(s.id, d.date)"
              :key="a.id"
              class="week-chip"
              :class="statusClass(a.status)"
              @click="openDetail(a)"
            >
              {{ toHHmm(a.startTime) }} {{ a.customerName }} · {{ a.packageName }}
            </div>
            <div v-if="weekAppointments(s.id, d.date).length === 0" class="week-empty">—</div>
          </div>
        </div>
      </div>
    </a-card>

    <!-- 新建/改约弹窗 -->
    <a-modal
      v-model:open="editorOpen"
      :title="editingId ? '改约 / 换人 / 换房' : '新建预约'"
      width="720px"
      :mask-closable="false"
      :confirm-loading="submitting"
      @ok="submit"
    >
      <a-form layout="vertical">
        <div class="grid grid-cols-2 gap-x-4">
          <a-form-item label="顾客手机号">
            <a-input
              v-model:value="form.customerPhone"
              placeholder="输入手机号自动匹配会员"
              @blur="searchMember"
              @press-enter="searchMember"
            />
            <div v-if="memberHint" class="text-xs text-gray-400">{{ memberHint }}</div>
          </a-form-item>
          <a-form-item label="顾客姓名" required>
            <a-input v-model:value="form.customerName" placeholder="请输入顾客姓名" />
          </a-form-item>
          <a-form-item label="套餐" required>
            <a-select
              v-model:value="form.packageId"
              show-search
              option-filter-prop="label"
              placeholder="请选择启用中的套餐"
              :options="packages.map((p) => ({
                label: `${p.packageName}（${p.durationMinutes}分钟 / ¥${Number(p.price).toFixed(2)}）`,
                value: p.id,
              }))"
              @change="onPackageChange"
            />
          </a-form-item>
          <a-form-item label="服务时长（分钟）">
            <a-input-number v-model:value="form.durationMinutes" :min="15" :max="480" :step="5" style="width: 100%" />
          </a-form-item>
          <a-form-item label="美容师" required>
            <a-select
              v-model:value="form.staffId"
              placeholder="请选择美容师"
              :options="(calendar?.staff ?? []).map((s) => ({ label: s.staffName, value: s.id }))"
            />
          </a-form-item>
          <a-form-item label="房间/床位（可选）">
            <a-select
              v-model:value="form.roomId"
              allow-clear
              placeholder="不选则仅校验美容师冲突"
              :options="(calendar?.rooms ?? []).map((r) => ({ label: r.roomName, value: r.id }))"
            />
          </a-form-item>
          <a-form-item label="预约日期" required>
            <a-date-picker v-model:value="form.appointDate" value-format="YYYY-MM-DD" style="width: 100%" />
          </a-form-item>
          <a-form-item label="开始时间" required>
            <a-time-picker
              v-model:value="form.startTime"
              format="HH:mm"
              value-format="HH:mm"
              :minute-step="15"
              style="width: 100%"
            />
          </a-form-item>
          <a-form-item label="来源">
            <a-select
              v-model:value="form.source"
              :options="[
                { label: '门店登记', value: 'STORE' },
                { label: '电话预约', value: 'PHONE' },
                { label: '到店散客', value: 'WALK_IN' },
              ]"
            />
          </a-form-item>
          <a-form-item label="备注">
            <a-input v-model:value="form.remark" placeholder="选填" />
          </a-form-item>
        </div>
      </a-form>
    </a-modal>

    <!-- 详情抽屉 -->
    <a-drawer v-model:open="detailOpen" title="预约详情" width="560" destroy-on-close>
      <template v-if="detail">
        <a-descriptions :column="2" size="small" bordered>
          <a-descriptions-item label="预约单号" :span="2">{{ detail.appointmentNo }}</a-descriptions-item>
          <a-descriptions-item label="状态">
            <a-tag :class="statusClass(detail.status)">{{ statusLabel(detail.status) }}</a-tag>
          </a-descriptions-item>
          <a-descriptions-item label="门店">{{ detail.storeName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="顾客">{{ detail.customerName }}</a-descriptions-item>
          <a-descriptions-item label="手机号">{{ detail.customerPhone || '—' }}</a-descriptions-item>
          <a-descriptions-item label="套餐">{{ detail.packageName }}</a-descriptions-item>
          <a-descriptions-item label="价格">¥{{ Number(detail.price ?? 0).toFixed(2) }}</a-descriptions-item>
          <a-descriptions-item label="美容师">{{ detail.staffName }}</a-descriptions-item>
          <a-descriptions-item label="房间/床位">{{ detail.roomName || '—' }}</a-descriptions-item>
          <a-descriptions-item label="预约时间" :span="2">
            {{ detail.appointDate }} {{ toHHmm(detail.startTime) }}-{{ toHHmm(detail.endTime) }}
            （{{ detail.durationMinutes }} 分钟）
          </a-descriptions-item>
          <a-descriptions-item label="备注" :span="2">{{ detail.remark || '—' }}</a-descriptions-item>
          <a-descriptions-item v-if="detail.cancelReason" label="取消原因" :span="2">
            {{ detail.cancelReason }}
          </a-descriptions-item>
          <a-descriptions-item v-if="detail.writeoffNo" label="核销单号" :span="2">
            {{ detail.writeoffNo }}
          </a-descriptions-item>
        </a-descriptions>

        <div class="mt-4 flex flex-wrap gap-2">
          <template v-if="canWrite">
            <a-button
              v-if="detail.status === 'BOOKED'"
              type="primary"
              :loading="acting"
              @click="act('ARRIVE')"
            >
              顾客到店
            </a-button>
            <a-button v-if="detail.status === 'ARRIVED'" type="primary" :loading="acting" @click="act('START')">
              开始服务
            </a-button>
            <a-button v-if="detail.status === 'SERVING'" type="primary" :loading="acting" @click="act('COMPLETE')">
              完成服务
            </a-button>
            <a-button v-if="detail.status === 'BOOKED'" @click="openEdit(detail)">改期/换人/换房</a-button>
            <a-button
              v-if="['BOOKED', 'ARRIVED'].includes(detail.status)"
              danger
              @click="askCancel"
            >
              取消预约
            </a-button>
            <a-button v-if="detail.status === 'BOOKED'" danger @click="act('NO_SHOW')">标记爽约</a-button>
            <a-button
              v-if="detail.status === 'COMPLETED' && !detail.writeoffNo"
              type="primary"
              @click="goWriteoff(detail)"
            >
              去核销
            </a-button>
          </template>
        </div>
      </template>
    </a-drawer>

    <a-modal
      v-model:open="cancelOpen"
      title="取消预约"
      :confirm-loading="acting"
      @ok="confirmCancel"
    >
      <a-textarea v-model:value="cancelReason" :rows="3" placeholder="请填写取消原因（必填，将留痕）" />
    </a-modal>
  </Page>
</template>

<style scoped>
.cal {
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  overflow: hidden;
}

.cal-head,
.cal-row {
  display: flex;
}

.cal-head {
  background: #fafafa;
  border-bottom: 1px solid #f0f0f0;
}

.cal-label {
  display: flex;
  flex: 0 0 130px;
  align-items: center;
  padding: 10px 12px;
  font-weight: 500;
  border-right: 1px solid #f0f0f0;
}

.cal-track-head {
  position: relative;
  flex: 1;
  height: 40px;
}

.cal-tick {
  position: absolute;
  top: 12px;
  font-size: 12px;
  color: #999;
  transform: translateX(-50%);
}

.cal-row {
  border-bottom: 1px solid #f0f0f0;
}

.cal-row:last-child {
  border-bottom: none;
}

.cal-track {
  position: relative;
  flex: 1;
  cursor: crosshair;
  background-image: repeating-linear-gradient(
    to bottom,
    #f5f5f5 0,
    #f5f5f5 1px,
    transparent 1px,
    transparent 30px
  );
}

.apt-block {
  position: absolute;
  left: 2px;
  right: 2px;
  padding: 2px 6px;
  overflow: hidden;
  font-size: 12px;
  line-height: 1.3;
  color: #fff;
  cursor: pointer;
  border-radius: 4px;
}

.apt-time {
  font-size: 11px;
  opacity: 0.9;
}

.apt-title {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.apt-meta {
  overflow: hidden;
  font-size: 11px;
  text-overflow: ellipsis;
  white-space: nowrap;
  opacity: 0.85;
}

.st-booked {
  background: #1677ff;
}

.st-arrived {
  color: #003a3a;
  background: #13c2c2;
}

.st-serving {
  background: #fa8c16;
}

.st-completed {
  background: #8c8c8c;
}

.st-cancelled {
  background: #d9d9d9;
  text-decoration: line-through;
}

.st-no_show {
  background: #f5222d;
}

.week {
  overflow-x: auto;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
}

.week-row {
  display: flex;
  min-width: 900px;
  border-bottom: 1px solid #f0f0f0;
}

.week-row:last-child {
  border-bottom: none;
}

.week-head {
  font-weight: 500;
  background: #fafafa;
}

.week-label {
  flex: 0 0 110px;
  padding: 8px 10px;
  border-right: 1px solid #f0f0f0;
}

.week-cell-head,
.week-cell {
  flex: 1;
  min-width: 0;
  padding: 8px;
  border-right: 1px solid #f0f0f0;
}

.week-cell-head {
  font-size: 12px;
  text-align: center;
}

.week-chip {
  padding: 2px 6px;
  margin-bottom: 4px;
  overflow: hidden;
  font-size: 12px;
  color: #fff;
  text-overflow: ellipsis;
  white-space: nowrap;
  cursor: pointer;
  border-radius: 4px;
}

.week-empty {
  font-size: 12px;
  color: #ccc;
  text-align: center;
}
</style>
