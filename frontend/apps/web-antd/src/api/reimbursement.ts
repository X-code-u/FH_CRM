import { requestClient } from '#/api/request';

export interface ReimburseVoucher {
  id?: number;
  fileUrl: string;
  fileName?: string;
}

export interface Reimbursement {
  id: number;
  reimbursementNo: string;
  storeId: number;
  storeCode?: string;
  storeName?: string;
  /** 报销月份 yyyy-MM */
  reimburseMonth: string;
  itemName: string;
  amount: number | string;
  remark?: string;
  status: 'CANCELLED' | 'CONFIRMED' | 'PENDING';
  rejectReason?: string;
  voucherCount?: number;
  reviewedAt?: string;
  createdAt?: string;
}

export interface ReimbursementDetail {
  record: Reimbursement;
  vouchers: Required<ReimburseVoucher>[];
}

export function uploadVoucherApi(file: File) {
  const form = new FormData();
  form.append('file', file);
  return requestClient.post<{ name: string; url: string }>('/files/upload', form);
}

export function createReimbursementApi(data: {
  amount: number;
  itemName: string;
  month: string;
  remark?: string;
  vouchers: Array<{ name?: string; url: string }>;
}) {
  return requestClient.post<string>('/finance/reimburse', data);
}

export function getReimbursementPageApi(params: Record<string, any>) {
  return requestClient.get<{ records: Reimbursement[]; total: number }>(
    '/finance/reimburse/page',
    { params },
  );
}

export function getReimbursementDetailApi(id: number) {
  return requestClient.get<ReimbursementDetail>(`/finance/reimburse/${id}`);
}

export function approveReimbursementApi(id: number) {
  return requestClient.put(`/finance/reimburse/${id}/approve`);
}

export function rejectReimbursementApi(id: number, reason: string) {
  return requestClient.put(`/finance/reimburse/${id}/reject`, { reason });
}
