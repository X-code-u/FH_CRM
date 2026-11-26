import { requestClient } from '#/api/request';

export interface PackageRank {
  packageName: string;
  writeoffCount: number;
  revenue: number | string;
}

export interface ProductRank {
  materialId: number;
  materialName: string;
  imageUrl?: string;
  unit?: string;
  qty: number | string;
}

export interface BeauticianRank {
  beautician: string;
  writeoffCount: number;
  revenue: number | string;
}

export interface WriteoffDashboard {
  totalWriteoffs: number;
  totalRevenue: number | string;
  totalQty: number | string;
  packages: PackageRank[];
  products: ProductRank[];
  beauticians: BeauticianRank[];
}

export type DashboardRange = 'custom' | 'month' | 'today' | 'week' | 'year';

export interface DashboardParams {
  range: DashboardRange;
  startDate?: string;
  endDate?: string;
}

export function getWriteoffDashboardApi(params: DashboardParams) {
  return requestClient.get<WriteoffDashboard>('/report/writeoff-dashboard', {
    params,
  });
}

export interface ReconciliationParams {
  startDate?: string;
  endDate?: string;
}

export interface FranchiseeSummary {
  franchiseeId: number;
  franchiseeCode?: string;
  franchiseeName?: string;
  orderCount: number;
  totalAmount: number | string;
}

export interface StoreSummary {
  storeId: number;
  storeCode?: string;
  storeName?: string;
  franchiseeName?: string;
  orderCount: number;
  totalAmount: number | string;
}

export interface MaterialSummary {
  materialId: number;
  materialName?: string;
  spec?: string;
  unit?: string;
  totalQty: number | string;
  totalAmount: number | string;
}

export interface ReconciliationData {
  orderCount: number;
  storeCount: number;
  franchiseeCount: number;
  totalAmount: number | string;
  franchisees: FranchiseeSummary[];
  stores: StoreSummary[];
  materials: MaterialSummary[];
}

export function getReconciliationApi(params: ReconciliationParams) {
  return requestClient.get<ReconciliationData>('/report/reconciliation', {
    params,
  });
}

/** 导出对账 Excel（汇总页 + 明细页），浏览器直接下载 */
export async function downloadReconciliationApi(params: ReconciliationParams) {
  const blob = await requestClient.get<Blob>('/report/reconciliation/export', {
    params,
    responseReturn: 'body',
    responseType: 'blob',
  });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `供货对账_${params.endDate ?? ''}.xlsx`;
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

export interface SupplyMaterialRank {
  materialId: number;
  materialName?: string;
  spec?: string;
  unit?: string;
  totalQty: number | string;
  totalAmount: number | string;
}

export interface SupplyWarningStore {
  storeId: number;
  storeCode?: string;
  storeName?: string;
  warningCount: number;
  materialNames?: string;
}

export interface SupplyWarningMaterial {
  storeCode?: string;
  storeName?: string;
  materialName?: string;
  spec?: string;
  unit?: string;
  currentQty: number | string;
  warnMinQty: number | string;
}

export interface SupplyDashboard {
  /** HQ=总部视图，FRANCHISEE=加盟商视图，STORE=门店账号 */
  viewType: 'FRANCHISEE' | 'HQ' | 'STORE';
  franchiseeNormal?: number;
  franchiseeFrozen?: number;
  storeJoin?: number;
  storeDirect?: number;
  storeActive?: number;
  storeInactive?: number;
  orderCount: number;
  totalAmount: number | string;
  pendingOrderCount?: number;
  materialRank: SupplyMaterialRank[];
  warningStores: SupplyWarningStore[];
  warningMaterials: SupplyWarningMaterial[];
}

export function getSupplyDashboardApi(params: ReconciliationParams) {
  return requestClient.get<SupplyDashboard>('/report/supply-dashboard', {
    params,
  });
}
