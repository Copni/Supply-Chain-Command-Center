<script setup lang="ts" generic="T extends object">
import type { Column } from './table'

/**
 * Generic table. A cell shows `row[key]` unless a `cell-<key>` slot is given:
 *   <template #cell-status="{ row }"><StatusBadge … /></template>
 */
const props = defineProps<{
  columns: Column[]
  rows: T[]
  rowKey: (row: T) => string | number
  emptyTitle?: string
  emptyMessage?: string
  rowClass?: (row: T) => string | undefined
  clickable?: boolean
}>()
const emit = defineEmits<{ rowClick: [row: T] }>()

function cell(row: T, key: string): unknown {
  return (row as Record<string, unknown>)[key]
}

function onRow(row: T) {
  if (props.clickable) emit('rowClick', row)
}
</script>

<template>
  <div class="table-wrap">
    <table v-if="rows.length" class="table">
      <thead>
        <tr>
          <th
            v-for="column in columns"
            :key="column.key"
            :class="[column.align ? `align-${column.align}` : '', { optional: column.optional }]"
            :style="{ width: column.width }"
            scope="col"
          >
            {{ column.label }}
          </th>
        </tr>
      </thead>
      <tbody>
        <tr
          v-for="row in rows"
          :key="rowKey(row)"
          :class="[rowClass?.(row), { clickable }]"
          :tabindex="clickable ? 0 : undefined"
          @click="onRow(row)"
          @keydown.enter="onRow(row)"
        >
          <td
            v-for="column in columns"
            :key="column.key"
            :class="[column.align ? `align-${column.align}` : '', { optional: column.optional }]"
            :data-label="column.label"
          >
            <slot :name="`cell-${column.key}`" :row="row" :value="cell(row, column.key)">
              {{ cell(row, column.key) ?? '—' }}
            </slot>
          </td>
        </tr>
      </tbody>
    </table>
    <slot v-else name="empty">
      <div class="empty">
        <strong>{{ emptyTitle ?? 'Nothing to show' }}</strong>
        <p v-if="emptyMessage" class="muted">{{ emptyMessage }}</p>
      </div>
    </slot>
  </div>
</template>

<style scoped>
.table-wrap {
  overflow-x: auto;
}
.table {
  width: 100%;
  border-collapse: collapse;
}
th {
  position: sticky;
  top: 0;
  padding: 9px 12px;
  background: var(--surface-2);
  border-bottom: 1px solid var(--border);
  color: var(--text-muted);
  font-size: 12px;
  font-weight: 600;
  text-align: left;
  text-transform: uppercase;
  letter-spacing: 0.03em;
  white-space: nowrap;
}
td {
  padding: 10px 12px;
  border-bottom: 1px solid var(--border);
  vertical-align: middle;
}
tbody tr:last-child td {
  border-bottom: none;
}
.align-right {
  text-align: right;
  font-variant-numeric: tabular-nums;
}
.align-center {
  text-align: center;
}
.clickable {
  cursor: pointer;
}
.clickable:hover,
.clickable:focus-visible {
  background: var(--surface-2);
  outline: none;
}
tr.row-danger td:first-child {
  box-shadow: inset 3px 0 0 var(--danger);
}
tr.row-warning td:first-child {
  box-shadow: inset 3px 0 0 var(--warning);
}
tr.row-muted td {
  color: var(--text-faint);
}
.empty {
  padding: 32px 16px;
  text-align: center;
}

@media (max-width: 720px) {
  .optional {
    display: none;
  }
  th,
  td {
    padding: 8px;
  }
}
</style>
