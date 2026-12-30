export interface Column {
  key: string
  label: string
  align?: 'left' | 'right' | 'center'
  width?: string
  /** Hidden on narrow screens. */
  optional?: boolean
}
