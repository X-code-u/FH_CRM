import type { RouteRecordRaw } from 'vue-router';

const ALL = ['HQ_ADMIN', 'HQ_OPS', 'HQ_FIN', 'FRANCHISEE_ADMIN', 'STORE_OP'];

const routes: RouteRecordRaw[] = [
  {
    meta: {
      icon: 'lucide:file-spreadsheet',
      order: 40,
      title: '报表对账',
      authority: ALL,
    },
    name: 'Report',
    path: '/report',
    redirect: '/report/supply',
    children: [
      {
        name: 'ReportSupply',
        path: 'supply',
        component: () => import('#/views/report/Supply.vue'),
        meta: { icon: 'lucide:table', title: '供货对账', authority: ALL },
      },
    ],
  },
];

export default routes;
