<script lang="ts" setup>
import { IconifyIcon } from '@vben/icons';

withDefaults(
  defineProps<{
    icon?: string;
    label: string;
    tip?: string;
    tone?: 'amber' | 'emerald' | 'indigo' | 'rose' | 'sky' | 'violet';
    value: number | string;
  }>(),
  {
    icon: 'lucide:activity',
    tip: '',
    tone: 'emerald',
  },
);
</script>

<template>
  <div class="stat-card" :class="`tone-${tone}`">
    <div class="stat-icon">
      <IconifyIcon :icon="icon" class="size-5" />
    </div>
    <div class="min-w-0 flex-1">
      <div class="stat-label">{{ label }}</div>
      <div class="stat-value">{{ value }}</div>
      <div v-if="tip" class="stat-tip">{{ tip }}</div>
    </div>
  </div>
</template>

<style scoped>
.stat-card {
  display: flex;
  gap: 12px;
  align-items: flex-start;
  padding: 16px 18px;
  overflow: hidden;
  background: #fff;
  border: 1px solid #eef2f0;
  border-radius: 14px;
  transition:
    box-shadow 0.25s ease,
    transform 0.25s ease;
}

.stat-card:hover {
  box-shadow: 0 10px 24px rgb(15 118 110 / 10%);
  transform: translateY(-2px);
}

.stat-icon {
  display: flex;
  flex: none;
  align-items: center;
  justify-content: center;
  width: 40px;
  height: 40px;
  color: #fff;
  border-radius: 12px;
}

.stat-label {
  overflow: hidden;
  font-size: 13px;
  color: #6b7280;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.stat-value {
  margin-top: 6px;
  font-size: 23px;
  font-weight: 600;
  color: #1f2937;
  line-height: 1.15;
  word-break: break-all;
}

.stat-tip {
  margin-top: 4px;
  font-size: 12px;
  color: #9ca3af;
}

.tone-emerald .stat-icon {
  background: linear-gradient(135deg, #34d399, #0d9488);
  box-shadow: 0 6px 14px rgb(16 185 129 / 26%);
}

.tone-sky .stat-icon {
  background: linear-gradient(135deg, #38bdf8, #0284c7);
  box-shadow: 0 6px 14px rgb(14 165 233 / 26%);
}

.tone-indigo .stat-icon {
  background: linear-gradient(135deg, #818cf8, #4f46e5);
  box-shadow: 0 6px 14px rgb(99 102 241 / 26%);
}

.tone-violet .stat-icon {
  background: linear-gradient(135deg, #a78bfa, #7c3aed);
  box-shadow: 0 6px 14px rgb(139 92 246 / 26%);
}

.tone-amber .stat-icon {
  background: linear-gradient(135deg, #fbbf24, #d97706);
  box-shadow: 0 6px 14px rgb(245 158 11 / 26%);
}

.tone-rose .stat-icon {
  background: linear-gradient(135deg, #fb7185, #e11d48);
  box-shadow: 0 6px 14px rgb(244 63 94 / 26%);
}
</style>
