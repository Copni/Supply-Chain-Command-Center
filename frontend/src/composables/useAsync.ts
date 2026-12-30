import { ref, shallowRef, type Ref } from 'vue'
import { ApiError, toApiError } from '@/api/http'

/**
 * Loads data with loading and error state. On failure `data` is cleared:
 * a screen never shows partial or stale data next to an error (UC14 A3).
 */
export function useAsync<T>(loader: () => Promise<T>, options: { immediate?: boolean } = {}) {
  const data = shallowRef<T | null>(null) as Ref<T | null>
  const error = ref<ApiError | null>(null)
  const loading = ref(false)
  let generation = 0

  async function run(): Promise<T | null> {
    const ticket = ++generation
    loading.value = true
    error.value = null
    try {
      const result = await loader()
      if (ticket === generation) data.value = result
      return result
    } catch (caught) {
      if (ticket === generation) {
        data.value = null
        error.value = toApiError(caught)
      }
      return null
    } finally {
      if (ticket === generation) loading.value = false
    }
  }

  if (options.immediate !== false) void run()
  return { data, error, loading, run }
}

/** Wraps a write action (save, delete…) with a busy flag and a field-error aware error. */
export function useAction<A extends unknown[], R>(action: (...args: A) => Promise<R>) {
  const busy = ref(false)
  const error = ref<ApiError | null>(null)

  async function execute(...args: A): Promise<R | undefined> {
    busy.value = true
    error.value = null
    try {
      return await action(...args)
    } catch (caught) {
      error.value = toApiError(caught)
      return undefined
    } finally {
      busy.value = false
    }
  }

  function reset() {
    error.value = null
  }

  return { busy, error, execute, reset }
}
