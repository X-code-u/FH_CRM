<script lang="ts" setup>
import type { AppointmentRow, RoomRow } from '#/api/appointment';
import type { CardProductRow, MemberRow } from '#/api/member';
import type { PackageItemOption, PackageRow } from '#/api/pkg';

import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from 'vue';
import { useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { message, Modal } from 'ant-design-vue';

import {
  changeAppointmentStatusApi,
  createAppointmentApi,
  getAppointmentOverviewApi,
  getAppointmentPageApi,
  getRoomListApi,
  type OverviewData,
} from '#/api/appointment';
import { getMemberByPhoneApi, getCardProductOptionsApi, openMemberCardApi } from '#/api/member';
import { getPackageDetailApi, getPackagePageApi, createWriteoffApi } from '#/api/pkg';
import { getStaffPageApi, type StaffRow } from '#/api/staff';
import { getStockPageApi } from '#/api/shop';
import { formatAmount, newRequestNo } from '#/utils/format';

defineOptions({ name: 'StorePanel' });

const props = defineProps<{ open: boolean }>();
const emit = defineEmits<{ (e: 'update:open', value: boolean): void }>();

const router = useRouter();

const panelOpen = computed({
  get: () => props.open,
  set: (value) => emit('update:open', value),
});

type PanelTab = 'booking' | 'home' | 'open-card' | 'writeoff';
const activeTab = ref<PanelTab>('home');

const navItems: { icon: string; key: PanelTab; label: string }[] = [
  { key: 'home', label: '工作台', icon: 'lucide:layout-dashboard' },
  { key: 'booking', label: '预约', icon: 'lucide:calendar-plus' },
  { key: 'writeoff', label: '套餐核销', icon: 'lucide:badge-check' },
  { key: 'open-card', label: '开卡收银', icon: 'lucide:credit-card' },
];

/* ---------------- 时间与开关 ---------------- */
const now = ref(new Date());
let timer: number | undefined;

const dateText = computed(() =>
  now.value.toLocaleDateString('zh-CN', { month: 'long', day: 'numeric', weekday: 'long' }),
);
const timeText = computed(() =>
  now.value.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' }),
);

function pad(n: number) {
  return String(n).padStart(2, '0');
}
function fmtDate(d: Date) {
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}
function today() {
  return fmtDate(new Date());
}
function hhmm(t?: string) {
  return t ? t.slice(0, 5) : '—';
}

function close() {
  panelOpen.value = false;
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && panelOpen.value) {
    close();
  }
}

/* ---------------- 今日经营指标 ---------------- */
const overview = ref<null | OverviewData>(null);
const overviewLoading = ref(false);

async function loadOverview() {
  overviewLoading.value = true;
  try {
    overview.value = await getAppointmentOverviewApi({});
  } finally {
    overviewLoading.value = false;
  }
}

const kpis = computed(() => {
  const d = overview.value;
  return [
    { label: '今日预约', value: d?.total ?? 0, suffix: '单', icon: 'lucide:calendar-days' },
    { label: '已到店', value: d?.arrived ?? 0, suffix: '单', icon: 'lucide:log-in' },
    { label: '已完成', value: d?.completed ?? 0, suffix: '单', icon: 'lucide:badge-check' },
    { label: '爽约', value: d?.noShow ?? 0, suffix: '单', icon: 'lucide:user-x' },
    { label: '到店率', value: d?.arrivedRate ?? 0, suffix: '%', icon: 'lucide:trending-up' },
  ];
});

/* ---------------- 公共选项 ---------------- */
const staffOptions = ref<StaffRow[]>([]);
const packages = ref<PackageRow[]>([]);
const rooms = ref<RoomRow[]>([]);
const cardProducts = ref<CardProductRow[]>([]);

async function loadOptions() {
  const [staff, pkgs, roomList, products] = await Promise.allSettled([
    getStaffPageApi({ pageNum: 1, pageSize: 200, roleType: 'BEAUTICIAN', status: 'ENABLED' }),
    getPackagePageApi({ pageNum: 1, pageSize: 200, status: 'ENABLED' }),
    getRoomListApi({}),
    getCardProductOptionsApi(),
  ]);
  if (staff.status === 'fulfilled') staffOptions.value = staff.value.records;
  if (pkgs.status === 'fulfilled') packages.value = pkgs.value.records;
  if (roomList.status === 'fulfilled') rooms.value = roomList.value;
  if (products.status === 'fulfilled') cardProducts.value = products.value;
}

/* ---------------- 预约 ---------------- */
const bookingForm = reactive({
  phone: '',
  customerName: '',
  memberId: undefined as number | undefined,
  packageId: undefined as number | undefined,
  durationMinutes: 90,
  staffId: undefined as number | undefined,
  roomId: undefined as number | undefined,
  appointDate: today(),
  startTime: '09:00',
  remark: '',
});
const memberHint = ref('');
const bookingSubmitting = ref(false);

async function lookupMember() {
  const phone = bookingForm.phone.trim();
  if (!/^1[3-9]\d{9}$/.test(phone)) return;
  try {
    const member = await getMemberByPhoneApi(phone);
    if (member) {
      bookingForm.memberId = member.id;
      bookingForm.customerName = member.name;
      memberHint.value = `已匹配会员：${member.name}`;
    } else {
      bookingForm.memberId = undefined;
      memberHint.value = '未匹配到会员，将按散客登记';
    }
  } catch {
    memberHint.value = '';
  }
}

function onBookingPackageChange(id: number) {
  const pkg = packages.value.find((p) => p.id === id);
  if (pkg) bookingForm.durationMinutes = pkg.durationMinutes;
}

function resetBooking() {
  Object.assign(bookingForm, {
    phone: '',
    customerName: '',
    memberId: undefined,
    packageId: undefined,
    durationMinutes: 90,
    staffId: undefined,
    roomId: undefined,
    appointDate: today(),
    startTime: '09:00',
    remark: '',
  });
  memberHint.value = '';
}

async function submitBooking() {
  if (!bookingForm.customerName.trim()) {
    message.warning('请填写顾客姓名');
    return;
  }
  if (!bookingForm.packageId) {
    message.warning('请选择套餐');
    return;
  }
  if (!bookingForm.staffId) {
    message.warning('请选择美容师');
    return;
  }
  bookingSubmitting.value = true;
  try {
    await createAppointmentApi({
      requestNo: newRequestNo(),
      memberId: bookingForm.memberId,
      customerName: bookingForm.customerName.trim(),
      customerPhone: bookingForm.phone.trim() || undefined,
      packageId: bookingForm.packageId,
      durationMinutes: bookingForm.durationMinutes,
      staffId: bookingForm.staffId,
      roomId: bookingForm.roomId,
      appointDate: bookingForm.appointDate,
      startTime: bookingForm.startTime,
      source: 'STORE',
      remark: bookingForm.remark || undefined,
    });
    message.success('预约创建成功');
    resetBooking();
    await Promise.all([loadTodayAppointments(), loadOverview()]);
  } finally {
    bookingSubmitting.value = false;
  }
}

/* 今日预约列表 */
const todayAppointments = ref<AppointmentRow[]>([]);
const todayLoading = ref(false);
const actingId = ref<number>();

async function loadTodayAppointments() {
  todayLoading.value = true;
  try {
    const data = await getAppointmentPageApi({
      pageNum: 1,
      pageSize: 50,
      startDate: today(),
      endDate: today(),
    });
    todayAppointments.value = data.records;
  } finally {
    todayLoading.value = false;
  }
}

const appointmentColumns = [
  { title: '时间', dataIndex: 'time', width: 130 },
  { title: '顾客', dataIndex: 'customerName', width: 100 },
  { title: '套餐', dataIndex: 'packageName' },
  { title: '美容师', dataIndex: 'staffName', width: 90 },
  { title: '房间', dataIndex: 'roomName', width: 90 },
  { title: '状态', dataIndex: 'status', width: 90 },
  { title: '操作', dataIndex: 'action', width: 140, fixed: 'right' as const },
];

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

function statusColor(status: string) {
  return (
    {
      ARRIVED: 'cyan',
      BOOKED: 'blue',
      CANCELLED: 'default',
      COMPLETED: 'green',
      NO_SHOW: 'red',
      SERVING: 'orange',
    } as Record<string, string>
  )[status] ?? 'default';
}

async function actAppointment(row: AppointmentRow, action: 'ARRIVE' | 'COMPLETE' | 'START') {
  actingId.value = row.id;
  try {
    await changeAppointmentStatusApi(row.id, action);
    message.success('操作成功');
    await Promise.all([loadTodayAppointments(), loadOverview()]);
  } finally {
    actingId.value = undefined;
  }
}

/* ---------------- 套餐核销 ---------------- */
interface WriteItem {
  itemType: 'FIXED' | 'OPTIONAL';
  materialId: number;
  materialName: string;
  spec?: string;
  unit?: string;
  packageQty: number;
  qty: number;
  selected: boolean;
  stock: number;
}

const writeoffForm = reactive({
  packageId: undefined as number | undefined,
  beautician: undefined as string | undefined,
  remark: '',
});
const writeItems = ref<WriteItem[]>([]);
const writeoffLoading = ref(false);
const writeoffSubmitting = ref(false);
const writeoffPreset = ref<null | { appointmentNo: string; customerName: string; id: number }>(null);
const stockMap = ref<Record<number, number>>({});

async function loadStock() {
  try {
    const data = await getStockPageApi({ pageNum: 1, pageSize: 200 });
    stockMap.value = Object.fromEntries(
      data.records.map((r) => [r.materialId, Number(r.currentQty ?? 0)]),
    );
  } catch {
    stockMap.value = {};
  }
}

async function onWriteoffPackageChange() {
  writeItems.value = [];
  if (!writeoffForm.packageId) return;
  writeoffLoading.value = true;
  try {
    const [detail] = await Promise.all([getPackageDetailApi(writeoffForm.packageId), loadStock()]);
    writeItems.value = detail.items.map((i: PackageItemOption) => {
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
        stock: stockMap.value[i.materialId] ?? 0,
      };
    });
  } finally {
    writeoffLoading.value = false;
  }
}

function deductionItems() {
  return writeItems.value
    .filter((i) => i.itemType === 'FIXED' || (i.selected && i.qty > 0))
    .map((i) => ({ materialId: i.materialId, qty: Number(i.qty) }));
}

function presetWriteoff(row: AppointmentRow) {
  if (!row.packageId) {
    message.warning('该预约没有套餐，无法核销');
    return;
  }
  writeoffPreset.value = {
    id: row.id,
    appointmentNo: row.appointmentNo,
    customerName: row.customerName,
  };
  writeoffForm.packageId = row.packageId;
  writeoffForm.beautician = row.staffName;
  writeoffForm.remark = `预约 ${row.appointmentNo} · ${row.customerName}`;
  activeTab.value = 'writeoff';
  onWriteoffPackageChange();
}

function resetWriteoff() {
  writeoffForm.packageId = undefined;
  writeoffForm.beautician = undefined;
  writeoffForm.remark = '';
  writeItems.value = [];
  writeoffPreset.value = null;
}

function submitWriteoff() {
  if (!writeoffForm.packageId) {
    message.warning('请先选择套餐');
    return;
  }
  if (!writeoffForm.beautician) {
    message.warning('请选择美容师');
    return;
  }
  const items = deductionItems();
  const summary = writeItems.value
    .filter((i) => i.itemType === 'FIXED' || (i.selected && i.qty > 0))
    .map((i) => `${i.materialName} × ${Number(i.qty)}${i.unit ?? ''}`)
    .join('、');
  Modal.confirm({
    title: '确认核销',
    content: items.length ? `核销后将自动扣减库存：${summary}` : '该套餐未绑定商品，确认仅记录一次核销？',
    okText: '确认核销',
    cancelText: '取消',
    onOk: async () => {
      writeoffSubmitting.value = true;
      try {
        await createWriteoffApi({
          appointmentId: writeoffPreset.value?.id,
          packageId: writeoffForm.packageId!,
          requestNo: `HX-${writeoffForm.packageId}-${Date.now()}`,
          beautician: writeoffForm.beautician || undefined,
          remark: writeoffForm.remark || undefined,
          items,
        });
        message.success(
          writeoffPreset.value
            ? '核销成功，库存已扣减，并已回写预约单'
            : '核销成功，库存已扣减',
        );
        resetWriteoff();
        await Promise.all([loadTodayAppointments(), loadOverview()]);
      } finally {
        writeoffSubmitting.value = false;
      }
    },
  });
}

/* ---------------- 开卡收银 ---------------- */
const cardForm = reactive({
  phone: '',
  memberName: '',
  gender: 'FEMALE',
  source: undefined as string | undefined,
  beautician: undefined as string | undefined,
  productId: undefined as number | undefined,
  paymentMethod: 'WECHAT',
  remark: '',
});
const foundMember = ref<MemberRow | null>(null);
const cardSubmitting = ref(false);

const selectedProduct = computed(() =>
  cardProducts.value.find((p) => p.id === cardForm.productId),
);

async function lookupCardMember() {
  const phone = cardForm.phone.trim();
  if (!/^1[3-9]\d{9}$/.test(phone)) {
    foundMember.value = null;
    return;
  }
  try {
    const member = await getMemberByPhoneApi(phone);
    foundMember.value = member;
    if (member) {
      cardForm.memberName = member.name;
      cardForm.gender = member.gender || 'FEMALE';
      cardForm.source = member.source || undefined;
      cardForm.beautician = member.beautician || cardForm.beautician;
      message.success(`已匹配老会员：${member.name}`);
    }
  } catch {
    foundMember.value = null;
  }
}

function resetCard() {
  Object.assign(cardForm, {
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

async function submitCard() {
  if (!/^1[3-9]\d{9}$/.test(cardForm.phone.trim())) {
    message.warning('请填写正确的 11 位手机号');
    return;
  }
  if (!foundMember.value && !cardForm.memberName.trim()) {
    message.warning('请填写会员姓名');
    return;
  }
  if (!cardForm.productId) {
    message.warning('请选择卡项');
    return;
  }
  if (!cardForm.beautician) {
    message.warning('请选择开卡美容师');
    return;
  }
  cardSubmitting.value = true;
  try {
    await openMemberCardApi({
      requestNo: newRequestNo(),
      productId: cardForm.productId,
      memberId: foundMember.value?.id,
      memberName: cardForm.memberName.trim() || undefined,
      phone: cardForm.phone.trim(),
      gender: cardForm.gender,
      source: cardForm.source,
      beautician: cardForm.beautician,
      paymentMethod: cardForm.paymentMethod,
      remark: cardForm.remark || undefined,
    });
    message.success('开卡成功，已生成会员卡与开卡流水');
    resetCard();
  } finally {
    cardSubmitting.value = false;
  }
}

/* ---------------- 更多功能（跳转） ---------------- */
const moreLinks = [
  { title: '预约日历', icon: 'lucide:calendar-days', path: '/appointment/calendar' },
  { title: '排班设置', icon: 'lucide:clock', path: '/appointment/schedule' },
  { title: '会员档案', icon: 'lucide:contact', path: '/member/list' },
  { title: '会员卡台账', icon: 'lucide:wallet', path: '/member/cards' },
  { title: '门店库存', icon: 'lucide:boxes', path: '/stock/list' },
  { title: '待入库', icon: 'lucide:inbox', path: '/stock/pending' },
  { title: '采购下单', icon: 'lucide:shopping-cart', path: '/purchase/create' },
  { title: '供货对账', icon: 'lucide:table', path: '/report/supply' },
];

function go(path: string) {
  close();
  router.push(path);
}

/* ---------------- 初始化 ---------------- */
function loadPanel() {
  now.value = new Date();
  loadOverview();
  loadOptions();
  loadTodayAppointments();
}

watch(
  () => props.open,
  (value) => {
    document.body.style.overflow = value ? 'hidden' : '';
    if (value) {
      loadPanel();
    }
  },
);

onMounted(() => {
  window.addEventListener('keydown', onKeydown);
  timer = window.setInterval(() => {
    now.value = new Date();
  }, 30_000);
});

onBeforeUnmount(() => {
  window.removeEventListener('keydown', onKeydown);
  if (timer) window.clearInterval(timer);
  document.body.style.overflow = '';
});
</script>

<template>
  <Teleport to="body">
    <div v-if="panelOpen" class="store-panel-mask">
      <div class="panel-shell">
        <!-- 左侧功能导航 -->
        <aside class="panel-nav">
          <div class="nav-brand">
            <div class="panel-logo">
              <IconifyIcon icon="lucide:layout-grid" class="size-5" />
            </div>
            <div>
              <div class="text-sm font-semibold text-gray-800">门店面板</div>
              <div class="text-[11px] text-gray-400">一屏完成日常操作</div>
            </div>
          </div>
          <button
            v-for="item in navItems"
            :key="item.key"
            type="button"
            class="nav-item"
            :class="{ active: activeTab === item.key }"
            @click="activeTab = item.key"
          >
            <IconifyIcon :icon="item.icon" class="size-4" />
            <span>{{ item.label }}</span>
          </button>
          <div class="nav-spacer"></div>
          <button type="button" class="nav-item nav-exit" @click="close">
            <IconifyIcon icon="lucide:log-out" class="size-4" />
            <span>退出面板</span>
          </button>
        </aside>

        <div class="panel-main">
          <header class="panel-head">
            <div class="text-sm text-gray-500">
              {{ dateText }} {{ timeText }} · {{ navItems.find((n) => n.key === activeTab)?.label }}
            </div>
            <div class="flex items-center gap-2">
              <a-button size="small" :loading="overviewLoading" @click="loadPanel">
                <template #icon><IconifyIcon icon="lucide:refresh-cw" /></template>
                刷新
              </a-button>
              <a-button size="small" type="primary" @click="close">退出（Esc）</a-button>
            </div>
          </header>

          <main class="panel-body">
            <!-- 工作台 -->
            <template v-if="activeTab === 'home'">
              <a-spin :spinning="overviewLoading">
                <section class="kpi-grid">
                  <div
                    v-for="k in kpis"
                    :key="k.label"
                    class="kpi-tile"
                    @click="activeTab = 'booking'"
                  >
                    <div class="flex items-center justify-between">
                      <span class="text-sm text-gray-500">{{ k.label }}</span>
                      <IconifyIcon :icon="k.icon" class="size-4 text-emerald-500" />
                    </div>
                    <div class="kpi-num">
                      {{ k.value }}<span class="kpi-suffix">{{ k.suffix }}</span>
                    </div>
                  </div>
                </section>
              </a-spin>

              <section class="action-group">
                <div class="group-title">
                  <IconifyIcon icon="lucide:zap" class="size-4 text-emerald-600" />
                  <span>直接操作</span>
                </div>
                <div class="quick-grid">
                  <button type="button" class="quick-tile" @click="activeTab = 'booking'">
                    <div class="action-icon"><IconifyIcon icon="lucide:calendar-plus" class="size-5" /></div>
                    <div>
                      <div class="action-title">新建预约</div>
                      <div class="action-desc">顾客、套餐、美容师一步登记</div>
                    </div>
                  </button>
                  <button type="button" class="quick-tile" @click="activeTab = 'writeoff'">
                    <div class="action-icon"><IconifyIcon icon="lucide:badge-check" class="size-5" /></div>
                    <div>
                      <div class="action-title">套餐核销</div>
                      <div class="action-desc">核销套餐并自动扣减库存</div>
                    </div>
                  </button>
                  <button type="button" class="quick-tile" @click="activeTab = 'open-card'">
                    <div class="action-icon"><IconifyIcon icon="lucide:credit-card" class="size-5" /></div>
                    <div>
                      <div class="action-title">开卡收银</div>
                      <div class="action-desc">收款登记、开卡即用</div>
                    </div>
                  </button>
                </div>
              </section>

              <section class="action-group">
                <div class="group-title">
                  <IconifyIcon icon="lucide:arrow-up-right" class="size-4 text-emerald-600" />
                  <span>更多功能</span>
                </div>
                <div class="link-grid">
                  <button
                    v-for="link in moreLinks"
                    :key="link.title"
                    type="button"
                    class="link-tile"
                    @click="go(link.path)"
                  >
                    <IconifyIcon :icon="link.icon" class="size-4 text-emerald-600" />
                    <span>{{ link.title }}</span>
                    <IconifyIcon icon="lucide:chevron-right" class="ml-auto size-3.5 text-gray-300" />
                  </button>
                </div>
              </section>
            </template>

            <!-- 预约 -->
            <template v-else-if="activeTab === 'booking'">
              <section class="op-card">
                <div class="op-title">
                  <IconifyIcon icon="lucide:calendar-plus" class="size-4 text-emerald-600" />
                  新建预约
                </div>
                <a-form layout="vertical">
                  <div class="form-grid">
                    <a-form-item label="顾客手机号">
                      <a-input
                        v-model:value="bookingForm.phone"
                        placeholder="输入手机号自动匹配会员"
                        :maxlength="11"
                        @blur="lookupMember"
                      />
                      <div v-if="memberHint" class="text-xs text-gray-400">{{ memberHint }}</div>
                    </a-form-item>
                    <a-form-item label="顾客姓名" required>
                      <a-input v-model:value="bookingForm.customerName" placeholder="请输入顾客姓名" />
                    </a-form-item>
                    <a-form-item label="套餐" required>
                      <a-select
                        v-model:value="bookingForm.packageId"
                        show-search
                        option-filter-prop="label"
                        placeholder="请选择启用中的套餐"
                        :options="packages.map((p) => ({
                          label: `${p.packageName}（${p.durationMinutes}分钟 / ¥${formatAmount(p.price)}）`,
                          value: p.id,
                        }))"
                        @change="onBookingPackageChange"
                      />
                    </a-form-item>
                    <a-form-item label="服务时长（分钟）">
                      <a-input-number
                        v-model:value="bookingForm.durationMinutes"
                        :min="15"
                        :max="480"
                        :step="5"
                        style="width: 100%"
                      />
                    </a-form-item>
                    <a-form-item label="美容师" required>
                      <a-select
                        v-model:value="bookingForm.staffId"
                        placeholder="请选择美容师"
                        :options="staffOptions.map((s) => ({ label: s.staffName, value: s.id }))"
                      />
                    </a-form-item>
                    <a-form-item label="房间/床位（可选）">
                      <a-select
                        v-model:value="bookingForm.roomId"
                        allow-clear
                        placeholder="不选则仅校验美容师"
                        :options="rooms.map((r) => ({ label: r.roomName, value: r.id }))"
                      />
                    </a-form-item>
                    <a-form-item label="预约日期" required>
                      <a-date-picker
                        v-model:value="bookingForm.appointDate"
                        value-format="YYYY-MM-DD"
                        :allow-clear="false"
                        style="width: 100%"
                      />
                    </a-form-item>
                    <a-form-item label="开始时间" required>
                      <a-time-picker
                        v-model:value="bookingForm.startTime"
                        format="HH:mm"
                        value-format="HH:mm"
                        :minute-step="15"
                        style="width: 100%"
                      />
                    </a-form-item>
                    <a-form-item label="备注">
                      <a-input v-model:value="bookingForm.remark" placeholder="选填" />
                    </a-form-item>
                  </div>
                  <div class="flex justify-end gap-2">
                    <a-button @click="resetBooking">重置</a-button>
                    <a-button type="primary" :loading="bookingSubmitting" @click="submitBooking">
                      创建预约
                    </a-button>
                  </div>
                </a-form>
              </section>

              <section class="op-card mt-3">
                <div class="op-title">
                  <IconifyIcon icon="lucide:list" class="size-4 text-emerald-600" />
                  今日预约
                  <span class="op-sub">{{ todayAppointments.length }} 单</span>
                </div>
                <a-table
                  :columns="appointmentColumns"
                  :data-source="todayAppointments"
                  :loading="todayLoading"
                  row-key="id"
                  size="small"
                  :pagination="false"
                  :scroll="{ x: 760 }"
                >
                  <template #bodyCell="{ column, record }">
                    <template v-if="column.dataIndex === 'time'">
                      {{ hhmm(record.startTime) }}-{{ hhmm(record.endTime) }}
                    </template>
                    <template v-else-if="column.dataIndex === 'roomName'">
                      {{ record.roomName || '—' }}
                    </template>
                    <template v-else-if="column.dataIndex === 'status'">
                      <a-tag :color="statusColor(record.status)">{{ statusLabel(record.status) }}</a-tag>
                    </template>
                    <template v-else-if="column.dataIndex === 'action'">
                      <a-space :size="4">
                        <a-button
                          v-if="record.status === 'BOOKED'"
                          type="link"
                          size="small"
                          :loading="actingId === record.id"
                          @click="actAppointment(record, 'ARRIVE')"
                        >
                          到店
                        </a-button>
                        <a-button
                          v-if="record.status === 'ARRIVED'"
                          type="link"
                          size="small"
                          :loading="actingId === record.id"
                          @click="actAppointment(record, 'START')"
                        >
                          开始
                        </a-button>
                        <a-button
                          v-if="record.status === 'SERVING'"
                          type="link"
                          size="small"
                          :loading="actingId === record.id"
                          @click="actAppointment(record, 'COMPLETE')"
                        >
                          完成
                        </a-button>
                        <a-button
                          v-if="record.status === 'COMPLETED' && !record.writeoffId"
                          type="link"
                          size="small"
                          @click="presetWriteoff(record)"
                        >
                          去核销
                        </a-button>
                        <a-tag v-if="record.writeoffId" color="green">已核销</a-tag>
                      </a-space>
                    </template>
                  </template>
                </a-table>
              </section>
            </template>

            <!-- 套餐核销 -->
            <template v-else-if="activeTab === 'writeoff'">
              <section class="op-card">
                <div class="op-title">
                  <IconifyIcon icon="lucide:badge-check" class="size-4 text-emerald-600" />
                  套餐核销
                </div>
                <a-alert
                  v-if="writeoffPreset"
                  class="mb-3"
                  type="info"
                  show-icon
                  :message="`由预约 ${writeoffPreset.appointmentNo}（${writeoffPreset.customerName}）发起，核销成功后自动回写预约`"
                />
                <a-form layout="vertical">
                  <div class="form-grid">
                    <a-form-item label="选择套餐" required>
                      <a-select
                        v-model:value="writeoffForm.packageId"
                        show-search
                        option-filter-prop="label"
                        placeholder="请选择启用中的套餐"
                        :options="packages.map((p) => ({
                          label: `${p.packageName}（${p.durationMinutes}分钟 / ¥${formatAmount(p.price)}）`,
                          value: p.id,
                        }))"
                        :disabled="!!writeoffPreset"
                        @change="onWriteoffPackageChange"
                      />
                    </a-form-item>
                    <a-form-item label="美容师" required>
                      <a-select
                        v-model:value="writeoffForm.beautician"
                        show-search
                        allow-clear
                        placeholder="请选择本店美容师"
                        :options="staffOptions.map((s) => ({ label: s.staffName, value: s.staffName }))"
                      />
                    </a-form-item>
                    <a-form-item label="备注">
                      <a-input v-model:value="writeoffForm.remark" placeholder="选填，如客户姓名" />
                    </a-form-item>
                  </div>
                </a-form>

                <a-table
                  :columns="[
                    { title: '消耗类型', dataIndex: 'itemType', width: 100 },
                    { title: '商品', dataIndex: 'materialName' },
                    { title: '规格', dataIndex: 'spec', width: 120 },
                    { title: '套餐数量', dataIndex: 'packageQty', width: 100 },
                    { title: '本次数量', dataIndex: 'qty', width: 160 },
                    { title: '当前库存', dataIndex: 'stock', width: 100 },
                  ]"
                  :data-source="writeItems"
                  :loading="writeoffLoading"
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
                    <template v-else-if="column.dataIndex === 'qty'">
                      <a-space v-if="record.itemType === 'OPTIONAL'">
                        <a-checkbox v-model:checked="record.selected" />
                        <a-input-number
                          v-model:value="record.qty"
                          :min="0"
                          :step="1"
                          :disabled="!record.selected"
                          size="small"
                          style="width: 90px"
                        />
                      </a-space>
                      <span v-else>{{ Number(record.qty) }}{{ record.unit ?? '' }}</span>
                    </template>
                    <template v-else-if="column.dataIndex === 'stock'">
                      {{ Number(record.stock) }}
                    </template>
                  </template>
                </a-table>

                <div class="mt-3 flex justify-end gap-2">
                  <a-button v-if="writeoffPreset" @click="resetWriteoff">取消关联</a-button>
                  <a-button
                    type="primary"
                    :loading="writeoffSubmitting"
                    :disabled="!writeItems.length"
                    @click="submitWriteoff"
                  >
                    确认核销
                  </a-button>
                </div>
              </section>
            </template>

            <!-- 开卡收银 -->
            <template v-else-if="activeTab === 'open-card'">
              <div class="grid gap-3 lg:grid-cols-3">
                <section class="op-card lg:col-span-2">
                  <div class="op-title">
                    <IconifyIcon icon="lucide:credit-card" class="size-4 text-emerald-600" />
                    开卡收银
                  </div>
                  <a-form layout="vertical">
                    <div class="form-grid">
                      <a-form-item label="会员手机号" required>
                        <a-input
                          v-model:value="cardForm.phone"
                          placeholder="11 位手机号，自动匹配会员"
                          :maxlength="11"
                          @blur="lookupCardMember"
                        />
                        <div v-if="foundMember" class="text-xs text-green-600">
                          老会员：{{ foundMember.name }}（{{ foundMember.memberNo }}）
                        </div>
                      </a-form-item>
                      <a-form-item label="会员姓名" required>
                        <a-input
                          v-model:value="cardForm.memberName"
                          :disabled="!!foundMember"
                          placeholder="请填写真实姓名"
                        />
                      </a-form-item>
                      <a-form-item label="性别">
                        <a-select
                          v-model:value="cardForm.gender"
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
                          v-model:value="cardForm.source"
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
                          v-model:value="cardForm.beautician"
                          show-search
                          placeholder="请选择本店美容师"
                          :options="staffOptions.map((s) => ({ label: s.staffName, value: s.staffName }))"
                        />
                      </a-form-item>
                      <a-form-item label="收款方式">
                        <a-select
                          v-model:value="cardForm.paymentMethod"
                          :options="[
                            { label: '微信', value: 'WECHAT' },
                            { label: '支付宝', value: 'ALIPAY' },
                            { label: '现金', value: 'CASH' },
                            { label: '银行卡', value: 'CARD' },
                          ]"
                        />
                      </a-form-item>
                      <a-form-item label="选择卡项" required>
                        <a-select
                          v-model:value="cardForm.productId"
                          show-search
                          option-filter-prop="label"
                          placeholder="仅可选择总部启用中的卡项"
                          :options="cardProducts.map((p) => ({
                            label: `${p.productName} · ¥${formatAmount(p.facePrice)}`,
                            value: p.id,
                          }))"
                        />
                      </a-form-item>
                      <a-form-item label="备注">
                        <a-input v-model:value="cardForm.remark" placeholder="选填，如收款凭证号" />
                      </a-form-item>
                    </div>
                    <div class="flex justify-end gap-2">
                      <a-button @click="resetCard">重置</a-button>
                      <a-button type="primary" :loading="cardSubmitting" @click="submitCard">
                        确认收款并开卡
                      </a-button>
                    </div>
                  </a-form>
                </section>

                <section class="op-card">
                  <div class="op-title">
                    <IconifyIcon icon="lucide:receipt" class="size-4 text-emerald-600" />
                    开卡确认单
                  </div>
                  <template v-if="selectedProduct">
                    <a-descriptions :column="1" size="small" bordered>
                      <a-descriptions-item label="卡项">{{ selectedProduct.productName }}</a-descriptions-item>
                      <a-descriptions-item label="类型">
                        {{ selectedProduct.cardType === 'TIMES' ? '次卡' : '储值卡' }}
                      </a-descriptions-item>
                      <a-descriptions-item label="应收金额">
                        <span class="text-base font-semibold text-orange-600">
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
                    </a-descriptions>
                    <div class="mt-3 rounded bg-orange-50 p-3 text-xs text-orange-700">
                      开卡后卡项内容写入快照，总部后续调价不影响本卡。
                    </div>
                  </template>
                  <a-empty v-else description="请选择卡项后查看确认单" />
                </section>
              </div>
            </template>

            <div class="panel-tip">
              面板内操作与独立页面使用同一套接口和权限；总部调整价格或配置后，刷新即可获取最新数据。
            </div>
          </main>
        </div>
      </div>
    </div>
  </Teleport>
</template>

<style scoped>
.store-panel-mask {
  position: fixed;
  inset: 0;
  z-index: 1000;
  overflow-y: auto;
  background: #f4f7f5;
}

.panel-shell {
  display: flex;
  min-height: 100vh;
  background:
    radial-gradient(circle at 12% 0%, rgb(16 185 129 / 8%), transparent 42%),
    radial-gradient(circle at 88% 6%, rgb(20 184 166 / 6%), transparent 46%),
    #f4f7f5;
}

.panel-nav {
  position: sticky;
  top: 0;
  display: flex;
  flex: 0 0 172px;
  flex-direction: column;
  gap: 4px;
  width: 172px;
  height: 100vh;
  padding: 16px 10px;
  background: #fff;
  border-right: 1px solid #e8eeea;
}

.nav-brand {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 2px 6px 14px;
  border-bottom: 1px solid #f0f4f1;
}

.panel-logo {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 36px;
  height: 36px;
  color: #fff;
  background: linear-gradient(135deg, #10b981, #0d9488);
  border-radius: 10px;
  box-shadow: 0 4px 12px rgb(16 185 129 / 26%);
}

.nav-item {
  display: flex;
  gap: 10px;
  align-items: center;
  padding: 9px 12px;
  font-size: 13px;
  color: #4b5563;
  text-align: left;
  cursor: pointer;
  background: transparent;
  border: none;
  border-radius: 9px;
  transition: all 0.18s ease;
}

.nav-item:hover {
  color: #059669;
  background: #f2fbf6;
}

.nav-item.active {
  font-weight: 600;
  color: #059669;
  background: #ecfdf5;
}

.nav-spacer {
  flex: 1;
}

.nav-exit {
  color: #9ca3af;
}

.panel-main {
  flex: 1;
  min-width: 0;
}

.panel-head {
  position: sticky;
  top: 0;
  z-index: 2;
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  align-items: center;
  justify-content: space-between;
  padding: 12px 24px;
  background: rgb(255 255 255 / 92%);
  border-bottom: 1px solid #e8eeea;
  backdrop-filter: blur(10px);
}

.panel-body {
  max-width: 1440px;
  padding: 18px 24px 44px;
  margin: 0 auto;
}

.kpi-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(150px, 1fr));
  gap: 10px;
  margin-bottom: 18px;
}

.kpi-tile {
  padding: 12px 14px;
  cursor: pointer;
  background: #fff;
  border: 1px solid #e8eeea;
  border-radius: 12px;
  transition: all 0.2s ease;
}

.kpi-tile:hover {
  border-color: #a7f3d0;
  box-shadow: 0 8px 20px rgb(16 185 129 / 12%);
  transform: translateY(-1px);
}

.kpi-num {
  margin-top: 6px;
  font-size: 26px;
  font-weight: 600;
  line-height: 1.15;
  color: #1f2937;
}

.kpi-suffix {
  margin-left: 4px;
  font-size: 12px;
  font-weight: 400;
  color: #9ca3af;
}

.action-group {
  margin-bottom: 18px;
}

.group-title {
  display: flex;
  gap: 6px;
  align-items: center;
  margin-bottom: 10px;
  font-size: 14px;
  font-weight: 600;
  color: #374151;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: 10px;
}

.quick-tile {
  display: flex;
  gap: 12px;
  align-items: center;
  padding: 14px 16px;
  text-align: left;
  cursor: pointer;
  background: #fff;
  border: 1px solid #e8eeea;
  border-radius: 12px;
  transition: all 0.2s ease;
}

.quick-tile:hover {
  border-color: #6ee7b7;
  box-shadow: 0 8px 20px rgb(16 185 129 / 12%);
  transform: translateY(-1px);
}

.action-icon {
  display: flex;
  flex: 0 0 38px;
  align-items: center;
  justify-content: center;
  width: 38px;
  height: 38px;
  color: #059669;
  background: #ecfdf5;
  border-radius: 10px;
}

.action-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2937;
}

.action-desc {
  margin-top: 2px;
  font-size: 12px;
  color: #9ca3af;
}

.link-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(170px, 1fr));
  gap: 8px;
}

.link-tile {
  display: flex;
  gap: 8px;
  align-items: center;
  padding: 10px 12px;
  font-size: 13px;
  color: #4b5563;
  text-align: left;
  cursor: pointer;
  background: #fff;
  border: 1px solid #eef2ef;
  border-radius: 10px;
  transition: all 0.18s ease;
}

.link-tile:hover {
  color: #059669;
  border-color: #a7f3d0;
}

.op-card {
  padding: 16px 18px;
  background: #fff;
  border: 1px solid #e8eeea;
  border-radius: 12px;
}

.op-title {
  display: flex;
  gap: 6px;
  align-items: center;
  margin-bottom: 12px;
  font-size: 15px;
  font-weight: 600;
  color: #1f2937;
}

.op-sub {
  margin-left: 4px;
  font-size: 12px;
  font-weight: 400;
  color: #9ca3af;
}

.form-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(210px, 1fr));
  gap: 0 16px;
}

.panel-tip {
  padding: 10px 14px;
  margin-top: 16px;
  font-size: 12px;
  color: #6b7280;
  background: #fff;
  border: 1px dashed #d1fae5;
  border-radius: 10px;
}

@media (max-width: 860px) {
  .panel-shell {
    flex-direction: column;
  }

  .panel-nav {
    position: sticky;
    top: 0;
    z-index: 3;
    flex: none;
    flex-direction: row;
    width: 100%;
    height: auto;
    padding: 8px 10px;
    overflow-x: auto;
    border-right: none;
    border-bottom: 1px solid #e8eeea;
  }

  .nav-brand,
  .nav-spacer {
    display: none;
  }

  .nav-item {
    white-space: nowrap;
  }

  .panel-head,
  .panel-body {
    padding-right: 14px;
    padding-left: 14px;
  }
}
</style>
