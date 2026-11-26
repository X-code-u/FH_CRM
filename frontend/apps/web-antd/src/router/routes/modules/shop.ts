import type { RouteRecordRaw } from 'vue-router';

const HQ = ['HQ_ADMIN', 'HQ_OPS', 'HQ_FIN'];
const STORE_SIDE = ['FRANCHISEE_ADMIN', 'STORE_OP'];
const ALL = [...HQ, ...STORE_SIDE];

const routes: RouteRecordRaw[] = [
  {
    meta: {
      icon: 'lucide:calendar-clock',
      order: 4,
      title: '预约排班',
      authority: ALL,
    },
    name: 'Appointment',
    path: '/appointment',
    redirect: '/appointment/calendar',
    children: [
      {
        name: 'AppointmentCalendar',
        path: 'calendar',
        component: () => import('#/views/shop/appointment/Calendar.vue'),
        meta: { icon: 'lucide:calendar-days', title: '预约日历', authority: ALL },
      },
      {
        name: 'AppointmentList',
        path: 'list',
        component: () => import('#/views/shop/appointment/List.vue'),
        meta: { icon: 'lucide:list', title: '预约列表', authority: ALL },
      },
      {
        name: 'AppointmentSchedule',
        path: 'schedule',
        component: () => import('#/views/shop/appointment/Schedule.vue'),
        meta: { icon: 'lucide:clock', title: '排班设置', authority: STORE_SIDE },
      },
      {
        name: 'AppointmentResource',
        path: 'resource',
        component: () => import('#/views/shop/appointment/Resource.vue'),
        meta: {
          icon: 'lucide:door-open',
          title: '资源设置',
          authority: STORE_SIDE,
        },
      },
      {
        name: 'AppointmentOverview',
        path: 'overview',
        component: () => import('#/views/shop/appointment/Overview.vue'),
        meta: {
          icon: 'lucide:layout-dashboard',
          title: '预约总览',
          authority: ALL,
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:layers',
      order: 5,
      title: '套餐管理',
      authority: STORE_SIDE,
    },
    name: 'Package',
    path: '/package',
    component: () => import('#/views/shop/Package.vue'),
  },
  {
    meta: {
      icon: 'lucide:clipboard-check',
      order: 6,
      title: '核销管理',
      authority: STORE_SIDE,
    },
    name: 'Writeoff',
    path: '/writeoff',
    component: () => import('#/views/shop/Writeoff.vue'),
  },
  {
    meta: {
      icon: 'lucide:users',
      order: 7,
      title: '人员管理',
      authority: STORE_SIDE,
    },
    name: 'Staff',
    path: '/staff',
    component: () => import('#/views/shop/Staff.vue'),
  },
  {
    meta: {
      icon: 'lucide:users',
      order: 8,
      title: '会员管理',
      authority: ALL,
    },
    name: 'Member',
    path: '/member',
    redirect: '/member/list',
    children: [
      {
        name: 'MemberList',
        path: 'list',
        component: () => import('#/views/member/List.vue'),
        meta: { icon: 'lucide:contact', title: '会员档案', authority: ALL },
      },
      {
        name: 'MemberOpen',
        path: 'open',
        component: () => import('#/views/member/Open.vue'),
        meta: {
          icon: 'lucide:credit-card',
          title: '开卡收银',
          authority: STORE_SIDE,
        },
      },
      {
        name: 'MemberCards',
        path: 'cards',
        component: () => import('#/views/member/Cards.vue'),
        meta: { icon: 'lucide:wallet', title: '会员卡台账', authority: ALL },
      },
      {
        name: 'MemberRefundAudit',
        path: 'refund-audit',
        component: () => import('#/views/member/RefundAudit.vue'),
        meta: {
          icon: 'lucide:clipboard-check',
          title: '退卡审批',
          authority: ['HQ_ADMIN', 'HQ_FIN'],
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:layers',
      order: 9,
      title: '卡项目录',
      authority: HQ,
    },
    name: 'CardProduct',
    path: '/card-product',
    component: () => import('#/views/member/CardProduct.vue'),
  },
  {
    meta: {
      icon: 'lucide:shopping-cart',
      order: 10,
      title: '采购管理',
      authority: STORE_SIDE,
    },
    name: 'Purchase',
    path: '/purchase',
    children: [
      {
        name: 'PurchaseCreate',
        path: 'create',
        component: () => import('#/views/shop/Purchase.vue'),
        meta: { icon: 'lucide:file-plus', title: '采购', authority: STORE_SIDE },
      },
      {
        name: 'PurchaseOrders',
        path: 'orders',
        component: () => import('#/views/shop/Order.vue'),
        meta: {
          icon: 'lucide:receipt-text',
          title: '订单管理',
          authority: STORE_SIDE,
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:clipboard-check',
      order: 20,
      title: '审批中心',
      authority: HQ,
    },
    name: 'Approval',
    path: '/approval',
    component: () => import('#/views/shop/Order.vue'),
  },
  {
    meta: {
      icon: 'lucide:wallet',
      order: 30,
      title: '财务管理',
      authority: ALL,
    },
    name: 'Finance',
    path: '/finance',
    redirect: '/finance/overview',
    children: [
      {
        name: 'FinanceOverview',
        path: 'overview',
        component: () => import('#/views/finance/Index.vue'),
        meta: { icon: 'lucide:layout-dashboard', title: '财务概览', authority: ALL },
      },
      {
        name: 'FinanceOrders',
        path: 'orders',
        component: () => import('#/views/finance/Order.vue'),
        meta: {
          icon: 'lucide:receipt-text',
          title: '订单管理',
          authority: STORE_SIDE,
        },
      },
      {
        name: 'FinanceReimburse',
        path: 'reimburse',
        component: () => import('#/views/finance/Reimburse.vue'),
        meta: { icon: 'lucide:receipt', title: '报销', authority: STORE_SIDE },
      },
      {
        name: 'FinanceReimburseAudit',
        path: 'reimburse-audit',
        component: () => import('#/views/finance/ReimburseAudit.vue'),
        meta: {
          icon: 'lucide:clipboard-check',
          title: '报销审批',
          authority: ['HQ_ADMIN', 'HQ_FIN'],
        },
      },
      {
        name: 'FinanceHqOrders',
        path: 'hq-orders',
        component: () => import('#/views/finance/HqOrder.vue'),
        meta: {
          icon: 'lucide:receipt-text',
          title: '订单管理',
          authority: ['HQ_ADMIN', 'HQ_FIN'],
        },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:graduation-cap',
      order: 60,
      title: '培训管理',
      authority: ALL,
    },
    name: 'Training',
    path: '/training',
    children: [
      {
        name: 'TrainingTechnique',
        path: 'technique',
        component: () => import('#/views/training/Technique.vue'),
        meta: { icon: 'lucide:hand', title: '手法培训', authority: ALL },
      },
      {
        name: 'TrainingReception',
        path: 'reception',
        component: () => import('#/views/training/Reception.vue'),
        meta: { icon: 'lucide:messages-square', title: '接待培训', authority: ALL },
      },
    ],
  },
  {
    meta: {
      icon: 'lucide:book-open',
      order: 70,
      title: '知识库',
      authority: ALL,
    },
    name: 'Knowledge',
    path: '/knowledge',
    children: [
      {
        name: 'KnowledgeTraining',
        path: 'training',
        component: () => import('#/views/knowledge/Training.vue'),
        meta: { icon: 'lucide:notebook-text', title: '培训知识', authority: ALL },
      },
    ],
  },
];

export default routes;
