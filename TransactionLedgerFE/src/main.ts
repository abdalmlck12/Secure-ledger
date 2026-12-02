import './assets/main.css'
import 'vue-sonner/style.css'

import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { VueQueryPlugin } from '@tanstack/vue-query'
import { toast } from 'vue-sonner'

import App from './App.vue'
import router from './router'
import { configureHttp } from '@/api/http'
import { queryClient } from '@/lib/queryClient'
import { useAuthStore } from '@/stores/auth'

const app = createApp(App)

app.use(createPinia())
app.use(VueQueryPlugin, { queryClient })
app.use(router)

configureHttp({
  getToken: () => useAuthStore().getToken(),

  onUnauthorized: () => {
    const auth = useAuthStore()
    if (auth.isAuthenticated) auth.endSession('expired')
  },

  onForbidden: (error) => {
    toast.error(error.message, { id: 'forbidden' })
    if (router.currentRoute.value.name !== 'home') void router.replace({ name: 'home' })
  },
})

app.mount('#app')
