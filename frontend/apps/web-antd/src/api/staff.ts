import type { PageResult } from './shop';

import { requestClient } from '#/api/request';

export interface StaffRow {
  id: number;
  storeId: number;
  storeName?: string;
  staffName: string;
  roleType: 'BEAUTICIAN' | 'MANAGER';
  phone?: string;
  status: 'DISABLED' | 'ENABLED';
  createdAt?: string;
}

export interface StaffPayload {
  storeId?: number;
  staffName: string;
  roleType: 'BEAUTICIAN' | 'MANAGER';
  phone?: string;
}

export function getStaffPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<StaffRow>>('/staff/page', { params });
}

export function createStaffApi(data: StaffPayload) {
  return requestClient.post<number>('/staff', data);
}

export function updateStaffApi(id: number, data: StaffPayload) {
  return requestClient.put(`/staff/${id}`, data);
}

export function changeStaffStatusApi(id: number, enabled: boolean) {
  return requestClient.put(`/staff/${id}/status`, { enabled });
}
