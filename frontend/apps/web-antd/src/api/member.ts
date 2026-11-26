import type { PageResult } from './shop';

import { requestClient } from '#/api/request';

// ---------- 会员档案 ----------
export interface MemberRow {
  id: number;
  memberNo: string;
  storeId: number;
  storeName?: string;
  name: string;
  phone: string;
  gender?: string;
  birthday?: string;
  source?: string;
  beautician?: string;
  remark?: string;
  status?: string;
  cardCount?: number;
  createdAt?: string;
}

export interface MemberPayload {
  storeId?: number;
  name: string;
  phone: string;
  gender?: string;
  birthday?: string;
  source?: string;
  beautician?: string;
  remark?: string;
}

export function getMemberPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<MemberRow>>('/member/page', { params });
}

export function getMemberByPhoneApi(phone: string) {
  return requestClient.get<MemberRow | null>('/member/by-phone', { params: { phone } });
}

export function createMemberApi(data: MemberPayload) {
  return requestClient.post<number>('/member', data);
}

export function updateMemberApi(id: number, data: MemberPayload) {
  return requestClient.put(`/member/${id}`, data);
}

// ---------- 卡项目录 ----------
export interface CardProductRow {
  id: number;
  productCode: string;
  productName: string;
  /** TIMES 次卡 / SAVED_VALUE 储值卡 */
  cardType: 'SAVED_VALUE' | 'TIMES';
  facePrice: number | string;
  baseAmount: number | string;
  giftAmount: number | string;
  totalTimes: number;
  giftTimes: number;
  validMonths: number;
  commissionRate: number | string;
  serviceCommissionRate: number | string;
  status: 'DISABLED' | 'ENABLED';
  remark?: string;
}

export type CardProductPayload = Omit<
  CardProductRow,
  'id' | 'productCode' | 'status'
>;

export function getCardProductPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<CardProductRow>>('/card-product/page', {
    params,
  });
}

export function getCardProductOptionsApi() {
  return requestClient.get<CardProductRow[]>('/card-product/options');
}

export function createCardProductApi(data: CardProductPayload) {
  return requestClient.post<number>('/card-product', data);
}

export function updateCardProductApi(id: number, data: CardProductPayload) {
  return requestClient.put(`/card-product/${id}`, data);
}

export function changeCardProductStatusApi(id: number, enabled: boolean) {
  return requestClient.put(`/card-product/${id}/status`, { enabled });
}

// ---------- 会员卡 ----------
export interface MemberCardRow {
  id: number;
  cardNo: string;
  memberId: number;
  memberName: string;
  memberPhone: string;
  storeId: number;
  storeName?: string;
  productId: number;
  productName: string;
  cardType: 'SAVED_VALUE' | 'TIMES';
  facePrice?: number | string;
  paymentMethod?: string;
  initAmount?: number | string;
  initGiftAmount?: number | string;
  balance: number | string;
  totalTimes: number;
  giftTimes: number;
  remainTimes: number;
  remainGiftTimes: number;
  status: 'ACTIVE' | 'CLOSED' | 'EXPIRED' | 'REFUNDING';
  expireDate?: string;
  openedAt?: string;
  remark?: string;
}

export interface MemberCardFlowRow {
  id: number;
  flowType: 'CONSUME' | 'EXTEND' | 'OPEN' | 'REFUND' | 'TRANSFER';
  timesChange: number;
  giftTimesChange: number;
  amountChange: number | string;
  balanceAfter: number | string;
  remainTimesAfter: number;
  remainGiftTimesAfter: number;
  serviceName?: string;
  beautician?: string;
  bizNo?: string;
  remark?: string;
  createdAt?: string;
}

export interface MemberCardDetail {
  card: MemberCardRow;
  flows: MemberCardFlowRow[];
}

export function getMemberCardPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<MemberCardRow>>('/member-card/page', {
    params,
  });
}

export function getMemberCardDetailApi(id: number) {
  return requestClient.get<MemberCardDetail>(`/member-card/${id}`);
}

export function openMemberCardApi(data: {
  storeId?: number;
  requestNo: string;
  productId: number;
  memberId?: number;
  memberName?: string;
  phone: string;
  gender?: string;
  source?: string;
  beautician?: string;
  paymentMethod?: string;
  remark?: string;
}) {
  return requestClient.post<number>('/member-card/open', data);
}

export function consumeMemberCardApi(data: {
  cardId: number;
  requestNo: string;
  times?: number;
  amount?: number;
  serviceName?: string;
  beautician: string;
  remark?: string;
}) {
  return requestClient.post<number>('/member-card/consume', data);
}

export function extendMemberCardApi(data: { cardId: number; months: number }) {
  return requestClient.post<string>('/member-card/extend', data);
}

export function transferMemberCardApi(data: {
  cardId: number;
  phone: string;
  memberName?: string;
}) {
  return requestClient.post<number>('/member-card/transfer', data);
}

// ---------- 退卡申请与审批 ----------
export interface CardRefundRow {
  id: number;
  refundNo: string;
  cardId: number;
  cardNo: string;
  memberName: string;
  memberPhone: string;
  storeId: number;
  storeName?: string;
  cardType: 'SAVED_VALUE' | 'TIMES';
  productName: string;
  facePrice: number | string;
  remainTimes: number;
  remainGiftTimes: number;
  unitPrice: number | string;
  balance: number | string;
  initGiftAmount: number | string;
  refundAmount: number | string;
  reason?: string;
  status: 'CONFIRMED' | 'PENDING' | 'REJECTED';
  rejectReason?: string;
  reviewedAt?: string;
  createdAt?: string;
}

export function applyCardRefundApi(data: {
  cardId: number;
  requestNo: string;
  reason?: string;
}) {
  return requestClient.post<string>('/member-card/refund', data);
}

export function getCardRefundPageApi(params: Record<string, any>) {
  return requestClient.get<PageResult<CardRefundRow>>(
    '/member-card/refund/page',
    { params },
  );
}

export function approveCardRefundApi(id: number) {
  return requestClient.put(`/member-card/refund/${id}/approve`);
}

export function rejectCardRefundApi(id: number, reason: string) {
  return requestClient.put(`/member-card/refund/${id}/reject`, { reason });
}
