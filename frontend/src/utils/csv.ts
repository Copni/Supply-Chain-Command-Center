export interface CsvColumn<T> {
  label: string
  value: (row: T) => string | number | boolean | null | undefined
}

function escape(value: string | number | boolean | null | undefined): string {
  const text = value === null || value === undefined ? '' : String(value)
  return /[",;\n]/.test(text) ? `"${text.replace(/"/g, '""')}"` : text
}

/** Builds a CSV file (UTF-8 with BOM so Excel reads accents) and starts the download. */
export function downloadCsv<T>(fileName: string, rows: T[], columns: CsvColumn<T>[]): void {
  const lines = [columns.map((column) => escape(column.label)).join(',')]
  for (const row of rows) lines.push(columns.map((column) => escape(column.value(row))).join(','))
  const blob = new Blob([`﻿${lines.join('\n')}`], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = fileName
  link.click()
  URL.revokeObjectURL(url)
}
