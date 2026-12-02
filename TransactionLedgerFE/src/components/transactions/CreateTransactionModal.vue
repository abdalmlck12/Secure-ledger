<script setup lang="ts">
import BaseModal from '@/components/ui/BaseModal.vue'
import CreateTransactionForm from './CreateTransactionForm.vue'

const emit = defineEmits<{ close: []; created: [] }>()
</script>

<template>
  <BaseModal title="New transaction" @close="emit('close')">
    <CreateTransactionForm @cancel="emit('close')" @created="emit('created')" />
  </BaseModal>
</template>
