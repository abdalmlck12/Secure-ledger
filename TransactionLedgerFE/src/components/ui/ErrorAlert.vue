<script setup lang="ts">
defineProps<{ title?: string; message: string }>()
</script>

<template>
  <div role="alert" class="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800">
    <p v-if="title" class="font-medium">{{ title }}</p>
    <p :class="title ? 'mt-1' : ''">{{ message }}</p>
    <div v-if="$slots.default" class="mt-3">
      <slot />
    </div>
  </div>
</template>
