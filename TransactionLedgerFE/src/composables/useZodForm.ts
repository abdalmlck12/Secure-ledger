import { computed, nextTick, reactive, ref, watch } from 'vue'
import type { z } from 'zod'

export type FormErrors = Record<string, string>

export function useZodForm<TInput extends Record<string, string>, TOutput>(
  schema: z.ZodType<TOutput, z.ZodTypeDef, TInput>,
  initialValues: TInput,
) {
  const values = reactive({ ...initialValues }) as TInput
  const touched = reactive<Record<string, boolean>>({})
  const submitAttempted = ref(false)
  const serverErrors = ref<FormErrors>({})

  const parsed = computed(() => schema.safeParse(values))

  const clientErrors = computed<FormErrors>(() => {
    const result = parsed.value
    if (result.success) return {}
    const found: FormErrors = {}
    for (const issue of result.error.issues) {
      const field = String(issue.path[0] ?? '')
      if (!(field in found)) found[field] = issue.message 
    }
    return found
  })

  const errors = computed<FormErrors>(() => {
    const visible: FormErrors = {}
    for (const [field, message] of Object.entries(clientErrors.value)) {
      if (submitAttempted.value || touched[field]) visible[field] = message
    }
    return { ...visible, ...serverErrors.value }
  })

  const isValid = computed(() => parsed.value.success)

  watch(values, () => {
    serverErrors.value = {}
  }, { deep: true })

  function touch(field: keyof TInput & string): void {
    touched[field] = true
  }

  function setServerErrors(next: FormErrors): void {
    serverErrors.value = { ...next }
  }

  function handleSubmit(onValid: (data: TOutput) => Promise<void> | void) {
    return async (): Promise<void> => {
      submitAttempted.value = true
      serverErrors.value = {}
      const result = parsed.value
      if (!result.success) {
        await nextTick()
        document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
        return
      }
      await onValid(result.data)
    }
  }

  function reset(next: TInput = initialValues): void {
    Object.assign(values, next)
    for (const key of Object.keys(touched)) delete touched[key]
    submitAttempted.value = false
    serverErrors.value = {}
  }

  return { values, errors, isValid, touch, handleSubmit, setServerErrors, reset }
}
