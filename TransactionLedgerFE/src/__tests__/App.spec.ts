import { defineComponent } from 'vue'
import { createPinia } from 'pinia'
import { flushPromises, mount } from '@vue/test-utils'
import { createMemoryHistory, createRouter } from 'vue-router'
import { describe, it, expect } from 'vitest'
import App from '../App.vue'

describe('App', () => {
  it('renders the active route', async () => {
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: defineComponent({ template: '<main>Application mounted</main>' }) }],
    })
    const wrapper = mount(App, { global: { plugins: [createPinia(), router] } })
    await router.isReady()
    await flushPromises()

    expect(wrapper.text()).toContain('Application mounted')
  })
})
