<script setup lang="ts">
import AppIcon from '@/components/ui/AppIcon.vue'
import BaseButton from '@/components/ui/BaseButton.vue'
import BrandMark from '@/components/ui/BrandMark.vue'
import { useAuthStore } from '@/stores/auth'

const auth = useAuthStore()
</script>

<template>
  <header class="sticky top-0 z-30 border-b border-slate-200 bg-white/90 backdrop-blur">
    <div class="mx-auto flex h-16 w-full max-w-6xl items-center justify-between px-4 sm:px-6 lg:px-8">
      <RouterLink :to="{ name: 'home' }" class="flex items-center gap-3">
        <BrandMark />
        <span class="text-base font-semibold tracking-tight text-slate-900">Secure Ledger</span>
      </RouterLink>

      <div class="flex items-center gap-3">
        <span class="hidden max-w-56 truncate text-sm text-slate-600 sm:inline" :title="auth.user?.email">
          {{ auth.user?.email }}
        </span>
        <BaseButton variant="secondary" size="sm" @click="auth.endSession('logout')">
          <AppIcon name="logout" />
          Sign out
        </BaseButton>
      </div>
    </div>
  </header>
</template>
