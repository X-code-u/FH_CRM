import type { PageResult } from './shop';

import { requestClient } from '#/api/request';

// ---------- 类型 ----------
export type AppointmentStatus =
  | 'ARRIVED'
  | 'BOOKED'
  | 'CANCELLED'
  | 'COMPLETED'
  | 'NO_SHOW'
  | 'SERVING';

export interface AppointmentRow {
  id: number;
  appointmentNo: string;
  storeId: number;
  storeName?: string;
  memberId?: number;
  customerName: string;
  customerPhone?: string;
  packageId?: number;
  packageName: string;
  durationMinutes: number;
  price?: number | string;
  staffId: number;
  staffName: string;
  roomId?: number;
  roomName?: string;
  appointDate: string;
  startTime: string;
  endTime: string;
  status: AppointmentStatus;
  source?: string;
  remark?: string;
  cancelReason?: string;
  writeoffId?: number;
  writeoffNo?: string;
  createdAt?: string;
}

export interface BusinessHourRow {
  weekday: number;
  openTime: string;
  closeTime: string;
  closed: boolean;
}

export interface RoomRow {
  id: number;
  storeId: number;
  roomName: string;
  roomType: 'BED' | 'ROOM';
  status: 'DISABLED' | 'ENABLED';
  sortNo: number;
}

export interface ScheduleRow {
  id?: number;
  staffId: number;
  workDate: string;
  startTime: string;
  endTime: string;
  status: 'REST' | 'WORK';
}

export interface StaffOption {
  id: number;
  staffName: string;
  roleType?: string;
  status?: string;
}

export interface CalendarData {
  storeId: number;
  storeName?: string;
  view: 'day' | 'week';
  startDate: string;
  endDate: string;
  hours: BusinessHourRow[];
  staff: StaffOption[];
  schedules: ScheduleRow[];
  rooms: RoomRow[];
  appointments: AppointmentRow[];
}

export interface OverviewData {
  date: string;
  total: number;
  arrived: number;
  completed: number;
  noShow: number;
  active: number;
  arrivedRate: number | string;
  noShowRate: number | string;
}

export interface AppointmentPayload {
  storeId?: number;
  requestNo: string;
  memberId?: number;
  customerName: string;
  customerPhone?: string;
  packageId: number;
  durationMinutes?: number;
  staffId: number;
  roomId?: number;
  appointDate: string;
  startTime: string;
  source?: string;
  remark?: string;
}

// ---------- 预约 ----------
export function getAppointmentCalendarApi(params: Record<string, any>) {
  return requestClient.get<CalendarData>('/appointment/calendar', { params });
}

export function getAppointmentPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<AppointmentRow>>('/appointment/page', { params });
}

export function getAppointmentDetailApi(id: number) {
  return requestClient.get<AppointmentRow>(`/appointment/${id}`);
}

export function createAppointmentApi(data: AppointmentPayload) {
  return requestClient.post<number>('/appointment', data);
}

export function updateAppointmentApi(id: number, data: AppointmentPayload) {
  return requestClient.put(`/appointment/${id}`, data);
}

export function changeAppointmentStatusApi(
  id: number,
  action: 'ARRIVE' | 'CANCEL' | 'COMPLETE' | 'NO_SHOW' | 'START',
  reason?: string,
) {
  return requestClient.put(`/appointment/${id}/status`, { action, reason });
}

export function getAppointmentAvailabilityApi(params: Record<string, any>) {
  return requestClient.get<{ endTime: string; startTime: string }[]>(
    '/appointment/availability',
    { params },
  );
}

export function getAppointmentOverviewApi(params: Record<string, any>) {
  return requestClient.get<OverviewData>('/appointment/overview', { params });
}

// ---------- 营业时间 ----------
export function getBusinessHoursApi(params?: Record<string, any>) {
  return requestClient.get<BusinessHourRow[]>('/store/business-hours', { params });
}

export function saveBusinessHoursApi(data: {
  hours: BusinessHourRow[];
  storeId?: number;
}) {
  return requestClient.put('/store/business-hours', data);
}

// ---------- 房间/床位 ----------
export function getRoomListApi(params?: Record<string, any>) {
  return requestClient.get<RoomRow[]>('/room/list', { params });
}

export function createRoomApi(data: Partial<RoomRow>) {
  return requestClient.post<number>('/room', data);
}

export function updateRoomApi(id: number, data: Partial<RoomRow>) {
  return requestClient.put(`/room/${id}`, data);
}

export function changeRoomStatusApi(id: number, enabled: boolean) {
  return requestClient.put(`/room/${id}/status`, { enabled });
}

// ---------- 员工排班 ----------
export function getStaffScheduleApi(params: Record<string, any>) {
  return requestClient.get<ScheduleRow[]>('/staff-schedule', { params });
}

export function saveStaffScheduleApi(data: {
  items: ScheduleRow[];
  storeId?: number;
}) {
  return requestClient.put('/staff-schedule', data);
}
