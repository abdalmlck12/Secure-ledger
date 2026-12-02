<script setup lang="ts">
import { useRoute } from 'vue-router'
import { Toaster } from 'vue-sonner'
import AppHeader from '@/components/layout/AppHeader.vue'
import { useSessionGuard } from '@/composables/useSessionGuard'

const route = useRoute()
useSessionGuard()
</script>

<template>
  <AppHeader v-if="route.meta.requiresAuth" />
  <RouterView />
  <Toaster position="top-right" rich-colors close-button />
</template>