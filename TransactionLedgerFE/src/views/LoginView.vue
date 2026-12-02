<script setup lang="ts">
import { ApiError } from '@/api/errors'
import BaseButton from '@/components/ui/BaseButton.vue'
import BaseInput from '@/components/ui/BaseInput.vue'
import BrandMark from '@/components/ui/BrandMark.vue'
import ErrorAlert from '@/components/ui/ErrorAlert.vue'
import { validateOnBlurThenOnInput } from '@/composables/validationTriggers'
import { loginFormSchema } from '@/schemas/auth'
import { useAuthStore } from '@/stores/auth'
import { safeRedirect } from '@/utils/redirect'
import { toTypedSchema } from '@vee-validate/zod'
import { useForm } from 'vee-validate'
import { nextTick, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()

const { defineField, errors, handleSubmit, isSubmitting, setErrors } = useForm({
  validationSchema: toTypedSchema(loginFormSchema),
  initialValues: { email: '', password: '' },
})
const [email, emailAttrs] = defineField('email', validateOnBlurThenOnInput)
const [password, passwordAttrs] = defineField('password', validateOnBlurThenOnInput)

const formError = ref<string | null>(null)
const showPassword = ref(false)

const submit = handleSubmit(
  async (credentials) => {
    formError.value = null
    try {
      await auth.login(credentials)
      await router.replace(safeRedirect(route.query.redirect))
    } catch (error) {
      const apiError = error instanceof ApiError ? error : new ApiError(0, 'Something unexpected happened. Please try again.')
      setErrors(apiError.fieldErrors as Partial<Record<'email' | 'password', string>>)
      formError.value = apiError.message
      if (apiError.status === 401) password.value = ''
    }
  },
  async () => {
    await nextTick()
    document.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus()
  },
)
</script>

<template>
  <main class="flex min-h-screen items-center justify-center px-4 py-12">
    <div class="w-full max-w-md">
      <div class="mb-8 flex flex-col items-center text-center">
        <BrandMark />
        <h1 class="mt-5 text-2xl font-semibold tracking-tight text-slate-900">Sign in to Secure Ledger</h1>
        <p class="mt-2 text-sm text-slate-600">Record and review your financial transactions.</p>
      </div>

      <div class="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <form class="space-y-5" novalidate @submit.prevent="submit">
          <ErrorAlert v-if="formError" :message="formError" />

          <BaseInput
            v-model="email"
            v-bind="emailAttrs"
            label="Email"
            type="email"
            autocomplete="username"
            inputmode="email"
            placeholder="you@example.com"
            data-autofocus
            :error="errors.email"
          />

          <BaseInput
            v-model="password"
            v-bind="passwordAttrs"
            label="Password"
            :type="showPassword ? 'text' : 'password'"
            autocomplete="current-password"
            class="pr-16"
            :error="errors.password"
          >
            <template #suffix>
              <button
                type="button"
                class="rounded px-2 py-1 text-xs font-medium text-slate-500 hover:text-slate-800"
                :aria-pressed="showPassword"
                @click="showPassword = !showPassword"
              >
                {{ showPassword ? 'Hide' : 'Show' }}
              </button>
            </template>
          </BaseInput>

          <BaseButton type="submit" class="w-full" :loading="isSubmitting">Sign in</BaseButton>
        </form>
      </div>

      <p class="mt-6 text-center text-xs text-slate-500">
        For your security, your session is kept in memory only. It ends when you sign out, refresh or close this tab.
      </p>
    </div>
  </main>
</template>
